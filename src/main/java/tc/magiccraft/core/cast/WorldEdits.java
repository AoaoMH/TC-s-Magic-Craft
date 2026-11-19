package tc.magiccraft.core.cast;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/**
 * Single entry point for spell-driven block breaking and placement on behalf of a player.
 * Enforces adventure/spectator restrictions, spawn protection/world border, and standard NeoForge
 * block events, and calculates drops against a virtual tool stack rather than the held wand.
 */
public final class WorldEdits {
    private static final int BLOCK_UPDATE_LIMIT = 512;

    private WorldEdits() {
    }

    public static boolean canModify(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        return level.isInValidBounds(pos)
                && !player.gameMode().isBlockPlacingRestricted()
                && player.mayBuild()
                && player.mayInteract(level, pos);
    }

    /** Builds a virtual pickaxe matching a mining tier (0 wood, 1 stone, 2 iron, 3 diamond, 4+ netherite). */
    public static ItemStack virtualPickaxe(ServerLevel level, int harvestTier, int fortuneLevel, boolean silkTouch) {
        Item pickaxe = switch (harvestTier) {
            case 0 -> Items.WOODEN_PICKAXE;
            case 1 -> Items.STONE_PICKAXE;
            case 2 -> Items.IRON_PICKAXE;
            case 3 -> Items.DIAMOND_PICKAXE;
            default -> harvestTier < 0 ? Items.WOODEN_PICKAXE : Items.NETHERITE_PICKAXE;
        };
        ItemStack stack = new ItemStack(pickaxe);
        if (fortuneLevel > 0 || silkTouch) {
            HolderLookup.RegistryLookup<Enchantment> enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            if (silkTouch) {
                stack.enchant(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
            } else if (fortuneLevel > 0) {
                stack.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), fortuneLevel);
            }
        }
        return stack;
    }

    public static boolean breakBlock(ServerPlayer player, BlockPos pos) {
        return breakBlock(player, pos, virtualPickaxe(player.level(), 1, 0, false));
    }

    public static boolean breakBlock(ServerPlayer player, BlockPos pos, ItemStack tool) {
        return breakBlock(player, pos, tool, false);
    }

    public static boolean breakBlock(ServerPlayer player, BlockPos pos, ItemStack tool, boolean directToInventory) {
        ServerLevel level = player.level();
        if (!canModify(player, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (state.getBlock() instanceof GameMasterBlock && !player.canUseGameMasterBlocks()) {
            return false;
        }
        BreakBlockEvent event = new BreakBlockEvent(level, pos, state, player);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return false;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        boolean canHarvest = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        BlockState adjusted = state.getBlock().playerWillDestroy(level, pos, state, player);
        boolean removed = adjusted.onDestroyedByPlayer(level, pos, player, tool, canHarvest && !player.preventsBlockDrops(), level.getFluidState(pos));
        if (removed) {
            adjusted.getBlock().destroy(level, pos, adjusted);
            if (!player.preventsBlockDrops() && canHarvest) {
                if (directToInventory) {
                    for (ItemStack drop : Block.getDrops(adjusted, level, pos, blockEntity, player, tool)) {
                        if (!player.getInventory().add(drop) && !drop.isEmpty()) {
                            Block.popResource(level, player.blockPosition(), drop);
                        }
                    }
                    adjusted.spawnAfterBreak(level, pos, tool, true);
                } else {
                    Block.dropResources(adjusted, level, pos, blockEntity, player, tool);
                }
            }
        }
        return removed;
    }

    /** Breaks a block on behalf of {@code player} without dropping its normal loot table items. */
    public static boolean breakBlockSilently(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        if (!canModify(player, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (state.getBlock() instanceof GameMasterBlock && !player.canUseGameMasterBlocks()) {
            return false;
        }
        if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled()) {
            return false;
        }
        BlockState adjusted = state.getBlock().playerWillDestroy(level, pos, state, player);
        boolean removed = adjusted.onDestroyedByPlayer(level, pos, player, ItemStack.EMPTY, false, level.getFluidState(pos));
        if (removed) {
            adjusted.getBlock().destroy(level, pos, adjusted);
        }
        return removed;
    }

    /** Extinguishes fire blocks, lit campfires, or lit candles while honoring block protection. */
    public static boolean extinguishFire(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        if (!canModify(player, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.FIRE)) {
            if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled()) {
                return false;
            }
            return level.removeBlock(pos, false);
        }
        if (state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
            return placeBlock(player, pos, state.setValue(CampfireBlock.LIT, false));
        }
        if (state.getBlock() instanceof AbstractCandleBlock && state.getValue(AbstractCandleBlock.LIT)) {
            return placeBlock(player, pos, state.setValue(AbstractCandleBlock.LIT, false));
        }
        return false;
    }

    /** Ignites a TNT block on behalf of {@code player}, honoring modification checks and break events. */
    public static boolean igniteTnt(ServerPlayer player, BlockPos pos, Direction face) {
        ServerLevel level = player.level();
        if (!canModify(player, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, player)).isCanceled()) {
            return false;
        }
        if (state.onCaughtFire(level, pos, face, player)) {
            level.removeBlock(pos, false);
            return true;
        }
        return false;
    }

    public static boolean placeBlock(ServerPlayer player, BlockPos pos, BlockState newState) {
        return placeBlock(player, pos, newState, Direction.UP);
    }

    public static boolean placeBlock(ServerPlayer player, BlockPos pos, BlockState newState, Direction placedFace) {
        ServerLevel level = player.level();
        if (!canModify(player, pos)) {
            return false;
        }
        BlockState current = level.getBlockState(pos);
        if (current.getBlock() instanceof GameMasterBlock && !player.canUseGameMasterBlocks()) {
            return false;
        }
        boolean previousCapture = level.captureBlockSnapshots;
        level.captureBlockSnapshots = true;
        int snapshotStart = level.capturedBlockSnapshots.size();
        try {
            if (!level.setBlock(pos, newState, Block.UPDATE_ALL)) {
                return false;
            }
            List<BlockSnapshot> snapshots = new ArrayList<>(
                    level.capturedBlockSnapshots.subList(snapshotStart, level.capturedBlockSnapshots.size()));
            while (level.capturedBlockSnapshots.size() > snapshotStart) {
                level.capturedBlockSnapshots.removeLast();
            }
            if (!snapshots.isEmpty() && EventHooks.onBlockPlace(player, snapshots.getFirst(), placedFace)) {
                for (BlockSnapshot snapshot : snapshots.reversed()) {
                    level.restoringBlockSnapshots = true;
                    snapshot.restore(snapshot.getFlags() | Block.UPDATE_CLIENTS);
                    level.restoringBlockSnapshots = false;
                }
                return false;
            }
            for (BlockSnapshot snapshot : snapshots) {
                BlockState prior = snapshot.getState();
                BlockState placed = level.getBlockState(snapshot.getPos());
                placed.onPlace(level, snapshot.getPos(), prior, false);
                level.markAndNotifyBlock(snapshot.getPos(), level.getChunkAt(snapshot.getPos()), prior, placed, snapshot.getFlags(), BLOCK_UPDATE_LIMIT);
            }
            return true;
        } finally {
            while (level.capturedBlockSnapshots.size() > snapshotStart) {
                level.capturedBlockSnapshots.removeLast();
            }
            level.captureBlockSnapshots = previousCapture;
        }
    }
}

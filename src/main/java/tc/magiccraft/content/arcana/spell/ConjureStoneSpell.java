package tc.magiccraft.content.arcana.spell;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicBlocks;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.block.ConjuredStoneBlock;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class ConjureStoneSpell implements RaySpell {
    public static final Identifier PERK_STONE_WALL = TcMagic.id("conjure_stone/stone_wall");
    public static final Identifier PERK_STEPPING_STONE = TcMagic.id("conjure_stone/stepping_stone");
    public static final Identifier PERK_PERMANENT = TcMagic.id("conjure_stone/permanent");
    public static final Identifier PERK_SPIKED_STONE = TcMagic.id("conjure_stone/spiked_stone");
    public static final Identifier PERK_STONE_CAGE = TcMagic.id("conjure_stone/stone_cage");
    public static final Identifier PERK_STONE_FIST = TcMagic.id("conjure_stone/stone_fist");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_STONE_WALL,
            PERK_STEPPING_STONE,
            PERK_PERMANENT,
            PERK_SPIKED_STONE,
            PERK_STONE_CAGE,
            PERK_STONE_FIST);

    private static final int CAGE_DURATION_TICKS = 80;
    private static final double STONE_FIST_DAMAGE = 8.0;
    private static final double STONE_FIST_LIFT = 0.85;

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(4.0)
                .range(8.0)
                .duration(30.0)
                .power(6.0, SpellStat.Format.COUNT)
                .proficiency(5)
                .build();
    }

    @Override
    public Target target() {
        return Target.BLOCK;
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.ENVIRONMENT, SpellTags.EARTH);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x9BA3AE;
    }

    @Override
    public int beamColor() {
        return 0x9BA3AE;
    }

    @Override
    public boolean applyBlock(CastContext context, BlockHitResult hit) {
        double blockDist = hit.getLocation().distanceTo(context.caster().getEyePosition());
        if (context.has(PERK_STONE_CAGE) && tryStoneCage(context, blockDist)) {
            return true;
        }
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        BlockPos hitPos = hit.getBlockPos();
        BlockState hitState = level.getBlockState(hitPos);
        int count = Math.max(1, (int) Math.round(context.values().power()));
        Direction facing = caster.getDirection();
        BlockPos start;
        if (isReplaceable(hitState)) {
            start = hitPos;
        } else if (!context.has(PERK_STONE_WALL)
                && hit.getDirection() == Direction.UP
                && hitPos.getY() < caster.getBlockY()
                && isReplaceable(level.getBlockState(hitPos.relative(facing)))) {
            start = hitPos.relative(facing);
        } else {
            start = hitPos.relative(hit.getDirection());
        }
        return placeStoneTargets(context, buildTargets(start, facing, count, context.has(PERK_STONE_WALL)), hit.getDirection());
    }

    @Override
    public boolean applyMiss(CastContext context) {
        double range = context.values().range();
        if (context.has(PERK_STONE_CAGE) && tryStoneCage(context, range)) {
            return true;
        }
        ServerPlayer caster = context.caster();
        if (caster.onGround()) {
            int count = Math.max(1, (int) Math.round(context.values().power()));
            Direction facing = caster.getDirection();
            BlockPos start = caster.blockPosition().below().relative(facing);
            return placeStoneTargets(context, buildTargets(start, facing, count, context.has(PERK_STONE_WALL)), Direction.UP);
        }
        if (!context.has(PERK_STEPPING_STONE)) {
            return false;
        }
        BlockPos under = caster.blockPosition().below();
        if (!placeStoneTargets(context, List.of(under), Direction.UP)) {
            return false;
        }
        caster.fallDistance = 0.0;
        if (caster.getDeltaMovement().y < 0.0) {
            caster.setDeltaMovement(caster.getDeltaMovement().x, 0.0, caster.getDeltaMovement().z);
            caster.hurtMarked = true;
        }
        return true;
    }

    private static List<BlockPos> buildTargets(BlockPos start, Direction facing, int count, boolean stoneWall) {
        List<BlockPos> targets = new ArrayList<>();
        if (stoneWall) {
            Direction across = facing.getClockWise();
            int offset = count / 2;
            for (int index = 0; index < count; index++) {
                BlockPos base = start.relative(across, index - offset);
                targets.add(base);
                targets.add(base.above());
            }
        } else {
            for (int index = 0; index < count; index++) {
                targets.add(start.relative(facing, index));
            }
        }
        return targets;
    }

    private boolean tryStoneCage(CastContext context, double maxDistance) {
        ServerPlayer caster = context.caster();
        RayHitscan.HitscanResult hit = RayHitscan.trace(
                caster,
                maxDistance,
                0.6,
                entity -> entity instanceof LivingEntity && context.canControl(entity));
        if (!(hit.hitEntity() instanceof LivingEntity living)) {
            return false;
        }
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, hit.hitLocation(), beamColor());
        BlockPos center = living.blockPosition();
        List<BlockPos> cage = List.of(
                center.north(), center.south(), center.east(), center.west(),
                center.north().above(), center.south().above(), center.east().above(), center.west().above(),
                center.above(2));
        int placed = 0;
        for (BlockPos pos : cage) {
            if (placeTemporaryStone(context, pos, Direction.UP, CAGE_DURATION_TICKS)) {
                placed++;
            }
        }
        if (placed > 0) {
            context.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.9F, 0.9F);
            return true;
        }
        return false;
    }

    private boolean placeStoneTargets(CastContext context, List<BlockPos> positions, Direction placedFace) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        boolean permanent = context.has(PERK_PERMANENT);
        int durationTicks = Math.max(1, context.values().durationTicks());
        List<BlockPos> placedPositions = new ArrayList<>();

        for (BlockPos pos : positions) {
            BlockState existing = level.getBlockState(pos);
            if (!isReplaceable(existing)) {
                continue;
            }
            if (permanent) {
                if (!caster.isCreative() && !consumeCobblestone(caster)) {
                    break;
                }
                if (WorldEdits.placeBlock(caster, pos, Blocks.COBBLESTONE.defaultBlockState(), placedFace)) {
                    placedPositions.add(pos);
                }
            } else if (placeTemporaryStone(context, pos, placedFace, durationTicks)) {
                placedPositions.add(pos);
            }
        }

        if (placedPositions.isEmpty()) {
            return false;
        }

        if (context.has(PERK_STONE_FIST)) {
            Set<Integer> hitIds = new HashSet<>();
            for (BlockPos pos : placedPositions) {
                AABB aboveBox = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 2.5, pos.getZ() + 1.0).inflate(0.35);
                for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, aboveBox,
                        e -> e.isAlive() && e != caster && context.canDamage(e) && hitIds.add(e.getId()))) {
                    if (context.canControl(living)) {
                        living.push(0.0, STONE_FIST_LIFT, 0.0);
                        living.hurtMarked = true;
                    }
                    SpellDamage.hurt(context, caster, living, context.scaleDamage(STONE_FIST_DAMAGE), MagicDamageTypes.SPELL, beamColor());
                }
            }
        }

        BlockPos first = placedPositions.getFirst();
        level.playSound(null, first.getX() + 0.5, first.getY() + 0.5, first.getZ() + 0.5,
                SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.CLOUD, first.getX() + 0.5, first.getY() + 0.8, first.getZ() + 0.5,
                8, 0.4, 0.25, 0.4, 0.02);
        return true;
    }

    private static boolean placeTemporaryStone(CastContext context, BlockPos pos, Direction placedFace, int durationTicks) {
        ServerLevel level = context.level();
        if (!isReplaceable(level.getBlockState(pos))) {
            return false;
        }
        boolean spiked = context.has(PERK_SPIKED_STONE);
        BlockState state = MagicBlocks.CONJURED_STONE.get().defaultBlockState().setValue(ConjuredStoneBlock.SPIKED, spiked);
        if (!WorldEdits.placeBlock(context.caster(), pos, state, placedFace)) {
            return false;
        }
        if (spiked) {
            ConjuredStoneBlock.recordSpikeOwner(level, pos, context.caster(), context.scaleDamage(2.0));
        }
        level.scheduleTick(pos, MagicBlocks.CONJURED_STONE.get(), Math.max(1, durationTicks));
        return true;
    }

    private static boolean isReplaceable(BlockState state) {
        return state.isAir() || state.canBeReplaced();
    }

    private static boolean consumeCobblestone(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(Items.COBBLESTONE) && !stack.isEmpty()) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
}

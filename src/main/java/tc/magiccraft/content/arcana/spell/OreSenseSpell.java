package tc.magiccraft.content.arcana.spell;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicCore;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.network.OreSensePayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

@EventBusSubscriber(modid = TcMagic.MODID)
public final class OreSenseSpell implements SelfSpell {
    public static final Identifier PERK_TREASURE_HUNT = TcMagic.id("ore_sense/treasure_hunt");
    public static final Identifier PERK_LIFE_SENSE = TcMagic.id("ore_sense/life_sense");
    public static final Identifier PERK_ORE_FILTER = TcMagic.id("ore_sense/ore_filter");
    public static final Identifier PERK_TALLY = TcMagic.id("ore_sense/tally");
    public static final Identifier PERK_SHARED_VISION = TcMagic.id("ore_sense/shared_vision");
    public static final Identifier PERK_VEIN_BONUS = TcMagic.id("ore_sense/vein_bonus");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_TREASURE_HUNT,
            PERK_LIFE_SENSE,
            PERK_ORE_FILTER,
            PERK_TALLY,
            PERK_SHARED_VISION,
            PERK_VEIN_BONUS);

    private static final Identifier MARK_VEIN_BONUS = TcMagic.id("ore_sense_vein_bonus");
    private static final int DEFAULT_ORE_COLOR = 0x3BD6C6;
    private static final int TREASURE_COLOR = 0xFFC845;
    private static final double SHARED_VISION_RADIUS = 8.0;
    private static final double VEIN_BONUS_CHANCE = 0.30;
    @Nullable
    private static volatile BiConsumer<ServerPlayer, Component> overlayObserverForTest;

    private record OreFamily(TagKey<Block> blockTag, int color, Set<Item> items) {
    }

    private static final List<OreFamily> ORE_FAMILIES = List.of(
            new OreFamily(Tags.Blocks.ORES_DIAMOND, 0x54F5FF, Set.of(Items.DIAMOND, Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE)),
            new OreFamily(Tags.Blocks.ORES_EMERALD, 0x3BFF7B, Set.of(Items.EMERALD, Items.EMERALD_ORE, Items.DEEPSLATE_EMERALD_ORE)),
            new OreFamily(Tags.Blocks.ORES_GOLD, 0xFFD83D, Set.of(Items.RAW_GOLD, Items.GOLD_INGOT, Items.GOLD_NUGGET, Items.GOLD_ORE, Items.DEEPSLATE_GOLD_ORE, Items.NETHER_GOLD_ORE)),
            new OreFamily(Tags.Blocks.ORES_IRON, 0xE0B899, Set.of(Items.RAW_IRON, Items.IRON_INGOT, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE)),
            new OreFamily(Tags.Blocks.ORES_COPPER, 0xE07845, Set.of(Items.RAW_COPPER, Items.COPPER_INGOT, Items.COPPER_ORE, Items.DEEPSLATE_COPPER_ORE)),
            new OreFamily(Tags.Blocks.ORES_REDSTONE, 0xFF3B3B, Set.of(Items.REDSTONE, Items.REDSTONE_ORE, Items.DEEPSLATE_REDSTONE_ORE)),
            new OreFamily(Tags.Blocks.ORES_LAPIS, 0x3B7BFF, Set.of(Items.LAPIS_LAZULI, Items.LAPIS_ORE, Items.DEEPSLATE_LAPIS_ORE)),
            new OreFamily(Tags.Blocks.ORES_COAL, 0x5A5A5A, Set.of(Items.COAL, Items.COAL_ORE, Items.DEEPSLATE_COAL_ORE)),
            new OreFamily(Tags.Blocks.ORES_QUARTZ, 0xF2ECE1, Set.of(Items.QUARTZ, Items.NETHER_QUARTZ_ORE)),
            new OreFamily(Tags.Blocks.ORES_NETHERITE_SCRAP, 0x9E5E4A, Set.of(Items.NETHERITE_SCRAP, Items.NETHERITE_INGOT, Items.ANCIENT_DEBRIS)));

    public record ScanResult(
            int radius,
            List<OreSensePayload.BlockHighlight> blocks,
            List<Integer> entityIds,
            Map<Block, Integer> oreCounts,
            @Nullable BlockPos nearestOrePos) {
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(30.0)
                .duration(10.0)
                .radius(12.0)
                .proficiency(8)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.GATHERING, SpellTags.UTILITY, SpellTags.EARTH);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return DEFAULT_ORE_COLOR;
    }

    @Override
    public boolean apply(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        int durationTicks = Math.max(1, context.values().durationTicks());
        ScanResult result = scan(context);

        OreSensePayload.sendTo(caster, durationTicks, result.blocks(), result.entityIds());
        if (context.has(PERK_SHARED_VISION)) {
            Vec3 origin = caster.position();
            double shareSqr = SHARED_VISION_RADIUS * SHARED_VISION_RADIUS;
            for (ServerPlayer ally : level.players()) {
                if (ally != caster && ally.isAlive() && ally.distanceToSqr(origin) <= shareSqr) {
                    OreSensePayload.sendTo(ally, durationTicks, result.blocks(), result.entityIds());
                }
            }
        }
        if (context.has(PERK_TALLY)) {
            Component message = formatTallyMessage(caster.blockPosition(), result);
            BiConsumer<ServerPlayer, Component> observer = overlayObserverForTest;
            if (observer != null) {
                observer.accept(caster, message);
            }
            caster.sendOverlayMessage(message);
        }
        if (context.has(PERK_VEIN_BONUS)) {
            SpellMarks.apply(caster, MARK_VEIN_BONUS, durationTicks, VEIN_BONUS_CHANCE, caster);
        }
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.85F, 1.35F);
        return true;
    }

    public static ScanResult scan(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        double rawRadius = context.values().radius();
        if (context.has(PERK_ORE_FILTER)) {
            rawRadius *= 2.0;
        }
        int radius = Math.max(1, (int) Math.min(Math.round(rawRadius), MagicCore.SPELL_CONFIG.oreSenseMaxRadius()));
        BlockPos center = caster.blockPosition();

        boolean filterByOffhand = context.has(PERK_ORE_FILTER);
        ItemStack offhand = caster.getOffhandItem();
        boolean treasureHunt = context.has(PERK_TREASURE_HUNT);

        List<OreSensePayload.BlockHighlight> blocks = new ArrayList<>();
        Map<Block, Integer> oreCounts = new LinkedHashMap<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos nearestOrePos = null;
        double nearestDistSqr = Double.POSITIVE_INFINITY;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }
                    if (state.is(MagicTags.ORE_SENSE_TARGETS)) {
                        if (filterByOffhand && !matchesOffhandOre(state, offhand)) {
                            continue;
                        }
                        BlockPos pos = cursor.immutable();
                        Identifier blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        blocks.add(new OreSensePayload.BlockHighlight(pos, colorForOre(state), blockId));
                        oreCounts.merge(state.getBlock(), 1, Integer::sum);
                        double distSqr = pos.distSqr(center);
                        if (distSqr < nearestDistSqr) {
                            nearestDistSqr = distSqr;
                            nearestOrePos = pos;
                        }
                    } else if (treasureHunt && isTreasureBlock(state)) {
                        Identifier blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
                        blocks.add(new OreSensePayload.BlockHighlight(cursor.immutable(), TREASURE_COLOR, blockId));
                    }
                }
            }
        }

        List<Integer> entityIds = new ArrayList<>();
        if (context.has(PERK_LIFE_SENSE)) {
            AABB box = new AABB(center).inflate(radius);
            for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e != caster)) {
                entityIds.add(living.getId());
            }
        }

        return new ScanResult(radius, blocks, entityIds, oreCounts, nearestOrePos);
    }

    private static boolean matchesOffhandOre(BlockState state, ItemStack offhand) {
        if (offhand.isEmpty()) {
            return false;
        }
        if (offhand.getItem() instanceof BlockItem blockItem && state.is(blockItem.getBlock())) {
            return true;
        }
        for (OreFamily family : ORE_FAMILIES) {
            if (state.is(family.blockTag()) && family.items().contains(offhand.getItem())) {
                return true;
            }
        }
        return false;
    }

    private static int colorForOre(BlockState state) {
        for (OreFamily family : ORE_FAMILIES) {
            if (state.is(family.blockTag())) {
                return family.color();
            }
        }
        return DEFAULT_ORE_COLOR;
    }

    private static boolean isTreasureBlock(BlockState state) {
        return state.is(Blocks.CHEST)
                || state.is(Blocks.TRAPPED_CHEST)
                || state.is(Blocks.BARREL)
                || state.is(Blocks.SPAWNER)
                || state.is(Blocks.SUSPICIOUS_SAND)
                || state.is(Blocks.SUSPICIOUS_GRAVEL);
    }

    public static void setOverlayObserverForTest(@Nullable BiConsumer<ServerPlayer, Component> observer) {
        overlayObserverForTest = observer;
    }

    public static Component formatTallyMessage(BlockPos center, ScanResult result) {
        if (result.oreCounts().isEmpty() || result.nearestOrePos() == null) {
            return Component.translatable("message.tcmagic.ore_sense.none");
        }
        BlockPos nearest = result.nearestOrePos();
        int dx = nearest.getX() - center.getX();
        int dy = nearest.getY() - center.getY();
        int dz = nearest.getZ() - center.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
        Component direction = directionComponent(dx, dy, dz);
        return Component.empty()
                .append(formatCounts(result.oreCounts()))
                .append(Component.literal(" · "))
                .append(Component.translatable("message.tcmagic.ore_sense.nearest", direction, distance));
    }

    private static Component directionComponent(int dx, int dy, int dz) {
        int absX = Math.abs(dx);
        int absY = Math.abs(dy);
        int absZ = Math.abs(dz);
        if (absX == 0 && absZ == 0) {
            return Component.translatable(dy >= 0 ? "direction.tcmagic.above" : "direction.tcmagic.below");
        }
        if (absY > Math.max(absX, absZ) * 2) {
            return Component.translatable(dy > 0 ? "direction.tcmagic.above" : "direction.tcmagic.below");
        }
        String ns = absZ * 2 >= absX ? (dz < 0 ? "north" : "south") : "";
        String ew = absX * 2 >= absZ ? (dx > 0 ? "east" : "west") : "";
        String key = switch (ns + ew) {
            case "north" -> "direction.tcmagic.north";
            case "south" -> "direction.tcmagic.south";
            case "east" -> "direction.tcmagic.east";
            case "west" -> "direction.tcmagic.west";
            case "northeast" -> "direction.tcmagic.northeast";
            case "northwest" -> "direction.tcmagic.northwest";
            case "southeast" -> "direction.tcmagic.southeast";
            case "southwest" -> "direction.tcmagic.southwest";
            default -> "direction.tcmagic.north";
        };
        return Component.translatable(key);
    }

    private static Component formatCounts(Map<Block, Integer> oreCounts) {
        if (oreCounts.isEmpty()) {
            return Component.translatable("message.tcmagic.ore_sense.none");
        }
        var joined = Component.empty();
        boolean first = true;
        for (Map.Entry<Block, Integer> entry : oreCounts.entrySet()) {
            if (!first) {
                joined.append(Component.literal(" · "));
            }
            joined.append(Component.translatable(entry.getKey().getDescriptionId()))
                    .append(Component.literal(": " + entry.getValue()));
            first = false;
        }
        return joined;
    }

    @SubscribeEvent
    static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player)) {
            return;
        }
        if (!event.getState().is(MagicTags.ORE_SENSE_TARGETS)) {
            return;
        }
        var mark = SpellMarks.get(player, MARK_VEIN_BONUS);
        if (mark.isEmpty()) {
            return;
        }
        ServerLevel level = event.getLevel();
        if (level.getRandom().nextDouble() >= mark.get().value()) {
            return;
        }
        List<ItemEntity> extras = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) {
            ItemStack extraStack = drop.getItem().copy();
            if (!extraStack.isEmpty()) {
                extras.add(new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), extraStack));
            }
        }
        event.getDrops().addAll(extras);
    }
}

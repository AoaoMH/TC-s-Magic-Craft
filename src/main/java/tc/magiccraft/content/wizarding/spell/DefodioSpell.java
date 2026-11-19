package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicTags;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/**
 * Channeled digging spell that gradually cracks and breaks targeted blocks along the caster's
 * aim ray while emitting a periodic beam and supporting area, vein, enchant, and combat perks.
 */
public final class DefodioSpell implements SustainedSpell {
    public static final Identifier PERK_EXCAVATE_3X3 = TcMagic.id("defodio/excavate_3x3");
    public static final Identifier PERK_VEIN_MINE = TcMagic.id("defodio/vein_mine");
    public static final Identifier PERK_FORTUNE = TcMagic.id("defodio/fortune");
    public static final Identifier PERK_SILK_TOUCH = TcMagic.id("defodio/silk_touch");
    public static final Identifier PERK_DIRECT_DROPS = TcMagic.id("defodio/direct_drops");
    public static final Identifier PERK_PIERCE_3 = TcMagic.id("defodio/pierce_3");
    public static final Identifier PERK_SHATTER_ROCK = TcMagic.id("defodio/shatter_rock");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_EXCAVATE_3X3,
            PERK_VEIN_MINE,
            PERK_FORTUNE,
            PERK_SILK_TOUCH,
            PERK_DIRECT_DROPS,
            PERK_PIERCE_3,
            PERK_SHATTER_ROCK);

    public static final int MAX_VEIN_BLOCKS = 24;
    private static final int PIERCE_DEPTH = 4;
    private static final double SHATTER_DAMAGE = 4.0;
    private static final double SHATTER_KNOCKBACK = 0.85;
    private static final double ENTITY_HIT_RADIUS = 0.5;
    private static final int SHATTER_INTERVAL_TICKS = 10;
    private static final int BEAM_INTERVAL_TICKS = 4;
    private static final int BEAM_COLOR = 0xD4A857;

    @Override
    public CastForm form() {
        return CastForm.CHANNEL;
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(3.0)
                .range(8.0)
                .duration(6.0)
                .power(2.0, SpellStat.Format.NUMBER)
                .stat(SpellStat.DIG_SPEED, 1.0)
                .proficiency(6)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.GATHERING, SpellTags.EARTH);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return BEAM_COLOR;
    }

    /**
     * Converts a caster entity id into a negative block-destruction breaker id so the server also
     * sends crack progress packets back to the caster.
     */
    public static int breakerId(int entityId) {
        return -entityId - 1;
    }

    /** Ticks required to dig one target block given its hardness, dig speed, and 3x3 mode. */
    public static int requiredTicks(float hardness, double digSpeed, boolean excavate3x3) {
        int single = Math.max(2, (int) Math.ceil((Math.max(0.0F, hardness) * 4.0) / Math.max(0.05, digSpeed)));
        return excavate3x3 ? Math.max(2, (int) Math.ceil(single * 2.5)) : single;
    }

    @Override
    public Optional<Effect> begin(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        ItemStack tool = createTool(context);
        BlockHitResult hit = raycastBlock(caster, context.values().range());
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = hit.getBlockPos();
            if (canMineBlock(caster, level, hitPos, level.getBlockState(hitPos), tool)) {
                return Optional.of(new ChannelEffect(context, hitPos.immutable(), hit.getLocation()));
            }
        }
        if (context.has(PERK_SHATTER_ROCK)) {
            double maxDist = hit.getType() == HitResult.Type.BLOCK
                    ? Math.min(context.values().range(), hit.getLocation().distanceTo(caster.getEyePosition()))
                    : context.values().range();
            RayHitscan.HitscanResult entityHit = RayHitscan.trace(
                    caster,
                    maxDist,
                    ENTITY_HIT_RADIUS,
                    candidate -> candidate instanceof LivingEntity && context.canDamage(candidate));
            if (entityHit.hitEntity() instanceof LivingEntity) {
                return Optional.of(new ChannelEffect(context, null, entityHit.hitLocation()));
            }
        }
        return Optional.empty();
    }

    private static BlockHitResult raycastBlock(ServerPlayer caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 maxEnd = eye.add(caster.getLookAngle().scale(range));
        return caster.level().clip(new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
    }

    private static ItemStack createTool(CastContext context) {
        int harvestTier = (int) Math.floor(context.values().power());
        return WorldEdits.virtualPickaxe(
                context.level(),
                harvestTier,
                context.has(PERK_FORTUNE) ? 2 : 0,
                context.has(PERK_SILK_TOUCH));
    }

    private final class ChannelEffect implements Effect {
        private final CastContext context;
        private final int breakerId;
        private final Vec3 initialBeamPos;
        private @Nullable BlockPos currentPos;
        private double progress;
        private int ticksElapsed;
        private int shatterCooldown;

        private ChannelEffect(CastContext context, @Nullable BlockPos initialPos, Vec3 initialBeamPos) {
            this.context = context;
            this.breakerId = breakerId(context.caster().getId());
            this.currentPos = initialPos;
            this.initialBeamPos = initialBeamPos;
        }

        @Override
        public boolean lightsWand() {
            return true;
        }

        @Override
        public boolean onStarted() {
            if (currentPos != null) {
                context.level().destroyBlockProgress(breakerId, currentPos, 0);
            }
            SpellVisualPayload.broadcast(context.caster(), SpellVisualPayload.Kind.BEAM, -1, initialBeamPos, BEAM_COLOR);
            return true;
        }

        @Override
        public boolean tick() {
            ServerPlayer caster = context.caster();
            ServerLevel level = context.level();
            ItemStack tool = createTool(context);
            double range = context.values().range();
            BlockHitResult blockHit = raycastBlock(caster, range);
            Vec3 beamEnd = null;

            if (context.has(PERK_SHATTER_ROCK)) {
                double entityRange = blockHit.getType() == HitResult.Type.BLOCK
                        ? Math.min(range, blockHit.getLocation().distanceTo(caster.getEyePosition()))
                        : range;
                beamEnd = tickShatterBeam(caster, entityRange);
            }

            if (blockHit.getType() != HitResult.Type.BLOCK) {
                clearCurrentCrack(level);
            } else {
                BlockPos hitPos = blockHit.getBlockPos();
                BlockState hitState = level.getBlockState(hitPos);
                if (!canMineBlock(caster, level, hitPos, hitState, tool)) {
                    clearCurrentCrack(level);
                } else {
                    if (currentPos != null && !currentPos.equals(hitPos)) {
                        clearCurrentCrack(level);
                    }
                    currentPos = hitPos.immutable();
                    if (beamEnd == null) {
                        beamEnd = blockHit.getLocation();
                    }
                    int needed = requiredTicks(
                            hitState.getDestroySpeed(level, hitPos),
                            context.values().get(SpellStat.DIG_SPEED),
                            context.has(PERK_EXCAVATE_3X3));
                    progress += 1.0 / needed;
                    if (progress + 1.0E-6 >= 1.0) {
                        level.destroyBlockProgress(breakerId, currentPos, -1);
                        breakTarget(caster, level, blockHit, hitPos, tool);
                        currentPos = null;
                        progress = 0.0;
                    } else {
                        int stage = Mth.clamp((int) Math.floor(progress * 10.0), 0, 9);
                        level.destroyBlockProgress(breakerId, currentPos, stage);
                    }
                }
            }

            ticksElapsed++;
            if (ticksElapsed % BEAM_INTERVAL_TICKS == 0) {
                Vec3 endpoint = beamEnd != null ? beamEnd : blockHit.getLocation();
                SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, endpoint, BEAM_COLOR);
            }
            return true;
        }

        @Override
        public void end() {
            clearCurrentCrack(context.level());
        }

        private void clearCurrentCrack(ServerLevel level) {
            if (currentPos != null) {
                level.destroyBlockProgress(breakerId, currentPos, -1);
                currentPos = null;
            }
            progress = 0.0;
        }

        private void breakTarget(
                ServerPlayer caster,
                ServerLevel level,
                BlockHitResult hit,
                BlockPos hitPos,
                ItemStack tool) {
            boolean directDrops = context.has(PERK_DIRECT_DROPS);
            int depth = context.has(PERK_PIERCE_3) ? PIERCE_DEPTH : 1;
            Direction inward = hit.getDirection().getOpposite();
            int minedCount = 0;

            for (int step = 0; step < depth; step++) {
                BlockPos anchor = hitPos.relative(inward, step);
                BlockState anchorState = level.getBlockState(anchor);
                if (!anchorState.isAir() && (anchorState.getDestroySpeed(level, anchor) < 0.0F || anchorState.is(MagicTags.DEFODIO_IMMUNE))) {
                    break;
                }
                if (context.has(PERK_EXCAVATE_3X3)) {
                    minedCount += mine3x3Layer(caster, level, anchor, hit.getDirection().getAxis(), tool, directDrops);
                } else if (step == 0 && context.has(PERK_VEIN_MINE) && isOre(anchorState)) {
                    minedCount += mineVein(caster, level, anchor, anchorState.getBlock(), tool, directDrops);
                } else if (canMineBlock(caster, level, anchor, anchorState, tool)
                        && WorldEdits.breakBlock(caster, anchor, tool, directDrops)) {
                    minedCount++;
                }
            }

            if (minedCount > 0) {
                level.playSound(null, hitPos.getX() + 0.5, hitPos.getY() + 0.5, hitPos.getZ() + 0.5,
                        SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.85F, 1.0F);
                level.sendParticles(ParticleTypes.CRIT, hitPos.getX() + 0.5, hitPos.getY() + 0.5, hitPos.getZ() + 0.5,
                        8, 0.25, 0.25, 0.25, 0.04);
            }
        }

        private @Nullable Vec3 tickShatterBeam(ServerPlayer caster, double maxDistance) {
            if (shatterCooldown > 0) {
                shatterCooldown--;
            }
            RayHitscan.HitscanResult entityHit = RayHitscan.trace(
                    caster,
                    maxDistance,
                    ENTITY_HIT_RADIUS,
                    candidate -> candidate instanceof LivingEntity && context.canDamage(candidate));
            if (!(entityHit.hitEntity() instanceof LivingEntity living)) {
                return null;
            }
            if (shatterCooldown <= 0) {
                Vec3 look = caster.getLookAngle();
                SpellDamage.Result result = SpellDamage.hurt(
                        context,
                        caster,
                        living,
                        context.scaleDamage(SHATTER_DAMAGE),
                        MagicDamageTypes.SPELL,
                        BEAM_COLOR);
                if (result.applied() && living.isAlive() && context.canControl(living)) {
                    living.knockback(SHATTER_KNOCKBACK, -look.x, -look.z);
                    living.push(0.0, 0.18, 0.0);
                    living.hurtMarked = true;
                }
                context.level().playSound(null, living.getX(), living.getY(), living.getZ(),
                        SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.85F, 0.85F);
                shatterCooldown = SHATTER_INTERVAL_TICKS;
            }
            return entityHit.hitLocation();
        }
    }

    private static int mine3x3Layer(
            ServerPlayer caster,
            ServerLevel level,
            BlockPos center,
            Direction.Axis hitAxis,
            ItemStack tool,
            boolean directDrops) {
        int mined = 0;
        for (int first = -1; first <= 1; first++) {
            for (int second = -1; second <= 1; second++) {
                BlockPos pos = switch (hitAxis) {
                    case X -> center.offset(0, first, second);
                    case Y -> center.offset(first, 0, second);
                    case Z -> center.offset(first, second, 0);
                };
                BlockState state = level.getBlockState(pos);
                if (canMineBlock(caster, level, pos, state, tool)
                        && WorldEdits.breakBlock(caster, pos, tool, directDrops)) {
                    mined++;
                }
            }
        }
        return mined;
    }

    private static int mineVein(
            ServerPlayer caster,
            ServerLevel level,
            BlockPos origin,
            Block targetBlock,
            ItemStack tool,
            boolean directDrops) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(origin);
        visited.add(origin);
        int mined = 0;

        while (!queue.isEmpty() && mined < MAX_VEIN_BLOCKS) {
            BlockPos current = queue.poll();
            BlockState state = level.getBlockState(current);
            if (!state.is(targetBlock) || !canMineBlock(caster, level, current, state, tool)) {
                continue;
            }
            if (!WorldEdits.breakBlock(caster, current, tool, directDrops)) {
                continue;
            }
            mined++;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos next = current.offset(dx, dy, dz);
                        if (visited.add(next) && level.getBlockState(next).is(targetBlock)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return mined;
    }

    private static boolean canMineBlock(
            ServerPlayer caster,
            ServerLevel level,
            BlockPos pos,
            BlockState state,
            ItemStack tool) {
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F || state.is(MagicTags.DEFODIO_IMMUNE)) {
            return false;
        }
        if (!WorldEdits.canModify(caster, pos)) {
            return false;
        }
        return !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
    }

    private static boolean isOre(BlockState state) {
        return state.is(MagicTags.ORE_SENSE_TARGETS) || state.is(Tags.Blocks.ORES);
    }
}

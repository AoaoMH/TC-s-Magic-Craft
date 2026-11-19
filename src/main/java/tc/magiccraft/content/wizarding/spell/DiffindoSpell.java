package tc.magiccraft.content.wizarding.spell;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IShearable;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.block.SpellHarvestable;
import tc.magiccraft.core.cast.ServerTickTasks;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.effect.ShieldHandler;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class DiffindoSpell implements RaySpell {
    public static final Identifier PERK_HARVEST = TcMagic.id("diffindo/harvest");
    public static final Identifier PERK_BLEED = TcMagic.id("diffindo/bleed");
    public static final Identifier PERK_ARMOR_PIERCE = TcMagic.id("diffindo/armor_pierce");
    public static final Identifier PERK_CLEAVE = TcMagic.id("diffindo/cleave");
    public static final Identifier PERK_PRECISION_CRIT = TcMagic.id("diffindo/precision_crit");
    public static final Identifier PERK_EXECUTE = TcMagic.id("diffindo/execute");
    public static final Identifier PERK_FELL_TREE = TcMagic.id("diffindo/fell_tree");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_HARVEST,
            PERK_BLEED,
            PERK_ARMOR_PIERCE,
            PERK_CLEAVE,
            PERK_PRECISION_CRIT,
            PERK_EXECUTE,
            PERK_FELL_TREE);

    private static final double HIT_RADIUS = 0.4;
    private static final double CLEAVE_HALF_WIDTH = 2.0;
    private static final double CLEAVE_DAMAGE_SCALE = 0.70;
    private static final int MAX_FELLED_LOGS = 64;
    private static final int BLEED_SECONDS = 4;
    private static final ThreadLocal<Boolean> CLEAVE_PASS = ThreadLocal.withInitial(() -> false);

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(5.0)
                .range(16.0)
                .scaledPower(10.0)
                .radius(1.0)
                .proficiency(10)
                .build();
    }

    @Override
    public Target target() {
        return Target.ENTITY_OR_BLOCK;
    }

    @Override
    public double radius() {
        return HIT_RADIUS;
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.COMBAT, SpellTags.GATHERING);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xCBE2EC;
    }

    @Override
    public int beamColor() {
        return 0xCBE2EC;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public boolean canTarget(Entity entity) {
        return entity instanceof LivingEntity;
    }

    @Override
    public boolean tryApply(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return false;
        }
        ServerPlayer caster = context.caster();
        boolean inCleave = Boolean.TRUE.equals(CLEAVE_PASS.get());
        if (inCleave && ShieldHandler.tryDeflectRay(context.level(), caster, living, living.getBoundingBox().getCenter(), beamColor())) {
            return true;
        }
        ItemStack shears = new ItemStack(Items.SHEARS);
        if (target instanceof IShearable shearable
                && shearable.isShearable(caster, shears, context.level(), target.blockPosition())) {
            boolean direct = context.has(PERK_HARVEST);
            List<ItemStack> drops = shearable.onSheared(caster, shears, context.level(), target.blockPosition());
            for (ItemStack drop : drops) {
                if (direct) {
                    ItemStack copy = drop.copy();
                    if (!caster.getInventory().add(copy) && !copy.isEmpty()) {
                        shearable.spawnShearedDrop(context.level(), target.blockPosition(), copy);
                    }
                } else {
                    shearable.spawnShearedDrop(context.level(), target.blockPosition(), drop);
                }
            }
            target.gameEvent(GameEvent.SHEAR, caster);
            if (!inCleave) {
                playSliceSound(caster);
            }
            return true;
        }

        double damage = context.values().power();
        if (context.has(PERK_CLEAVE)) {
            damage *= CLEAVE_DAMAGE_SCALE;
        }
        if (context.has(PERK_EXECUTE) && living.getHealth() < living.getMaxHealth() * 0.30F) {
            damage *= 2.0;
        }
        SpellDamage.Options options = new SpellDamage.Options(
                context.has(PERK_PRECISION_CRIT) ? 0.15 : 0.0,
                context.has(PERK_ARMOR_PIERCE) ? 0.50 : 0.0);
        SpellDamage.Result result = SpellDamage.hurt(context, caster, living, damage, MagicDamageTypes.SPELL, beamColor(), options);
        if (result.applied() && context.has(PERK_BLEED)) {
            ServerTickTasks.repeat(context.level(), 20, 20, BLEED_SECONDS, () -> {
                if (!living.isAlive() || caster.isRemoved()) {
                    return false;
                }
                SpellDamage.hurt(caster, caster, living, context.scaleDamage(1.0), MagicDamageTypes.SPELL, beamColor());
                return true;
            });
        }
        boolean anyApplied = result.applied();
        if (!inCleave && context.has(PERK_CLEAVE)) {
            anyApplied |= applyExtraCleaveTargets(context, target);
        }
        if (!inCleave && anyApplied) {
            playSliceSound(caster);
        }
        return anyApplied;
    }

    @Override
    public boolean applyBlock(CastContext context, BlockHitResult hit) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        if (context.has(PERK_CLEAVE) && applyExtraCleaveTargets(context, null)) {
            playSliceSound(caster);
            return true;
        }
        boolean direct = context.has(PERK_HARVEST);
        BlockPos hitPos = hit.getBlockPos();
        if (context.has(PERK_FELL_TREE) && level.getBlockState(hitPos).is(BlockTags.LOGS)) {
            if (fellTree(caster, level, hitPos, direct)) {
                playSliceSound(caster);
                return true;
            }
            return false;
        }

        int halfExtent = Math.max(1, (int) Math.round(context.values().radius()));
        ItemStack shears = new ItemStack(Items.SHEARS);
        boolean any = false;
        for (int dx = -halfExtent; dx <= halfExtent; dx++) {
            for (int dy = -halfExtent; dy <= halfExtent; dy++) {
                for (int dz = -halfExtent; dz <= halfExtent; dz++) {
                    BlockPos pos = hitPos.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof SpellHarvestable harvestable) {
                        if (WorldEdits.canModify(caster, pos)
                                && harvestable.harvestBySpell(level, pos, state, caster, direct)) {
                            any = true;
                        }
                    } else if (state.getBlock() instanceof CropBlock crop) {
                        if (crop.isMaxAge(state) && WorldEdits.breakBlock(caster, pos, ItemStack.EMPTY, direct)) {
                            any = true;
                        }
                    } else if (isShearsCuttable(state)) {
                        if (WorldEdits.breakBlock(caster, pos, shears, direct)) {
                            any = true;
                        }
                    }
                }
            }
        }
        if (any) {
            playSliceSound(caster);
        }
        return any;
    }

    @Override
    public boolean applyMiss(CastContext context) {
        if (!context.has(PERK_CLEAVE)) {
            return false;
        }
        if (applyExtraCleaveTargets(context, null)) {
            playSliceSound(context.caster());
            return true;
        }
        return false;
    }

    private boolean applyExtraCleaveTargets(CastContext context, Entity primary) {
        ServerPlayer caster = context.caster();
        List<Entity> targets = findCleaveTargets(context, caster.getEyePosition(), caster.getLookAngle(), context.values().range());
        if (primary != null) {
            targets.remove(primary);
        }
        if (targets.isEmpty()) {
            return false;
        }
        CLEAVE_PASS.set(true);
        try {
            return applyTargets(context, targets);
        } finally {
            CLEAVE_PASS.remove();
        }
    }

    private static void playSliceSound(ServerPlayer caster) {
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.85F, 1.25F);
    }

    private List<Entity> findCleaveTargets(CastContext context, Vec3 eye, Vec3 look, double range) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        Vec3 forwardXZ = new Vec3(look.x, 0.0, look.z);
        Vec3 forward = forwardXZ.lengthSqr() > 1.0E-4 ? forwardXZ.normalize() : new Vec3(0.0, 0.0, 1.0);
        Vec3 side = new Vec3(-forward.z, 0.0, forward.x);

        List<Entity> found = new ArrayList<>();
        AABB box = caster.getBoundingBox().expandTowards(look.scale(range)).inflate(CLEAVE_HALF_WIDTH + 1.0);
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, box,
                entity -> entity != caster && entity.isAlive() && canTarget(context, entity))) {
            Vec3 center = candidate.getBoundingBox().getCenter();
            Vec3 rel = center.subtract(eye);
            double along = rel.dot(forward);
            double lateral = Math.abs(rel.dot(side));
            if (along < 0.0 || along > range || lateral > CLEAVE_HALF_WIDTH + candidate.getBbWidth() * 0.5) {
                continue;
            }
            if (Math.abs(rel.y) > 2.5 + along * 0.6) {
                continue;
            }
            BlockHitResult blockHit = level.clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            if (blockHit.getType() == HitResult.Type.MISS) {
                found.add(candidate);
            }
        }
        return found;
    }

    private static boolean isShearsCuttable(BlockState state) {
        return state.is(BlockTags.LEAVES)
                || state.is(Blocks.COBWEB)
                || state.is(Blocks.VINE)
                || state.is(Blocks.GLOW_LICHEN)
                || state.getBlock() instanceof GrowingPlantBlock;
    }

    private static boolean fellTree(ServerPlayer caster, ServerLevel level, BlockPos start, boolean directToInventory) {
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(start);
        visited.add(start);
        int broken = 0;
        while (!queue.isEmpty() && broken < MAX_FELLED_LOGS) {
            BlockPos pos = queue.poll();
            if (!level.getBlockState(pos).is(BlockTags.LOGS)) {
                continue;
            }
            if (!WorldEdits.breakBlock(caster, pos, axe, directToInventory)) {
                continue;
            }
            broken++;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos next = pos.offset(dx, dy, dz);
                        if (visited.add(next) && level.getBlockState(next).is(BlockTags.LOGS)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return broken > 0;
    }
}

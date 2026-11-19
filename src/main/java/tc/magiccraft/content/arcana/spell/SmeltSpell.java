package tc.magiccraft.content.arcana.spell;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.cast.RayHitscan;
import tc.magiccraft.core.cast.RayTargeting;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.network.SpellVisualPayload;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SpellStat;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class SmeltSpell implements RaySpell {
    public static final Identifier PERK_LAVA_TOUCH = TcMagic.id("smelt/lava_touch");
    public static final Identifier PERK_COOKING = TcMagic.id("smelt/cooking");
    public static final Identifier PERK_ENRICH = TcMagic.id("smelt/enrich");
    public static final Identifier PERK_RESIDUAL_HEAT = TcMagic.id("smelt/residual_heat");
    public static final Identifier PERK_POCKET_FURNACE = TcMagic.id("smelt/pocket_furnace");
    public static final Identifier PERK_SCORCH = TcMagic.id("smelt/scorch");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_LAVA_TOUCH,
            PERK_COOKING,
            PERK_ENRICH,
            PERK_RESIDUAL_HEAT,
            PERK_POCKET_FURNACE,
            PERK_SCORCH);

    private static final double ENRICH_CHANCE = 0.20;
    private static final double SCORCH_DAMAGE = 6.0;
    private static final float SCORCH_IGNITE_SECONDS = 5.0F;

    private record CookMatch(ItemStack resultPerItem, float experience, boolean foodFree) {
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(6.0)
                .range(8.0)
                .power(16.0, SpellStat.Format.COUNT)
                .radius(2.0)
                .proficiency(5)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.GATHERING, SpellTags.FIRE);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0xFF7B2E;
    }

    @Override
    public int beamColor() {
        return 0xFF7B2E;
    }

    @Override
    public boolean requiresTarget() {
        return true;
    }

    @Override
    public List<Entity> findTargets(CastContext context, double range, double radius) {
        ServerPlayer caster = context.caster();
        if (context.has(PERK_SCORCH)) {
            RayHitscan.HitscanResult entityHit = RayHitscan.trace(
                    caster,
                    range,
                    0.5,
                    entity -> entity instanceof LivingEntity && context.canDamage(entity));
            if (entityHit.hitEntity() instanceof LivingEntity living) {
                return List.of(living);
            }
        }
        return RayTargeting.find(
                caster,
                range,
                radius,
                true,
                entity -> entity instanceof ItemEntity itemEntity
                        && !itemEntity.getItem().isEmpty()
                        && findCookRecipe(context, itemEntity.getItem()).isPresent());
    }

    @Override
    public boolean applyTargets(CastContext context, List<Entity> targets) {
        if (targets.isEmpty()) {
            return false;
        }
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        if (targets.size() == 1 && targets.getFirst() instanceof LivingEntity living && context.has(PERK_SCORCH)) {
            if (!context.canDamage(living)) {
                return false;
            }
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, living.getBoundingBox().getCenter(), beamColor());
            living.igniteForSeconds(SCORCH_IGNITE_SECONDS);
            SpellDamage.Result result = SpellDamage.hurt(
                    context,
                    caster,
                    living,
                    context.scaleDamage(SCORCH_DAMAGE),
                    MagicDamageTypes.SPELL_FIRE,
                    beamColor());
            level.playSound(null, living.getX(), living.getY(), living.getZ(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 1.1F);
            return result.applied();
        }

        int remainingBudget = Math.max(1, (int) Math.round(context.values().power()));
        boolean anySmelted = false;
        float totalXp = 0.0F;
        Vec3 lastPos = null;

        for (Entity entity : targets) {
            if (!(entity instanceof ItemEntity itemEntity) || itemEntity.getItem().isEmpty()) {
                continue;
            }
            ItemStack sourceStack = itemEntity.getItem();
            Optional<CookMatch> matchOpt = findCookRecipe(context, sourceStack);
            if (matchOpt.isEmpty()) {
                continue;
            }
            CookMatch match = matchOpt.get();
            int toSmelt = match.foodFree()
                    ? sourceStack.getCount()
                    : Math.min(sourceStack.getCount(), remainingBudget);
            if (toSmelt <= 0) {
                continue;
            }
            if (!match.foodFree()) {
                remainingBudget -= toSmelt;
            }

            int outputCount = countOutput(context, sourceStack, match.resultPerItem(), toSmelt);
            spawnItemResult(level, itemEntity.position(), match.resultPerItem(), outputCount);

            if (toSmelt >= sourceStack.getCount()) {
                itemEntity.discard();
            } else {
                ItemStack leftover = sourceStack.copy();
                leftover.shrink(toSmelt);
                itemEntity.setItem(leftover);
            }

            totalXp += match.experience() * toSmelt;
            lastPos = itemEntity.position();
            anySmelted = true;
            if (remainingBudget <= 0 && !context.has(PERK_COOKING)) {
                break;
            }
        }

        if (anySmelted && lastPos != null) {
            if (context.has(PERK_RESIDUAL_HEAT) && totalXp > 0.0F) {
                awardXp(level, lastPos, totalXp);
            }
            SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, lastPos, beamColor());
            level.playSound(null, lastPos.x, lastPos.y, lastPos.z,
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7F, 1.3F);
            level.sendParticles(ParticleTypes.FLAME, lastPos.x, lastPos.y + 0.25, lastPos.z, 10, 0.25, 0.2, 0.25, 0.02);
        }
        return anySmelted;
    }

    @Override
    public boolean applyFallback(CastContext context) {
        if (context.has(PERK_LAVA_TOUCH) && tryLavaTouch(context)) {
            return true;
        }
        if (context.has(PERK_POCKET_FURNACE) && tryPocketFurnace(context)) {
            return true;
        }
        return false;
    }

    private boolean tryLavaTouch(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        Vec3 eye = caster.getEyePosition();
        Vec3 maxEnd = eye.add(caster.getLookAngle().scale(context.values().range()));
        BlockHitResult hit = level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        ItemStack blockAsItem = new ItemStack(state.getBlock().asItem());
        if (blockAsItem.isEmpty()) {
            return false;
        }
        Optional<CookMatch> matchOpt = findCookRecipe(context, blockAsItem);
        if (matchOpt.isEmpty()) {
            return false;
        }
        CookMatch match = matchOpt.get();
        ItemStack result = match.resultPerItem();
        if (result.getItem() instanceof BlockItem blockItem) {
            if (!WorldEdits.breakBlockSilently(caster, pos)) {
                return false;
            }
            WorldEdits.placeBlock(caster, pos, blockItem.getBlock().defaultBlockState(), hit.getDirection());
        } else {
            if (!WorldEdits.breakBlockSilently(caster, pos)) {
                return false;
            }
            int outCount = countOutput(context, blockAsItem, result, 1);
            spawnItemResult(level, Vec3.atCenterOf(pos), result, outCount);
        }
        if (context.has(PERK_RESIDUAL_HEAT) && match.experience() > 0.0F) {
            awardXp(level, Vec3.atCenterOf(pos), match.experience());
        }
        SpellVisualPayload.broadcast(caster, SpellVisualPayload.Kind.BEAM, -1, hit.getLocation(), beamColor());
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.75F, 1.1F);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                12, 0.3, 0.3, 0.3, 0.03);
        return true;
    }

    private boolean tryPocketFurnace(CastContext context) {
        ServerPlayer caster = context.caster();
        ServerLevel level = context.level();
        ItemStack offhand = caster.getOffhandItem();
        if (offhand.isEmpty()) {
            return false;
        }
        Optional<CookMatch> matchOpt = findCookRecipe(context, offhand);
        if (matchOpt.isEmpty()) {
            return false;
        }
        CookMatch match = matchOpt.get();
        int count = offhand.getCount();
        int outputCount = countOutput(context, offhand, match.resultPerItem(), count);

        ItemStack firstBatch = match.resultPerItem().copy();
        int maxStack = firstBatch.getMaxStackSize();
        int placedInOffhand = Math.min(maxStack, outputCount);
        firstBatch.setCount(placedInOffhand);
        caster.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, firstBatch);
        int overflow = outputCount - placedInOffhand;
        while (overflow > 0) {
            ItemStack extra = match.resultPerItem().copy();
            int batch = Math.min(maxStack, overflow);
            extra.setCount(batch);
            if (!caster.getInventory().add(extra) && !extra.isEmpty()) {
                spawnItemResult(level, caster.position(), extra, extra.getCount());
            }
            overflow -= batch;
        }
        if (context.has(PERK_RESIDUAL_HEAT) && match.experience() > 0.0F) {
            awardXp(level, caster.position(), match.experience() * count);
        }
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.75F, 1.3F);
        return true;
    }

    private static Optional<CookMatch> findCookRecipe(CastContext context, ItemStack stack) {
        ServerLevel level = context.level();
        SingleRecipeInput input = new SingleRecipeInput(stack.copyWithCount(1));
        if (context.has(PERK_COOKING)) {
            Optional<CookMatch> smoking = lookupCooking(level, RecipeType.SMOKING, input, true);
            if (smoking.isPresent()) {
                return smoking;
            }
        }
        return lookupCooking(level, RecipeType.SMELTING, input, false);
    }

    private static <T extends AbstractCookingRecipe> Optional<CookMatch> lookupCooking(
            ServerLevel level,
            RecipeType<T> recipeType,
            SingleRecipeInput input,
            boolean foodFree) {
        Optional<RecipeHolder<T>> holder = level.recipeAccess().getRecipeFor(recipeType, input, level);
        if (holder.isEmpty()) {
            return Optional.empty();
        }
        T recipe = holder.get().value();
        ItemStack result = recipe.assemble(input);
        if (result.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CookMatch(result, recipe.experience(), foodFree));
    }

    private static int countOutput(CastContext context, ItemStack input, ItemStack resultPerItem, int inputCount) {
        int perItem = Math.max(1, resultPerItem.getCount());
        int total = inputCount * perItem;
        if (context.has(PERK_ENRICH) && isOreInput(input)) {
            for (int index = 0; index < inputCount; index++) {
                if (context.level().getRandom().nextDouble() < ENRICH_CHANCE) {
                    total += perItem;
                }
            }
        }
        return total;
    }

    private static boolean isOreInput(ItemStack input) {
        return input.is(Tags.Items.ORES) || input.is(Tags.Items.RAW_MATERIALS);
    }

    private static void spawnItemResult(ServerLevel level, Vec3 pos, ItemStack template, int count) {
        int maxStack = Math.max(1, template.getMaxStackSize());
        int remaining = count;
        while (remaining > 0) {
            int batch = Math.min(maxStack, remaining);
            ItemStack stack = template.copy();
            stack.setCount(batch);
            ItemEntity spawned = new ItemEntity(level, pos.x, pos.y, pos.z, stack);
            spawned.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(spawned);
            remaining -= batch;
        }
    }

    private static void awardXp(ServerLevel level, Vec3 pos, float totalXp) {
        int whole = (int) Math.floor(totalXp);
        float fraction = totalXp - whole;
        if (fraction > 0.0F && level.getRandom().nextFloat() < fraction) {
            whole++;
        }
        if (whole <= 0 && totalXp > 0.0F) {
            whole = 1;
        }
        if (whole > 0) {
            ExperienceOrb.award(level, pos, whole);
        }
    }
}

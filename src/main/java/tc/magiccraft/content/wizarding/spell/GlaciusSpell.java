package tc.magiccraft.content.wizarding.spell;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import tc.magiccraft.TcMagic;
import tc.magiccraft.core.MagicDamageTypes;
import tc.magiccraft.core.MagicEffects;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.cast.WorldEdits;
import tc.magiccraft.core.effect.SpellMarks;
import tc.magiccraft.core.entity.SpellBolt;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.SpellTags;
import tc.magiccraft.core.spell.SpellValues;

public final class GlaciusSpell implements ProjectileSpell {
    public static final Identifier PERK_FREEZE = TcMagic.id("glacius/freeze");
    public static final Identifier PERK_SHATTER = TcMagic.id("glacius/shatter");
    public static final Identifier PERK_FROST_NOVA = TcMagic.id("glacius/frost_nova");
    public static final Identifier PERK_ICE_FORM = TcMagic.id("glacius/ice_form");
    public static final Identifier PERK_DEEP_CHILL = TcMagic.id("glacius/deep_chill");
    public static final Identifier PERK_ENCASE_ICE = TcMagic.id("glacius/encase_ice");
    public static final Identifier PERK_ICE_ARMOR = TcMagic.id("glacius/ice_armor");

    private static final Set<Identifier> ALL_PERKS = Set.of(
            PERK_FREEZE,
            PERK_SHATTER,
            PERK_FROST_NOVA,
            PERK_ICE_FORM,
            PERK_DEEP_CHILL,
            PERK_ENCASE_ICE,
            PERK_ICE_ARMOR);

    private static final Identifier MARK_ENCASE = TcMagic.id("glacius_encase");
    private static final int FREEZE_TICKS = 30;
    private static final int ENCASE_TICKS = 80;
    private static final int ICE_ARMOR_TICKS = 160;
    private static final float ICE_ARMOR_ABSORPTION = 6.0F;
    private static final double FROST_NOVA_RADIUS = 3.0;
    private static final int ICE_FORM_RADIUS = 2;

    static {
        SpellMarks.registerIncomingDamageHandler(MARK_ENCASE, (event, entry) -> {
            event.setAmount((float) (event.getAmount() * entry.value()));
            SpellMarks.clear(event.getEntity(), MARK_ENCASE);
        });
    }

    @Override
    public SpellValues defaults() {
        return SpellValues.builder()
                .cooldown(6.0)
                .range(24.0)
                .duration(4.0)
                .scaledPower(7.0)
                .proficiency(10)
                .build();
    }

    @Override
    public Set<Identifier> tags() {
        return Set.of(SpellTags.COMBAT, SpellTags.CONTROL, SpellTags.ICE);
    }

    @Override
    public Set<Identifier> perks() {
        return ALL_PERKS;
    }

    @Override
    public int themeColor() {
        return 0x8BE9FF;
    }

    @Override
    public boolean disruptive() {
        return true;
    }

    @Override
    public int trailColor() {
        return 0x8BE9FF;
    }

    @Override
    public double speed() {
        return 2.2;
    }

    @Override
    public void launch(CastContext context) {
        if (context.has(PERK_ICE_ARMOR)) {
            SpellDamage.grantAbsorption(context.caster(), ICE_ARMOR_ABSORPTION, ICE_ARMOR_TICKS);
        }
        SpellBolt.launch(context);
    }

    @Override
    public void onHit(CastContext context, Entity target) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        boolean chilled = living.hasEffect(MobEffects.SLOWNESS) || living.hasEffect(MagicEffects.FROZEN) || living.isFullyFrozen();
        double damage = context.values().power() * (context.has(PERK_SHATTER) && chilled ? 1.5 : 1.0);
        SpellDamage.hurt(context, context.caster(), living, damage, MagicDamageTypes.SPELL, trailColor());

        int slowAmp = context.has(PERK_DEEP_CHILL) ? 2 : 1;
        int slowTicks = Math.max(1, context.values().durationTicks());
        if (living.isAlive() && context.canControl(living)) {
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slowTicks, slowAmp, false, true), context.caster());
            if (context.has(PERK_FREEZE)) {
                living.setDeltaMovement(0.0, Math.min(0.0, living.getDeltaMovement().y), 0.0);
                living.hurtMarked = true;
                living.addEffect(new MobEffectInstance(MagicEffects.FROZEN, FREEZE_TICKS, 0, false, true), context.caster());
            }
            if (context.has(PERK_ENCASE_ICE) && living.getHealth() < living.getMaxHealth() * 0.25F) {
                living.addEffect(new MobEffectInstance(MagicEffects.STUNNED, ENCASE_TICKS, 0, false, true), context.caster());
                living.addEffect(new MobEffectInstance(MagicEffects.FROZEN, ENCASE_TICKS, 0, false, true), context.caster());
                SpellMarks.apply(living, MARK_ENCASE, ENCASE_TICKS, 2.0, context.caster());
            }
        }
        if (context.has(PERK_FROST_NOVA)) {
            applyFrostNova(context, living.getBoundingBox().getCenter(), living, slowTicks, slowAmp);
        }
        if (context.has(PERK_ICE_FORM)) {
            freezeLiquidsAround(context.caster(), living.blockPosition());
        }
        context.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.65F, 1.5F);
        context.level().sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.5), target.getZ(), 14, 0.35, 0.35, 0.35, 0.06);
    }

    @Override
    public void onHitBlock(CastContext context, BlockHitResult hit) {
        if (context.has(PERK_FROST_NOVA)) {
            int slowAmp = context.has(PERK_DEEP_CHILL) ? 2 : 1;
            int slowTicks = Math.max(1, context.values().durationTicks());
            applyFrostNova(context, hit.getLocation(), null, slowTicks, slowAmp);
        }
        if (context.has(PERK_ICE_FORM)) {
            freezeLiquidsAround(context.caster(), hit.getBlockPos());
        }
    }

    private static void applyFrostNova(
            CastContext context,
            Vec3 center,
            Entity excluded,
            int slowTicks,
            int slowAmp) {
        double radiusSqr = FROST_NOVA_RADIUS * FROST_NOVA_RADIUS;
        for (LivingEntity candidate : context.level().getEntitiesOfClass(
                LivingEntity.class,
                new AABB(center, center).inflate(FROST_NOVA_RADIUS),
                entity -> entity != excluded && entity.isAlive()
                        && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radiusSqr
                        && context.canControl(entity))) {
            candidate.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, slowTicks, slowAmp, false, true), context.caster());
        }
    }

    private static void freezeLiquidsAround(ServerPlayer caster, BlockPos center) {
        ServerLevel level = caster.level();
        for (int dx = -ICE_FORM_RADIUS; dx <= ICE_FORM_RADIUS; dx++) {
            for (int dy = -ICE_FORM_RADIUS; dy <= ICE_FORM_RADIUS; dy++) {
                for (int dz = -ICE_FORM_RADIUS; dz <= ICE_FORM_RADIUS; dz++) {
                    if (dx * dx + dy * dy + dz * dz > ICE_FORM_RADIUS * ICE_FORM_RADIUS) {
                        continue;
                    }
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.WATER) && state.getFluidState().isSource()) {
                        WorldEdits.placeBlock(caster, pos, Blocks.ICE.defaultBlockState(), Direction.UP);
                    } else if (state.is(Blocks.LAVA)) {
                        BlockState replacement = state.getFluidState().isSource()
                                ? Blocks.OBSIDIAN.defaultBlockState()
                                : Blocks.COBBLESTONE.defaultBlockState();
                        WorldEdits.placeBlock(caster, pos, replacement, Direction.UP);
                    }
                }
            }
        }
    }
}

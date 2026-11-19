package tc.magiccraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import tc.magiccraft.core.MagicRegistries;
import tc.magiccraft.core.cast.SpellDamage;
import tc.magiccraft.core.spell.CastContext;
import tc.magiccraft.core.spell.CastForm;
import tc.magiccraft.core.spell.ProjectileSpell;
import tc.magiccraft.core.spell.RaySpell;
import tc.magiccraft.core.spell.SelfSpell;
import tc.magiccraft.core.spell.Spell;
import tc.magiccraft.core.spell.SpellValues;
import tc.magiccraft.core.spell.SustainedSpell;

/** Spells that only record what happened to them, one for every cast form. */
final class TestSpells {
    static final int COOLDOWN_TICKS = 40;
    static final int CHANNEL_TICKS = 10;
    static final double BOLT_RANGE = 4.0;
    static final double RAY_RANGE = 8.0;

    private static final DeferredRegister<Spell> SPELLS = DeferredRegister.create(MagicRegistries.SPELL_KEY, TcMagicGameTests.MODID);
    private static final List<Event> EVENTS = new ArrayList<>();
    private static final List<BlockHitEvent> BLOCK_EVENTS = new ArrayList<>();

    static final Identifier SELF_A = self("self_a");
    static final Identifier SELF_B = self("self_b");
    static final Identifier SELF_NO_TARGET = register("self_no_target", new SelfSpell() {
        @Override
        public SpellValues defaults() {
            return new SpellValues(COOLDOWN_TICKS, 0.0, 0, 10);
        }

        @Override
        public boolean apply(CastContext context) {
            return false;
        }
    });
    static final Identifier TOGGLE = sustained("toggle", CastForm.TOGGLE, true);
    static final Identifier CHANNEL = sustained("channel", CastForm.CHANNEL, true);
    static final Identifier CHANNEL_NO_TARGET = sustained("channel_no_target", CastForm.CHANNEL, false);
    static final Identifier BOLT = register("bolt", new ProjectileSpell() {
        @Override
        public SpellValues defaults() {
            return new SpellValues(COOLDOWN_TICKS, BOLT_RANGE, 0, 10);
        }

        @Override
        public boolean disruptive() {
            return true;
        }

        @Override
        public void onHit(CastContext context, Entity target) {
            record(context, "hit", target);
        }
    });
    static final Identifier RAY = register("ray", new RaySpell() {
        @Override
        public SpellValues defaults() {
            return new SpellValues(COOLDOWN_TICKS, RAY_RANGE, 0, 10);
        }

        @Override
        public boolean canTarget(Entity entity) {
            return entity instanceof LivingEntity;
        }

        @Override
        public void apply(CastContext context, Entity target) {
            record(context, "hit", target);
        }
    });
    static final Identifier RAY_REQUIRES_TARGET = register("ray_requires_target", new RaySpell() {
        @Override
        public SpellValues defaults() {
            return new SpellValues(COOLDOWN_TICKS, RAY_RANGE, 0, 10);
        }

        @Override
        public boolean requiresTarget() {
            return true;
        }

        @Override
        public boolean canTarget(Entity entity) {
            return entity instanceof LivingEntity;
        }

        @Override
        public void apply(CastContext context, Entity target) {
            record(context, "hit", target);
        }
    });
    static final Identifier BLOCK_RAY = register("block_ray", new RaySpell() {
        @Override
        public Target target() {
            return Target.BLOCK;
        }

        @Override
        public SpellValues defaults() {
            return new SpellValues(COOLDOWN_TICKS, RAY_RANGE, 0, 10);
        }

        @Override
        public boolean applyBlock(CastContext context, BlockHitResult hit) {
            if (!context.level().getBlockState(hit.getBlockPos()).is(Blocks.GOLD_BLOCK)) {
                return false;
            }
            BLOCK_EVENTS.add(new BlockHitEvent(context.caster(), context.spellId(), hit.getBlockPos().immutable(), hit.getDirection()));
            return true;
        }
    });
    static final Identifier ENTITY_OR_BLOCK_RAY = register("entity_or_block_ray", new RaySpell() {
        @Override
        public Target target() {
            return Target.ENTITY_OR_BLOCK;
        }

        @Override
        public SpellValues defaults() {
            return new SpellValues(COOLDOWN_TICKS, RAY_RANGE, 0, 10);
        }

        @Override
        public boolean canTarget(Entity entity) {
            return entity instanceof LivingEntity;
        }

        @Override
        public void apply(CastContext context, Entity target) {
            record(context, "hit", target);
        }

        @Override
        public boolean applyBlock(CastContext context, BlockHitResult hit) {
            if (!context.level().getBlockState(hit.getBlockPos()).is(Blocks.GOLD_BLOCK)) {
                return false;
            }
            BLOCK_EVENTS.add(new BlockHitEvent(context.caster(), context.spellId(), hit.getBlockPos().immutable(), hit.getDirection()));
            return true;
        }
    });
    static final Identifier FROST_CONTROL_BOLT = register("frost_control_bolt", new ProjectileSpell() {
        @Override
        public SpellValues defaults() {
            return SpellValues.builder().cooldown(2.0).range(16.0).duration(3.0).scaledPower(4.0).proficiency(10).build();
        }

        @Override
        public boolean disruptive() {
            return true;
        }

        @Override
        public void onHit(CastContext context, Entity target) {
            SpellDamage.hurt(context, target, context.values().power());
            if (target instanceof LivingEntity living && context.canControl(living)) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, context.values().durationTicks(), 1), context.caster());
            }
        }
    });

    private TestSpells() {
    }

    record Event(ServerPlayer caster, Identifier spell, String kind, @Nullable Entity target) {
    }

    record BlockHitEvent(ServerPlayer caster, Identifier spell, BlockPos pos, Direction face) {
    }

    static void register(IEventBus modEventBus) {
        SPELLS.register(modEventBus);
    }

    static int count(ServerPlayer caster, Identifier spell, String kind) {
        return (int) EVENTS.stream().filter(event -> event.caster() == caster && event.spell().equals(spell) && event.kind().equals(kind)).count();
    }

    static List<Entity> targets(ServerPlayer caster, Identifier spell) {
        return EVENTS.stream().filter(event -> event.caster() == caster && event.spell().equals(spell) && event.target() != null).map(Event::target).toList();
    }

    static List<BlockHitEvent> blockHits(ServerPlayer caster, Identifier spell) {
        return BLOCK_EVENTS.stream().filter(event -> event.caster() == caster && event.spell().equals(spell)).toList();
    }

    private static void record(CastContext context, String kind, @Nullable Entity target) {
        EVENTS.add(new Event(context.caster(), context.spellId(), kind, target));
    }

    private static Identifier self(String name) {
        return register(name, new SelfSpell() {
            @Override
            public SpellValues defaults() {
                return new SpellValues(COOLDOWN_TICKS, 0.0, 0, 10);
            }

            @Override
            public boolean apply(CastContext context) {
                record(context, "apply", null);
                return true;
            }
        });
    }

    private static Identifier sustained(String name, CastForm form, boolean hasTarget) {
        return register(name, new SustainedSpell() {
            @Override
            public CastForm form() {
                return form;
            }

            @Override
            public SpellValues defaults() {
                return new SpellValues(COOLDOWN_TICKS, 0.0, form == CastForm.CHANNEL ? CHANNEL_TICKS : 0, 10);
            }

            @Override
            public Optional<Effect> begin(CastContext context) {
                if (!hasTarget) {
                    return Optional.empty();
                }
                record(context, "begin", null);
                return Optional.of(() -> record(context, "end", null));
            }
        });
    }

    private static Identifier register(String name, Spell spell) {
        DeferredHolder<Spell, Spell> holder = SPELLS.register(name, () -> spell);
        return holder.getId();
    }
}

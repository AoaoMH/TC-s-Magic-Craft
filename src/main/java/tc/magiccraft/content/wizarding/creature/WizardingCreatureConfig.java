package tc.magiccraft.content.wizarding.creature;

import net.neoforged.neoforge.common.ModConfigSpec;
import tc.magiccraft.core.spell.SpellConfig;

/** Tunable server config values under {@code [creatures]} for wizarding creatures and bosses. */
public final class WizardingCreatureConfig {
    public static final double DEFAULT_PIXIE_HEALTH = 8.0;
    public static final double DEFAULT_PIXIE_DAMAGE = 2.0;
    public static final double DEFAULT_PIXIE_LEVITATION_CHANCE = 0.25;
    public static final int DEFAULT_PIXIE_LEVITATION_TICKS = 20;

    public static final double DEFAULT_NIFFLER_HEALTH = 10.0;
    public static final double DEFAULT_NIFFLER_PICKUP_RANGE = 6.0;
    public static final int DEFAULT_NIFFLER_DIG_TICKS = 60;
    public static final int DEFAULT_NIFFLER_REST_TICKS = 2400;

    public static final double DEFAULT_DEMENTOR_HEALTH = 40.0;
    public static final double DEFAULT_DEMENTOR_ARMOR = 4.0;
    public static final double DEFAULT_DEMENTOR_CHILL_RADIUS = 8.0;
    public static final double DEFAULT_DEMENTOR_DRAIN_RANGE = 2.0;
    public static final double DEFAULT_DEMENTOR_DRAIN_BREAK_RANGE = 3.0;
    public static final int DEFAULT_DEMENTOR_DRAIN_CHANNEL_TICKS = 40;
    public static final double DEFAULT_DEMENTOR_DRAIN_DAMAGE = 6.0;
    public static final double DEFAULT_DEMENTOR_DRAIN_HEAL = 6.0;
    public static final double DEFAULT_DEMENTOR_DRAIN_INTERRUPT_DAMAGE = 6.0;

    public static final int DEFAULT_BOSS_RESET_TICKS = 400;

    public static final double DEFAULT_TROLL_HEALTH = 200.0;
    public static final double DEFAULT_TROLL_ARMOR = 8.0;
    public static final double DEFAULT_TROLL_SWING_DAMAGE = 12.0;
    public static final double DEFAULT_TROLL_SWING_RANGE = 3.0;
    public static final int DEFAULT_TROLL_SWING_INTERVAL_TICKS = 30;
    public static final int DEFAULT_TROLL_SLAM_INTERVAL_TICKS = 200;
    public static final int DEFAULT_TROLL_SLAM_WINDUP_TICKS = 30;
    public static final double DEFAULT_TROLL_SLAM_RADIUS = 6.0;
    public static final double DEFAULT_TROLL_SLAM_DAMAGE = 10.0;
    public static final int DEFAULT_TROLL_THROW_INTERVAL_TICKS = 120;
    public static final double DEFAULT_TROLL_THROW_MIN_RANGE = 8.0;
    public static final double DEFAULT_TROLL_THROW_MAX_RANGE = 20.0;
    public static final double DEFAULT_TROLL_THROW_DAMAGE = 8.0;
    public static final double DEFAULT_TROLL_ENRAGE_HEALTH_FRACTION = 0.30;
    public static final double DEFAULT_TROLL_ENRAGE_SPEED_BONUS = 0.30;
    public static final double DEFAULT_TROLL_ENRAGE_COOLDOWN_REDUCTION = 0.30;
    public static final double DEFAULT_TROLL_LEVITATE_PUNISH_DAMAGE = 30.0;
    public static final int DEFAULT_TROLL_STUN_TICKS = 100;
    public static final double DEFAULT_TROLL_STUN_VULNERABILITY_BONUS = 0.50;
    public static final int DEFAULT_TROLL_DISARM_TICKS = 240;

    public static final double DEFAULT_ARCHMAGE_HEALTH = 400.0;
    public static final double DEFAULT_ARCHMAGE_ARMOR = 6.0;
    public static final int DEFAULT_ARCHMAGE_BOLT_INTERVAL_TICKS = 60;
    public static final double DEFAULT_ARCHMAGE_BOLT_DAMAGE = 6.0;
    public static final int DEFAULT_ARCHMAGE_BOLT_BURST_COUNT = 3;
    public static final double DEFAULT_ARCHMAGE_BLINK_TRIGGER_RANGE = 4.0;
    public static final int DEFAULT_ARCHMAGE_BLINK_INTERVAL_TICKS = 120;
    public static final double DEFAULT_ARCHMAGE_BLINK_MIN_DISTANCE = 10.0;
    public static final double DEFAULT_ARCHMAGE_BLINK_MAX_DISTANCE = 14.0;
    public static final int DEFAULT_ARCHMAGE_DRAIN_INTERVAL_TICKS = 240;
    public static final double DEFAULT_ARCHMAGE_DRAIN_RANGE = 10.0;
    public static final int DEFAULT_ARCHMAGE_DRAIN_CHANNEL_TICKS = 60;
    public static final double DEFAULT_ARCHMAGE_DRAIN_DAMAGE_PER_SEC = 4.0;
    public static final int DEFAULT_ARCHMAGE_SHIELD_HITS_REQUIRED = 3;
    public static final int DEFAULT_ARCHMAGE_SHIELD_DURATION_TICKS = 500;
    public static final int DEFAULT_ARCHMAGE_STUN_TICKS = 120;
    public static final double DEFAULT_ARCHMAGE_STUN_VULNERABILITY_BONUS = 0.25;
    public static final int DEFAULT_ARCHMAGE_SUMMON_COUNT = 2;

    private static boolean loaded;
    private static ModConfigSpec.DoubleValue pixieHealth;
    private static ModConfigSpec.DoubleValue pixieDamage;
    private static ModConfigSpec.DoubleValue pixieLevitationChance;
    private static ModConfigSpec.IntValue pixieLevitationTicks;

    private static ModConfigSpec.DoubleValue nifflerHealth;
    private static ModConfigSpec.DoubleValue nifflerPickupRange;
    private static ModConfigSpec.IntValue nifflerDigTicks;
    private static ModConfigSpec.IntValue nifflerRestTicks;

    private static ModConfigSpec.DoubleValue dementorHealth;
    private static ModConfigSpec.DoubleValue dementorArmor;
    private static ModConfigSpec.DoubleValue dementorChillRadius;
    private static ModConfigSpec.DoubleValue dementorDrainRange;
    private static ModConfigSpec.DoubleValue dementorDrainBreakRange;
    private static ModConfigSpec.IntValue dementorDrainChannelTicks;
    private static ModConfigSpec.DoubleValue dementorDrainDamage;
    private static ModConfigSpec.DoubleValue dementorDrainHeal;
    private static ModConfigSpec.DoubleValue dementorDrainInterruptDamage;

    private static ModConfigSpec.IntValue bossResetTicks;

    private static ModConfigSpec.DoubleValue trollHealth;
    private static ModConfigSpec.DoubleValue trollArmor;
    private static ModConfigSpec.DoubleValue trollSwingDamage;
    private static ModConfigSpec.DoubleValue trollSwingRange;
    private static ModConfigSpec.IntValue trollSwingIntervalTicks;
    private static ModConfigSpec.IntValue trollSlamIntervalTicks;
    private static ModConfigSpec.IntValue trollSlamWindupTicks;
    private static ModConfigSpec.DoubleValue trollSlamRadius;
    private static ModConfigSpec.DoubleValue trollSlamDamage;
    private static ModConfigSpec.IntValue trollThrowIntervalTicks;
    private static ModConfigSpec.DoubleValue trollThrowMinRange;
    private static ModConfigSpec.DoubleValue trollThrowMaxRange;
    private static ModConfigSpec.DoubleValue trollThrowDamage;
    private static ModConfigSpec.DoubleValue trollEnrageHealthFraction;
    private static ModConfigSpec.DoubleValue trollEnrageSpeedBonus;
    private static ModConfigSpec.DoubleValue trollEnrageCooldownReduction;
    private static ModConfigSpec.DoubleValue trollLevitatePunishDamage;
    private static ModConfigSpec.IntValue trollStunTicks;
    private static ModConfigSpec.DoubleValue trollStunVulnerabilityBonus;
    private static ModConfigSpec.IntValue trollDisarmTicks;

    private static ModConfigSpec.DoubleValue archmageHealth;
    private static ModConfigSpec.DoubleValue archmageArmor;
    private static ModConfigSpec.IntValue archmageBoltIntervalTicks;
    private static ModConfigSpec.DoubleValue archmageBoltDamage;
    private static ModConfigSpec.IntValue archmageBoltBurstCount;
    private static ModConfigSpec.DoubleValue archmageBlinkTriggerRange;
    private static ModConfigSpec.IntValue archmageBlinkIntervalTicks;
    private static ModConfigSpec.DoubleValue archmageBlinkMinDistance;
    private static ModConfigSpec.DoubleValue archmageBlinkMaxDistance;
    private static ModConfigSpec.IntValue archmageDrainIntervalTicks;
    private static ModConfigSpec.DoubleValue archmageDrainRange;
    private static ModConfigSpec.IntValue archmageDrainChannelTicks;
    private static ModConfigSpec.DoubleValue archmageDrainDamagePerSec;
    private static ModConfigSpec.IntValue archmageShieldHitsRequired;
    private static ModConfigSpec.IntValue archmageShieldDurationTicks;
    private static ModConfigSpec.IntValue archmageStunTicks;
    private static ModConfigSpec.DoubleValue archmageStunVulnerabilityBonus;
    private static ModConfigSpec.IntValue archmageSummonCount;

    private WizardingCreatureConfig() {
    }

    public static void define(SpellConfig config) {
        config.defineSection("creatures", builder -> {
            builder.push("cornish_pixie");
            pixieHealth = builder.comment("Maximum health of a Cornish Pixie.")
                    .defineInRange("max_health", DEFAULT_PIXIE_HEALTH, 1.0, 1000.0);
            pixieDamage = builder.comment("Melee damage dealt per Cornish Pixie hit.")
                    .defineInRange("attack_damage", DEFAULT_PIXIE_DAMAGE, 0.0, 100.0);
            pixieLevitationChance = builder.comment("Chance for a Cornish Pixie hit on a player to inflict Levitation.")
                    .defineInRange("levitation_chance", DEFAULT_PIXIE_LEVITATION_CHANCE, 0.0, 1.0);
            pixieLevitationTicks = builder.comment("Duration of Cornish Pixie Levitation in ticks.")
                    .defineInRange("levitation_ticks", DEFAULT_PIXIE_LEVITATION_TICKS, 0, 1200);
            builder.pop();

            builder.push("niffler");
            nifflerHealth = builder.comment("Maximum health of a Niffler.")
                    .defineInRange("max_health", DEFAULT_NIFFLER_HEALTH, 1.0, 1000.0);
            nifflerPickupRange = builder.comment("Radius in blocks within which a Niffler picks up shiny items.")
                    .defineInRange("pickup_range", DEFAULT_NIFFLER_PICKUP_RANGE, 1.0, 32.0);
            nifflerDigTicks = builder.comment("Ticks spent digging after being fed a gold nugget.")
                    .defineInRange("dig_ticks", DEFAULT_NIFFLER_DIG_TICKS, 1, 1200);
            nifflerRestTicks = builder.comment("Cooldown ticks after digging before a Niffler accepts another gold nugget.")
                    .defineInRange("rest_ticks", DEFAULT_NIFFLER_REST_TICKS, 0, 72000);
            builder.pop();

            builder.push("dementor");
            dementorHealth = builder.comment("Maximum health of a Dementor.")
                    .defineInRange("max_health", DEFAULT_DEMENTOR_HEALTH, 1.0, 1000.0);
            dementorArmor = builder.comment("Armor value of a Dementor.")
                    .defineInRange("armor", DEFAULT_DEMENTOR_ARMOR, 0.0, 30.0);
            dementorChillRadius = builder.comment("Radius in blocks around a Dementor that applies Darkness and Slowness.")
                    .defineInRange("chill_radius", DEFAULT_DEMENTOR_CHILL_RADIUS, 0.0, 32.0);
            dementorDrainRange = builder.comment("Distance in blocks at which a Dementor starts draining a target.")
                    .defineInRange("drain_range", DEFAULT_DEMENTOR_DRAIN_RANGE, 0.5, 16.0);
            dementorDrainBreakRange = builder.comment("Distance in blocks beyond which a Dementor's drain channel breaks.")
                    .defineInRange("drain_break_range", DEFAULT_DEMENTOR_DRAIN_BREAK_RANGE, 0.5, 24.0);
            dementorDrainChannelTicks = builder.comment("Ticks required for a Dementor to finish draining a target.")
                    .defineInRange("drain_channel_ticks", DEFAULT_DEMENTOR_DRAIN_CHANNEL_TICKS, 1, 1200);
            dementorDrainDamage = builder.comment("Magic damage dealt at the end of a Dementor's drain channel.")
                    .defineInRange("drain_damage", DEFAULT_DEMENTOR_DRAIN_DAMAGE, 0.0, 200.0);
            dementorDrainHeal = builder.comment("Health restored to a Dementor when its drain channel completes.")
                    .defineInRange("drain_heal", DEFAULT_DEMENTOR_DRAIN_HEAL, 0.0, 200.0);
            dementorDrainInterruptDamage = builder.comment("Single-hit damage threshold that interrupts a Dementor's drain channel.")
                    .defineInRange("drain_interrupt_damage", DEFAULT_DEMENTOR_DRAIN_INTERRUPT_DAMAGE, 0.0, 200.0);
            builder.pop();

            builder.push("boss");
            bossResetTicks = builder.comment("Ticks without a valid combat target before a boss heals to full and resets.")
                    .defineInRange("reset_ticks", DEFAULT_BOSS_RESET_TICKS, 20, 72000);
            builder.pop();

            builder.push("troll");
            trollHealth = builder.comment("Maximum health of a Troll boss.")
                    .defineInRange("max_health", DEFAULT_TROLL_HEALTH, 1.0, 5000.0);
            trollArmor = builder.comment("Armor value of a Troll boss.")
                    .defineInRange("armor", DEFAULT_TROLL_ARMOR, 0.0, 30.0);
            trollSwingDamage = builder.comment("Melee club swing damage of a Troll.")
                    .defineInRange("swing_damage", DEFAULT_TROLL_SWING_DAMAGE, 0.0, 200.0);
            trollSwingRange = builder.comment("Melee swing reach of a Troll in blocks.")
                    .defineInRange("swing_range", DEFAULT_TROLL_SWING_RANGE, 1.0, 16.0);
            trollSwingIntervalTicks = builder.comment("Minimum ticks between Troll melee swings.")
                    .defineInRange("swing_interval_ticks", DEFAULT_TROLL_SWING_INTERVAL_TICKS, 5, 600);
            trollSlamIntervalTicks = builder.comment("Base interval in ticks between Troll ground slams.")
                    .defineInRange("slam_interval_ticks", DEFAULT_TROLL_SLAM_INTERVAL_TICKS, 20, 2400);
            trollSlamWindupTicks = builder.comment("Windup ticks while the Troll holds its club overhead before slamming.")
                    .defineInRange("slam_windup_ticks", DEFAULT_TROLL_SLAM_WINDUP_TICKS, 10, 200);
            trollSlamRadius = builder.comment("Ground impact radius of a Troll slam in blocks.")
                    .defineInRange("slam_radius", DEFAULT_TROLL_SLAM_RADIUS, 1.0, 24.0);
            trollSlamDamage = builder.comment("Damage dealt to grounded targets by a Troll slam.")
                    .defineInRange("slam_damage", DEFAULT_TROLL_SLAM_DAMAGE, 0.0, 200.0);
            trollThrowIntervalTicks = builder.comment("Base interval in ticks between Troll boulder throws.")
                    .defineInRange("throw_interval_ticks", DEFAULT_TROLL_THROW_INTERVAL_TICKS, 20, 2400);
            trollThrowMinRange = builder.comment("Minimum target distance in blocks to throw a boulder.")
                    .defineInRange("throw_min_range", DEFAULT_TROLL_THROW_MIN_RANGE, 1.0, 32.0);
            trollThrowMaxRange = builder.comment("Maximum target distance in blocks to throw a boulder.")
                    .defineInRange("throw_max_range", DEFAULT_TROLL_THROW_MAX_RANGE, 2.0, 64.0);
            trollThrowDamage = builder.comment("Damage dealt by a Troll boulder.")
                    .defineInRange("throw_damage", DEFAULT_TROLL_THROW_DAMAGE, 0.0, 200.0);
            trollEnrageHealthFraction = builder.comment("Health fraction below which a Troll enrages.")
                    .defineInRange("enrage_health_fraction", DEFAULT_TROLL_ENRAGE_HEALTH_FRACTION, 0.0, 1.0);
            trollEnrageSpeedBonus = builder.comment("Movement speed multiplier added while a Troll is enraged.")
                    .defineInRange("enrage_speed_bonus", DEFAULT_TROLL_ENRAGE_SPEED_BONUS, 0.0, 3.0);
            trollEnrageCooldownReduction = builder.comment("Slam and throw interval reduction while a Troll is enraged.")
                    .defineInRange("enrage_cooldown_reduction", DEFAULT_TROLL_ENRAGE_COOLDOWN_REDUCTION, 0.0, 0.9);
            trollLevitatePunishDamage = builder.comment("Damage dealt when Wingardium Leviosa drops a Troll's club on its head.")
                    .defineInRange("levitate_punish_damage", DEFAULT_TROLL_LEVITATE_PUNISH_DAMAGE, 0.0, 500.0);
            trollStunTicks = builder.comment("Stun duration in ticks when a Troll's club is dropped on its head.")
                    .defineInRange("stun_ticks", DEFAULT_TROLL_STUN_TICKS, 1, 1200);
            trollStunVulnerabilityBonus = builder.comment("Extra incoming damage fraction while a Troll is stunned from a club drop.")
                    .defineInRange("stun_vulnerability_bonus", DEFAULT_TROLL_STUN_VULNERABILITY_BONUS, 0.0, 5.0);
            trollDisarmTicks = builder.comment("Duration in ticks a Troll fights unarmed after Expelliarmus during slam windup.")
                    .defineInRange("disarm_ticks", DEFAULT_TROLL_DISARM_TICKS, 20, 2400);
            builder.pop();

            builder.push("umbral_archmage");
            archmageHealth = builder.comment("Maximum health of an Umbral Archmage boss.")
                    .defineInRange("max_health", DEFAULT_ARCHMAGE_HEALTH, 1.0, 5000.0);
            archmageArmor = builder.comment("Armor value of an Umbral Archmage boss.")
                    .defineInRange("armor", DEFAULT_ARCHMAGE_ARMOR, 0.0, 30.0);
            archmageBoltIntervalTicks = builder.comment("Ticks between shadow bolt burst attacks.")
                    .defineInRange("bolt_interval_ticks", DEFAULT_ARCHMAGE_BOLT_INTERVAL_TICKS, 10, 1200);
            archmageBoltDamage = builder.comment("Magic damage dealt per shadow bolt.")
                    .defineInRange("bolt_damage", DEFAULT_ARCHMAGE_BOLT_DAMAGE, 0.0, 200.0);
            archmageBoltBurstCount = builder.comment("Number of shadow bolts fired per burst.")
                    .defineInRange("bolt_burst_count", DEFAULT_ARCHMAGE_BOLT_BURST_COUNT, 1, 10);
            archmageBlinkTriggerRange = builder.comment("Range in blocks within which a player triggers the Archmage to apparate away.")
                    .defineInRange("blink_trigger_range", DEFAULT_ARCHMAGE_BLINK_TRIGGER_RANGE, 1.0, 16.0);
            archmageBlinkIntervalTicks = builder.comment("Cooldown in ticks between Archmage apparate teleports.")
                    .defineInRange("blink_interval_ticks", DEFAULT_ARCHMAGE_BLINK_INTERVAL_TICKS, 20, 2400);
            archmageBlinkMinDistance = builder.comment("Minimum distance in blocks when the Archmage apparates away.")
                    .defineInRange("blink_min_distance", DEFAULT_ARCHMAGE_BLINK_MIN_DISTANCE, 2.0, 32.0);
            archmageBlinkMaxDistance = builder.comment("Maximum distance in blocks when the Archmage apparates away.")
                    .defineInRange("blink_max_distance", DEFAULT_ARCHMAGE_BLINK_MAX_DISTANCE, 2.0, 48.0);
            archmageDrainIntervalTicks = builder.comment("Cooldown in ticks between Archmage life-drain channels.")
                    .defineInRange("drain_interval_ticks", DEFAULT_ARCHMAGE_DRAIN_INTERVAL_TICKS, 20, 2400);
            archmageDrainRange = builder.comment("Range in blocks within which the Archmage begins a life-drain channel.")
                    .defineInRange("drain_range", DEFAULT_ARCHMAGE_DRAIN_RANGE, 2.0, 32.0);
            archmageDrainChannelTicks = builder.comment("Total ticks of an Archmage life-drain channel.")
                    .defineInRange("drain_channel_ticks", DEFAULT_ARCHMAGE_DRAIN_CHANNEL_TICKS, 20, 600);
            archmageDrainDamagePerSec = builder.comment("Magic damage (and healing) per second during Archmage life drain.")
                    .defineInRange("drain_damage_per_sec", DEFAULT_ARCHMAGE_DRAIN_DAMAGE_PER_SEC, 0.0, 200.0);
            archmageShieldHitsRequired = builder.comment("Matching elemental hits required to shatter an Archmage shield.")
                    .defineInRange("shield_hits_required", DEFAULT_ARCHMAGE_SHIELD_HITS_REQUIRED, 1, 20);
            archmageShieldDurationTicks = builder.comment("Ticks before an unbroken Archmage shield dissipates on its own.")
                    .defineInRange("shield_duration_ticks", DEFAULT_ARCHMAGE_SHIELD_DURATION_TICKS, 20, 6000);
            archmageStunTicks = builder.comment("Stun duration in ticks after shattering an Archmage shield.")
                    .defineInRange("stun_ticks", DEFAULT_ARCHMAGE_STUN_TICKS, 1, 1200);
            archmageStunVulnerabilityBonus = builder.comment("Extra incoming damage fraction while an Archmage is stunned.")
                    .defineInRange("stun_vulnerability_bonus", DEFAULT_ARCHMAGE_STUN_VULNERABILITY_BONUS, 0.0, 5.0);
            archmageSummonCount = builder.comment("Number of Dementors summoned at each health threshold (50% and 25%).")
                    .defineInRange("summon_dementors_per_phase", DEFAULT_ARCHMAGE_SUMMON_COUNT, 0, 10);
            builder.pop();
        });
        loaded = true;
    }

    public static boolean isDefined() {
        return loaded;
    }

    public static double pixieHealth() {
        return getOr(pixieHealth, DEFAULT_PIXIE_HEALTH);
    }

    public static double pixieDamage() {
        return getOr(pixieDamage, DEFAULT_PIXIE_DAMAGE);
    }

    public static double pixieLevitationChance() {
        return getOr(pixieLevitationChance, DEFAULT_PIXIE_LEVITATION_CHANCE);
    }

    public static int pixieLevitationTicks() {
        return getOr(pixieLevitationTicks, DEFAULT_PIXIE_LEVITATION_TICKS);
    }

    public static double nifflerHealth() {
        return getOr(nifflerHealth, DEFAULT_NIFFLER_HEALTH);
    }

    public static double nifflerPickupRange() {
        return getOr(nifflerPickupRange, DEFAULT_NIFFLER_PICKUP_RANGE);
    }

    public static int nifflerDigTicks() {
        return getOr(nifflerDigTicks, DEFAULT_NIFFLER_DIG_TICKS);
    }

    public static int nifflerRestTicks() {
        return getOr(nifflerRestTicks, DEFAULT_NIFFLER_REST_TICKS);
    }

    public static double dementorHealth() {
        return getOr(dementorHealth, DEFAULT_DEMENTOR_HEALTH);
    }

    public static double dementorArmor() {
        return getOr(dementorArmor, DEFAULT_DEMENTOR_ARMOR);
    }

    public static double dementorChillRadius() {
        return getOr(dementorChillRadius, DEFAULT_DEMENTOR_CHILL_RADIUS);
    }

    public static double dementorDrainRange() {
        return getOr(dementorDrainRange, DEFAULT_DEMENTOR_DRAIN_RANGE);
    }

    public static double dementorDrainBreakRange() {
        return getOr(dementorDrainBreakRange, DEFAULT_DEMENTOR_DRAIN_BREAK_RANGE);
    }

    public static int dementorDrainChannelTicks() {
        return getOr(dementorDrainChannelTicks, DEFAULT_DEMENTOR_DRAIN_CHANNEL_TICKS);
    }

    public static double dementorDrainDamage() {
        return getOr(dementorDrainDamage, DEFAULT_DEMENTOR_DRAIN_DAMAGE);
    }

    public static double dementorDrainHeal() {
        return getOr(dementorDrainHeal, DEFAULT_DEMENTOR_DRAIN_HEAL);
    }

    public static double dementorDrainInterruptDamage() {
        return getOr(dementorDrainInterruptDamage, DEFAULT_DEMENTOR_DRAIN_INTERRUPT_DAMAGE);
    }

    public static int bossResetTicks() {
        return getOr(bossResetTicks, DEFAULT_BOSS_RESET_TICKS);
    }

    public static double trollHealth() {
        return getOr(trollHealth, DEFAULT_TROLL_HEALTH);
    }

    public static double trollArmor() {
        return getOr(trollArmor, DEFAULT_TROLL_ARMOR);
    }

    public static double trollSwingDamage() {
        return getOr(trollSwingDamage, DEFAULT_TROLL_SWING_DAMAGE);
    }

    public static double trollSwingRange() {
        return getOr(trollSwingRange, DEFAULT_TROLL_SWING_RANGE);
    }

    public static int trollSwingIntervalTicks() {
        return getOr(trollSwingIntervalTicks, DEFAULT_TROLL_SWING_INTERVAL_TICKS);
    }

    public static int trollSlamIntervalTicks() {
        return getOr(trollSlamIntervalTicks, DEFAULT_TROLL_SLAM_INTERVAL_TICKS);
    }

    public static int trollSlamWindupTicks() {
        return getOr(trollSlamWindupTicks, DEFAULT_TROLL_SLAM_WINDUP_TICKS);
    }

    public static double trollSlamRadius() {
        return getOr(trollSlamRadius, DEFAULT_TROLL_SLAM_RADIUS);
    }

    public static double trollSlamDamage() {
        return getOr(trollSlamDamage, DEFAULT_TROLL_SLAM_DAMAGE);
    }

    public static int trollThrowIntervalTicks() {
        return getOr(trollThrowIntervalTicks, DEFAULT_TROLL_THROW_INTERVAL_TICKS);
    }

    public static double trollThrowMinRange() {
        return getOr(trollThrowMinRange, DEFAULT_TROLL_THROW_MIN_RANGE);
    }

    public static double trollThrowMaxRange() {
        return getOr(trollThrowMaxRange, DEFAULT_TROLL_THROW_MAX_RANGE);
    }

    public static double trollThrowDamage() {
        return getOr(trollThrowDamage, DEFAULT_TROLL_THROW_DAMAGE);
    }

    public static double trollEnrageHealthFraction() {
        return getOr(trollEnrageHealthFraction, DEFAULT_TROLL_ENRAGE_HEALTH_FRACTION);
    }

    public static double trollEnrageSpeedBonus() {
        return getOr(trollEnrageSpeedBonus, DEFAULT_TROLL_ENRAGE_SPEED_BONUS);
    }

    public static double trollEnrageCooldownReduction() {
        return getOr(trollEnrageCooldownReduction, DEFAULT_TROLL_ENRAGE_COOLDOWN_REDUCTION);
    }

    public static double trollLevitatePunishDamage() {
        return getOr(trollLevitatePunishDamage, DEFAULT_TROLL_LEVITATE_PUNISH_DAMAGE);
    }

    public static int trollStunTicks() {
        return getOr(trollStunTicks, DEFAULT_TROLL_STUN_TICKS);
    }

    public static double trollStunVulnerabilityBonus() {
        return getOr(trollStunVulnerabilityBonus, DEFAULT_TROLL_STUN_VULNERABILITY_BONUS);
    }

    public static int trollDisarmTicks() {
        return getOr(trollDisarmTicks, DEFAULT_TROLL_DISARM_TICKS);
    }

    public static double archmageHealth() {
        return getOr(archmageHealth, DEFAULT_ARCHMAGE_HEALTH);
    }

    public static double archmageArmor() {
        return getOr(archmageArmor, DEFAULT_ARCHMAGE_ARMOR);
    }

    public static int archmageBoltIntervalTicks() {
        return getOr(archmageBoltIntervalTicks, DEFAULT_ARCHMAGE_BOLT_INTERVAL_TICKS);
    }

    public static double archmageBoltDamage() {
        return getOr(archmageBoltDamage, DEFAULT_ARCHMAGE_BOLT_DAMAGE);
    }

    public static int archmageBoltBurstCount() {
        return getOr(archmageBoltBurstCount, DEFAULT_ARCHMAGE_BOLT_BURST_COUNT);
    }

    public static double archmageBlinkTriggerRange() {
        return getOr(archmageBlinkTriggerRange, DEFAULT_ARCHMAGE_BLINK_TRIGGER_RANGE);
    }

    public static int archmageBlinkIntervalTicks() {
        return getOr(archmageBlinkIntervalTicks, DEFAULT_ARCHMAGE_BLINK_INTERVAL_TICKS);
    }

    public static double archmageBlinkMinDistance() {
        return getOr(archmageBlinkMinDistance, DEFAULT_ARCHMAGE_BLINK_MIN_DISTANCE);
    }

    public static double archmageBlinkMaxDistance() {
        return getOr(archmageBlinkMaxDistance, DEFAULT_ARCHMAGE_BLINK_MAX_DISTANCE);
    }

    public static int archmageDrainIntervalTicks() {
        return getOr(archmageDrainIntervalTicks, DEFAULT_ARCHMAGE_DRAIN_INTERVAL_TICKS);
    }

    public static double archmageDrainRange() {
        return getOr(archmageDrainRange, DEFAULT_ARCHMAGE_DRAIN_RANGE);
    }

    public static int archmageDrainChannelTicks() {
        return getOr(archmageDrainChannelTicks, DEFAULT_ARCHMAGE_DRAIN_CHANNEL_TICKS);
    }

    public static double archmageDrainDamagePerSec() {
        return getOr(archmageDrainDamagePerSec, DEFAULT_ARCHMAGE_DRAIN_DAMAGE_PER_SEC);
    }

    public static int archmageShieldHitsRequired() {
        return getOr(archmageShieldHitsRequired, DEFAULT_ARCHMAGE_SHIELD_HITS_REQUIRED);
    }

    public static int archmageShieldDurationTicks() {
        return getOr(archmageShieldDurationTicks, DEFAULT_ARCHMAGE_SHIELD_DURATION_TICKS);
    }

    public static int archmageStunTicks() {
        return getOr(archmageStunTicks, DEFAULT_ARCHMAGE_STUN_TICKS);
    }

    public static double archmageStunVulnerabilityBonus() {
        return getOr(archmageStunVulnerabilityBonus, DEFAULT_ARCHMAGE_STUN_VULNERABILITY_BONUS);
    }

    public static int archmageSummonCount() {
        return getOr(archmageSummonCount, DEFAULT_ARCHMAGE_SUMMON_COUNT);
    }

    private static double getOr(ModConfigSpec.DoubleValue value, double fallback) {
        try {
            return value != null ? value.get() : fallback;
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    private static int getOr(ModConfigSpec.IntValue value, int fallback) {
        try {
            return value != null ? value.get() : fallback;
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }
}

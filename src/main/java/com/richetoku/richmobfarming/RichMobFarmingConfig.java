package com.richetoku.richmobfarming;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-authoritative balancing and capture rules for both mob chamber implementations. */
public final class RichMobFarmingConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MOB_CHAMBER_MIN_RPM, MOB_CHAMBER_MAX_RPM, MOB_CHAMBER_TICKS;
    public static final ModConfigSpec.IntValue RF_PER_KINETIC_UNIT, MAX_SIMULTANEOUS_MOBS;
    public static final ModConfigSpec.DoubleValue HEALTH_MULTIPLIER, ARMOR_MULTIPLIER, ATTACK_MULTIPLIER,
            SIZE_MULTIPLIER, HOSTILE_MULTIPLIER, BOSS_MULTIPLIER, FLYING_MULTIPLIER, RANGED_MULTIPLIER,
            SPECIAL_ABILITY_MULTIPLIER, DROP_VALUE_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue ALLOW_BOSSES, ALLOW_TAMED, ALLOW_NAMED, ALLOW_VILLAGERS,
            ALLOW_INVENTORY_MOBS, CONSUME_ON_FAILED_CAPTURE, DISABLE_BOSS_BAR_CAPTURE,
            ALLOW_IDENTICAL_MULTIBLOCK_MOBS, ALLOW_BOSS_INSERTION, ALLOW_BOSS_PROCESSING;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("mob_chamber");
        MOB_CHAMBER_MIN_RPM = b.defineInRange("minimumMobRpmCost", 16, 1, 16384);
        MOB_CHAMBER_MAX_RPM = b.defineInRange("maximumMobRpmCost", 4096, 1, 65536);
        MOB_CHAMBER_TICKS = b.defineInRange("cycleTicks", 600, 1, 72000);
        RF_PER_KINETIC_UNIT = b.comment("RF consumed per kinetic-power unit per second.").defineInRange("rfPerKineticUnit", 4, 1, 4096);
        MAX_SIMULTANEOUS_MOBS = b.defineInRange("maximumSimultaneouslyProcessedMobs", 27, 1, 27);
        HEALTH_MULTIPLIER = b.defineInRange("healthMultiplier", 1.0D, 0.0D, 100.0D);
        ARMOR_MULTIPLIER = b.defineInRange("armorMultiplier", 3.0D, 0.0D, 100.0D);
        ATTACK_MULTIPLIER = b.defineInRange("attackMultiplier", 5.0D, 0.0D, 100.0D);
        SIZE_MULTIPLIER = b.defineInRange("sizeMultiplier", 8.0D, 0.0D, 100.0D);
        HOSTILE_MULTIPLIER = b.defineInRange("hostileMobMultiplier", 1.35D, 0.0D, 100.0D);
        BOSS_MULTIPLIER = b.defineInRange("bossMobMultiplier", 8.0D, 0.0D, 100.0D);
        FLYING_MULTIPLIER = b.defineInRange("flyingMobMultiplier", 1.35D, 0.0D, 100.0D);
        RANGED_MULTIPLIER = b.defineInRange("rangedMobMultiplier", 1.4D, 0.0D, 100.0D);
        SPECIAL_ABILITY_MULTIPLIER = b.defineInRange("specialAbilityMultiplier", 1.3D, 0.0D, 100.0D);
        DROP_VALUE_MULTIPLIER = b.defineInRange("dropValueMultiplier", 1.0D, 0.0D, 100.0D);
        ALLOW_IDENTICAL_MULTIBLOCK_MOBS = b.define("allowMultipleIdenticalMobs", true);
        ALLOW_BOSS_INSERTION = b.define("allowBossMobsToBeInserted", false);
        ALLOW_BOSS_PROCESSING = b.define("allowBossMobsToBeProcessed", false);
        b.pop();

        b.push("mob_catcher");
        ALLOW_BOSSES = b.define("allowBosses", false);
        DISABLE_BOSS_BAR_CAPTURE = b.comment("When true, mobs that normally present a boss bar cannot be captured. Debug mode overrides this.")
                .define("disableMobsWithBossBars", false);
        ALLOW_TAMED = b.define("allowTamed", false);
        ALLOW_NAMED = b.define("allowNamed", true);
        ALLOW_VILLAGERS = b.define("allowVillagers", false);
        ALLOW_INVENTORY_MOBS = b.define("allowInventoryMobs", false);
        CONSUME_ON_FAILED_CAPTURE = b.define("consumeOnFailedCapture", false);
        b.pop();
        SPEC = b.build();
    }

    private RichMobFarmingConfig() {}
}

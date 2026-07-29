package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichMobCaptureData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Set;

/** Deterministic strength-to-power conversion shared by single and multiblock chambers. */
public final class MobStrengthCalculator {
    private static final Set<String> SPECIAL = Set.of("creeper", "witch", "blaze", "enderman", "ghast", "evoker",
            "vex", "shulker", "guardian", "elder_guardian", "warden", "slime", "magma_cube", "breeze",
            "bogged", "pillager", "ravager", "witherskeleton", "wither_skeleton", "ender_dragon", "wither");
    private static final Set<String> HIGH_VALUE = Set.of("blaze", "enderman", "witch", "ghast", "guardian",
            "elder_guardian", "shulker", "ravager", "warden", "ender_dragon", "wither");

    private MobStrengthCalculator() {}

    public static int requiredRpm(ItemStack catcher, Level level, int fallback) {
        Entity entity = RichMobCaptureData.create(catcher, level);
        if (!(entity instanceof LivingEntity living)) return fallback;
        return requiredRpm(living);
    }

    /**
     * Health-aware cycle duration. Twenty-health mobs retain the configured base duration, while
     * stronger mobs take progressively longer without making low-health mobs complete instantly.
     */
    public static int processingTicks(LivingEntity living) {
        int base = Math.max(1, RichMobFarmingConfig.MOB_CHAMBER_TICKS.get());
        double health = Math.max(1.0D, living.getMaxHealth());
        double scale = 0.55D + 0.45D * Math.sqrt(health / 20.0D);
        if (isBoss(living)) scale *= 1.50D;
        scale = Math.max(0.50D, Math.min(8.0D, scale));
        return Math.max(1, (int) Math.ceil(base * scale));
    }

    public static int requiredRpm(LivingEntity living) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(living.getType());
        String path = id == null ? "" : id.getPath();
        double score = Math.max(1.0D, living.getMaxHealth()) * RichMobFarmingConfig.HEALTH_MULTIPLIER.get();
        score += safeAttribute(living, Attributes.ARMOR) * RichMobFarmingConfig.ARMOR_MULTIPLIER.get();
        score += safeAttribute(living, Attributes.ATTACK_DAMAGE) * RichMobFarmingConfig.ATTACK_MULTIPLIER.get();
        score += Math.max(0.25D, living.getBbWidth() * living.getBbHeight()) * RichMobFarmingConfig.SIZE_MULTIPLIER.get();
        double speed = safeAttribute(living, Attributes.MOVEMENT_SPEED);
        score *= 1.0D + Math.min(1.5D, Math.max(0.0D, speed - 0.1D));
        if (living instanceof Enemy) score *= RichMobFarmingConfig.HOSTILE_MULTIPLIER.get();
        if (living instanceof FlyingMob || !living.onGround() && path.contains("ghast")) score *= RichMobFarmingConfig.FLYING_MULTIPLIER.get();
        if (living instanceof RangedAttackMob || path.contains("skeleton") || path.contains("pillager")) score *= RichMobFarmingConfig.RANGED_MULTIPLIER.get();
        if (SPECIAL.stream().anyMatch(path::contains)) score *= RichMobFarmingConfig.SPECIAL_ABILITY_MULTIPLIER.get();
        if (HIGH_VALUE.stream().anyMatch(path::contains)) score += 48.0D * RichMobFarmingConfig.DROP_VALUE_MULTIPLIER.get();
        if (isBoss(living)) score *= RichMobFarmingConfig.BOSS_MULTIPLIER.get();
        int min = RichMobFarmingConfig.MOB_CHAMBER_MIN_RPM.get();
        int max = Math.max(min, RichMobFarmingConfig.MOB_CHAMBER_MAX_RPM.get());
        return Math.max(min, Math.min(max, (int) Math.ceil(score)));
    }

    private static double safeAttribute(LivingEntity living, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        return living.getAttribute(attribute) == null ? 0.0D : living.getAttributeValue(attribute);
    }

    public static boolean isBoss(Entity entity) {
        if (entity instanceof WitherBoss || entity instanceof EnderDragon || entity instanceof EnderDragonPart) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String path = id == null ? "" : id.getPath();
        return path.equals("wither") || path.equals("ender_dragon") || path.equals("warden")
                || path.equals("elder_guardian") || path.equals("ravager") || path.contains("boss");
    }
}

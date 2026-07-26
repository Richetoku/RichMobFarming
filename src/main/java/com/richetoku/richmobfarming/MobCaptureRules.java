package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichCoreConfig;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.Villager;

/** Centralized, debug-aware catcher and chamber insertion policy. */
public final class MobCaptureRules {
    private MobCaptureRules() {}

    public static boolean canCapture(Mob mob) {
        if (RichCoreConfig.debugMode()) return true;
        boolean boss = MobStrengthCalculator.isBoss(mob);
        if (boss && (!RichMobFarmingConfig.ALLOW_BOSSES.get() || RichMobFarmingConfig.DISABLE_BOSS_BAR_CAPTURE.get())) return false;
        if (mob instanceof TamableAnimal tame && tame.isTame() && !RichMobFarmingConfig.ALLOW_TAMED.get()) return false;
        if (mob.hasCustomName() && !RichMobFarmingConfig.ALLOW_NAMED.get()) return false;
        if (mob instanceof Villager && !RichMobFarmingConfig.ALLOW_VILLAGERS.get()) return false;
        if (mob instanceof Container && !RichMobFarmingConfig.ALLOW_INVENTORY_MOBS.get()) return false;
        return true;
    }

    public static boolean mayInsert(Entity entity) {
        return RichCoreConfig.debugMode() || !MobStrengthCalculator.isBoss(entity) || RichMobFarmingConfig.ALLOW_BOSS_INSERTION.get();
    }

    public static boolean mayProcess(Entity entity) {
        return RichCoreConfig.debugMode() || !MobStrengthCalculator.isBoss(entity) || RichMobFarmingConfig.ALLOW_BOSS_PROCESSING.get();
    }
}

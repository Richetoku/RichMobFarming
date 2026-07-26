package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichMobCaptureData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Throwable reusable controller capsule whose captured mob selects Rich Mob Chamber drops. */
public final class RichMobCatcherItem extends Item {
    private static final String ROOT = "RichMobCatcher";
    private static final String ENTITY_ID = "EntityId";
    private static final String ENTITY_DATA = "EntityData";

    public RichMobCatcherItem(Properties properties) {
        super(properties);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (isFilled(held)) return InteractionResultHolder.pass(held);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW,
                SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
        if (!level.isClientSide()) {
            RichMobCatcherProjectile projectile = new RichMobCatcherProjectile(level, player, held.copyWithCount(1));
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 0.5F);
            level.addFreshEntity(projectile);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) held.shrink(1);
        return InteractionResultHolder.sidedSuccess(held, level.isClientSide());
    }

    public static boolean isFilled(ItemStack stack) { return RichMobCaptureData.isFilled(stack); }

    @Nullable public static ResourceLocation entityTypeId(ItemStack stack) { return RichMobCaptureData.entityTypeId(stack); }

    public static ItemStack filled(Entity entity) {
        ItemStack result = new ItemStack(RichMobFarming.RICH_MOB_CATCHER.get());
        RichMobCaptureData.fill(result, entity);
        return result;
    }

    @Nullable public static Entity createCapturedEntity(ItemStack stack, Level level) { return RichMobCaptureData.create(stack, level); }

    @Override public Component getName(ItemStack stack) {
        ResourceLocation id = entityTypeId(stack);
        if (id == null) return super.getName(stack);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
        String custom = RichMobCaptureData.customName(stack);
        return custom.isBlank()
                ? Component.translatable("item.richstuff.rich_mob_catcher.filled", type.getDescription())
                : Component.translatable("item.richstuff.rich_mob_catcher.filled_named", type.getDescription(), custom);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                          TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        ResourceLocation id = entityTypeId(stack);
        if (id == null) {
            tooltip.add(Component.translatable("tooltip.richstuff.rich_mob_catcher.empty"));
            tooltip.add(Component.translatable("tooltip.richstuff.rich_mob_catcher.capture"));
        } else {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            tooltip.add(Component.translatable("tooltip.richstuff.rich_mob_catcher.filled", type.getDescription()));
            String custom = RichMobCaptureData.customName(stack);
            if (!custom.isBlank()) tooltip.add(Component.translatable("tooltip.richstuff.rich_mob_catcher.custom_name", custom));
        }
    }
}

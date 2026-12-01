package dev.caecorthus.sparkdlc.client.mixin.role.civilian.xiake;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * No equip animation when the 仁之枪 is fired. {@code MinecraftClient.doItemUse} calls
 * {@code HeldItemRenderer.resetEquipProgress} after every accepted item use, which reads as a forward swing; Wathe
 * cancels it for its {@code wathe:guns} tag, which the 仁之枪 stays out of (see {@code XiaKeGunArmPoseMixin}), so this
 * does the same for this gun, like {@code SaviorPistolEquipMixin}.
 * 开仁之枪时不播装备动画。{@code MinecraftClient.doItemUse} 在每次物品使用成功后调用
 * {@code HeldItemRenderer.resetEquipProgress}，看起来像向前挥了一下；Wathe 只对 {@code wathe:guns} 标签取消该调用，而仁之枪
 * 留在该标签之外（见 {@code XiaKeGunArmPoseMixin}），因此这里与 {@code SaviorPistolEquipMixin} 一样为这把枪做同样处理。
 */
@Mixin(MinecraftClient.class)
public abstract class XiaKeGunEquipMixin {
    @WrapWithCondition(
            method = "doItemUse()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/item/HeldItemRenderer;"
                            + "resetEquipProgress(Lnet/minecraft/util/Hand;)V"
            )
    )
    private boolean sparkdlc$keepBenevolenceGunEquipProgress(HeldItemRenderer renderer, Hand hand) {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        return player == null || !player.getStackInHand(hand).isOf(SparkDlcItems.gunOfBenevolence());
    }
}

package dev.caecorthus.sparkdlc.client.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Draw the synced oath timer on its own stack. / 在影誓武器对应的物品堆上绘制已同步的冷却。 */
@Mixin(DrawContext.class)
public abstract class DualFacedCooldownDisplayMixin {
    @WrapOperation(method = "drawItemInSlot(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/item/ItemStack;IILjava/lang/String;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ItemCooldownManager;getCooldownProgress(Lnet/minecraft/item/Item;F)F"))
    private float sparkdlc$drawOathCooldown(ItemCooldownManager manager, Item item, float tickDelta,
                                            Operation<Float> original, @Local(argsOnly = true) ItemStack stack) {
        var player = MinecraftClient.getInstance().player;
        int remaining = player == null ? -1 : DualFacedWeapons.oathCooldownRemaining(player, stack);
        return remaining < 0 ? original.call(manager, item, tickDelta)
                : Math.max(0F, remaining - tickDelta) / DualFacedWeapons.OATH_COOLDOWN_TICKS;
    }
}

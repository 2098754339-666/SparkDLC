package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Marked attacks first check their own timer, then bypass the base item's check inside Wathe. /
 * 有独立冷却规则的攻击先完成自身校验，再跳过 Wathe 接收器内基础物品的冷却检查。 */
@Mixin(ItemCooldownManager.class)
public abstract class DualFacedNativeCooldownMixin {
    @Inject(method = "isCoolingDown", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$markedWeaponReady(Item item, CallbackInfoReturnable<Boolean> cir) {
        if (DualFacedWeapons.skipsNativeCooldown((ItemCooldownManager) (Object) this, item)) cir.setReturnValue(false);
    }
}

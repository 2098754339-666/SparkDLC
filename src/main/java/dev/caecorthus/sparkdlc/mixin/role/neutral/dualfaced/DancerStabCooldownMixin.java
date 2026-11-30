package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Receiver guards see a ready blade inside a validated dancer stab. / 已校验的独舞刺杀不受普通刀冷却影响。 */
@Mixin(ItemCooldownManager.class)
public abstract class DancerStabCooldownMixin {
    @Inject(method = "isCoolingDown", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$markedBladeReady(Item item, CallbackInfoReturnable<Boolean> cir) {
        if (DualFacedWeapons.ignoresStabCooldown((ItemCooldownManager) (Object) this, item)) cir.setReturnValue(false);
    }
}

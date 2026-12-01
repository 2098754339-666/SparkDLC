package dev.caecorthus.sparkdlc.mixin.role.civilian.detective;

import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveRules;
import dev.caecorthus.sparkdlc.role.civilian.usec.UsecRules;
import dev.doctor4t.wathe.api.Role;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Role.class, remap = false)
public abstract class DetectiveStaminaMixin {
    @Inject(method = "getMaxSprintTime", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$detectiveStamina(CallbackInfoReturnable<Integer> cir) {
        if (DetectiveRules.isDetective((Role) (Object) this)) cir.setReturnValue(UsecRules.MAX_SPRINT_TICKS);
    }
}

package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedRoles;
import dev.doctor4t.wathe.api.Role;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Role.class, remap = false)
public abstract class DualFacedMomentSprintCapMixin {
    @Inject(method = "getMaxSprintTime", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$allowUnlimitedMomentSprint(CallbackInfoReturnable<Integer> cir) {
        if (DualFacedRoles.hasMomentSprintCap((Role) (Object) this)) cir.setReturnValue(-1);
    }
}

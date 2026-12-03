package dev.caecorthus.sparkdlc.mixin.role.civilian.detective;

import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveRules;
import dev.caecorthus.sparkdlc.role.civilian.usec.UsecRules;
import dev.doctor4t.wathe.api.Role;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Wathe seam: the NoellesRoles Detective's sprint cap is the USEC's ({@code UsecRules.MAX_SPRINT_TICKS}). The role is
 * registered by NoellesRoles, so its value is answered here on the one Role instance, every other role untouched.
 * Wathe 接缝：NoellesRoles 侦探的冲刺上限与 USEC 相同（{@code UsecRules.MAX_SPRINT_TICKS}）。该职业由 NoellesRoles 注册，
 * 因此在这里只对该 Role 实例改答，其他职业不受影响。
 */
@Mixin(value = Role.class, remap = false)
public abstract class DetectiveStaminaMixin {
    @Inject(method = "getMaxSprintTime", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$detectiveStamina(CallbackInfoReturnable<Integer> cir) {
        if (DetectiveRules.isDetective((Role) (Object) this)) cir.setReturnValue(UsecRules.MAX_SPRINT_TICKS);
    }
}

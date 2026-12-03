package dev.caecorthus.sparkdlc.client.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.net.version.SparkDlcServerConnection;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.item.DerringerItem;
import dev.doctor4t.wathe.item.RevolverItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wathe has separate static selectors for its two guns. / 两种枪各有自己的静态准星判定。 */
@Mixin(value = {RevolverItem.class, DerringerItem.class}, remap = false, priority = 1150)
public abstract class DualFacedGunAimMixin {
    @Inject(method = "getGunTarget",
            at = @At("HEAD"), cancellable = true)
    private static void sparkdlc$useMarkedRange(PlayerEntity user, CallbackInfoReturnable<HitResult> cir) {
        if (!SparkDlcServerConnection.isConfirmedServer()) return;
        double range = DualFacedWeapons.gunRange(user.getMainHandStack(), 0);
        if (range > 0) {
            cir.setReturnValue(ProjectileUtil.getCollision(user,
                    entity -> entity instanceof PlayerEntity player && GameFunctions.isPlayerAliveAndSurvival(player), range));
        }
    }
}

package dev.caecorthus.sparkdlc.client.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.net.version.SparkDlcServerConnection;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import dev.doctor4t.wathe.client.gui.CrosshairRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import org.spongepowered.asm.mixin.Mixin;

/** Wathe separately raycasts for the visible crosshair hint. / Wathe 单独计算准星的可见目标提示。 */
@Mixin(value = CrosshairRenderer.class, remap = false)
public abstract class DualFacedCrosshairMixin {
    @WrapMethod(method = "getVisibleGunTarget")
    private static HitResult sparkdlc$markedRange(PlayerEntity user, double range, Operation<HitResult> original) {
        double actual = SparkDlcServerConnection.isConfirmedServer()
                ? DualFacedWeapons.gunRange(user.getMainHandStack(), range) : range;
        return original.call(user, actual);
    }
}

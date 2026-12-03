package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedRoles;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Covers Wathe's movement HEAD stamina handler on both sides. / 在双端包住 Wathe 的移动 HEAD 体力逻辑。 */
@Mixin(PlayerEntity.class)
public abstract class DualFacedMomentMovementMixin {
    @WrapMethod(method = "tickMovement")
    private void sparkdlc$useMomentStamina(Operation<Void> original) {
        DualFacedRoles.tickWithMomentStamina((PlayerEntity) (Object) this, original::call);
    }
}

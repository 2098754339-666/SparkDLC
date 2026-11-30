package dev.caecorthus.sparkdlc.client.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Check the actual weapon when issuing the sequenced use packet. / 构造使用包时按具体武器判定冷却。 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class DualFacedWeaponUseMixin {
    @ModifyExpressionValue(method = "method_41929", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ItemCooldownManager;isCoolingDown(Lnet/minecraft/item/Item;)Z"))
    private boolean sparkdlc$weaponCooldown(boolean cooling, @Local(argsOnly = true) PlayerEntity player,
                                             @Local(argsOnly = true) Hand hand) {
        return DualFacedWeapons.isCoolingDownOnUse(player, player.getStackInHand(hand), cooling);
    }
}

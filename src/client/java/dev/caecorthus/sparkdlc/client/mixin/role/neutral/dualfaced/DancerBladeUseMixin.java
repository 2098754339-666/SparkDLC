package dev.caecorthus.sparkdlc.client.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In the sequenced use packet, preserve the marked stack's zero cooldown. / 构造使用包时允许举起独舞之刃。 */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class DancerBladeUseMixin {
    @ModifyExpressionValue(method = "method_41929", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ItemCooldownManager;isCoolingDown(Lnet/minecraft/item/Item;)Z"))
    private boolean sparkdlc$allowDancerBlade(boolean cooling, @Local(argsOnly = true) PlayerEntity player,
                                               @Local(argsOnly = true) Hand hand) {
        return cooling && !DualFacedWeapons.readyDancerBlade(player, player.getStackInHand(hand));
    }
}

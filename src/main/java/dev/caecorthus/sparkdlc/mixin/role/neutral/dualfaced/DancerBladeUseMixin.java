package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Reaching use() is required to raise a knife before the Wathe stab packet. / 服务端必须先允许举起独舞之刃。 */
@Mixin(ServerPlayerInteractionManager.class)
public abstract class DancerBladeUseMixin {
    @ModifyExpressionValue(method = "interactItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ItemCooldownManager;isCoolingDown(Lnet/minecraft/item/Item;)Z"))
    private boolean sparkdlc$allowDancerBlade(boolean cooling, @Local(argsOnly = true) ServerPlayerEntity player,
                                               @Local(argsOnly = true) ItemStack stack) {
        return cooling && !DualFacedWeapons.readyDancerBlade(player, stack);
    }
}

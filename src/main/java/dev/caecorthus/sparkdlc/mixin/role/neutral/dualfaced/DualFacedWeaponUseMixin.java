package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Check the actual weapon before permitting server-side use. / 服务端允许使用前按具体武器判定冷却。 */
@Mixin(ServerPlayerInteractionManager.class)
public abstract class DualFacedWeaponUseMixin {
    @ModifyExpressionValue(method = "interactItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ItemCooldownManager;isCoolingDown(Lnet/minecraft/item/Item;)Z"))
    private boolean sparkdlc$weaponCooldown(boolean cooling, @Local(argsOnly = true) ServerPlayerEntity player,
                                             @Local(argsOnly = true) ItemStack stack) {
        return DualFacedWeapons.isCoolingDownOnUse(player, stack, cooling);
    }
}

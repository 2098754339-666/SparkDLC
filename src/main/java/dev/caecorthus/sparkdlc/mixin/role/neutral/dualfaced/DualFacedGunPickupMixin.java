package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep an unusable oath gun from taking a bystander's gun slot. / 防止无法使用的影誓之枪占用其他玩家的枪械槽。 */
@Mixin(ItemEntity.class)
public abstract class DualFacedGunPickupMixin {
    @Shadow public abstract ItemStack getStack();

    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$restrictOathGunPickup(PlayerEntity player, CallbackInfo ci) {
        if (DualFacedWeapons.blocksOathGunPickup(player, getStack())) ci.cancel();
    }
}

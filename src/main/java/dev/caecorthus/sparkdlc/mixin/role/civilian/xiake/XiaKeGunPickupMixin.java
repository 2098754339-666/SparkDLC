package dev.caecorthus.sparkdlc.mixin.role.civilian.xiake;

import dev.caecorthus.sparkdlc.role.civilian.xiake.XiaKe;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.index.tag.WatheItemTags;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class XiaKeGunPickupMixin {
    @Shadow public abstract ItemStack getStack();

    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$refuseGunPickup(PlayerEntity player, CallbackInfo ci) {
        if (!player.getWorld().isClient && getStack().isIn(WatheItemTags.GUNS)
                && XiaKe.isRole(GameWorldComponent.KEY.get(player.getWorld()).getRole(player))) ci.cancel();
    }
}

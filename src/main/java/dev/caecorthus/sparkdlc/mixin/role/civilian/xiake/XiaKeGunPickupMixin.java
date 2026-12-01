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

/**
 * The Xia Ke never picks up a gun: a dropped {@code wathe:guns} item stays on the floor when he walks over it, the
 * same seam as Wathe's own gun-pickup ban. His own 仁之枪 is not in that tag, so he can pick it up again.
 * 侠客不能拾取枪械：他走过掉落的 {@code wathe:guns} 物品时不会捡起，与 Wathe 自身的禁止拾枪是同一接缝。他自己的仁之枪不在
 * 该标签内，因此可以重新拾起。
 */
@Mixin(ItemEntity.class)
public abstract class XiaKeGunPickupMixin {
    @Shadow public abstract ItemStack getStack();

    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$refuseGunPickup(PlayerEntity player, CallbackInfo ci) {
        if (!player.getWorld().isClient && getStack().isIn(WatheItemTags.GUNS)
                && XiaKe.isRole(GameWorldComponent.KEY.get(player.getWorld()).getRole(player))) ci.cancel();
    }
}

package dev.caecorthus.sparkdlc.mixin.item;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveCombat;
import dev.caecorthus.sparkdlc.role.killer.dream.DreamRole;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Role poison arrows are resolved once by the Wathe kill pipeline, before vanilla damage.
 * 职业毒箭在原版伤害前交给 Wathe 击杀流程，只结算一次。 */
@Mixin(PersistentProjectileEntity.class)
public abstract class PersistentProjectilePoisonArrowMixin {
    @Inject(method = "onEntityHit", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$resolvePoisonArrow(EntityHitResult hit, CallbackInfo ci) {
        PersistentProjectileEntity arrow = (PersistentProjectileEntity) (Object) this;
        if (arrow.getWorld().isClient || !arrow.getItemStack().isOf(SparkDlcItems.poisonArrow())) return;
        ItemStack bow = arrow.getWeaponStack();
        if (arrow.getOwner() instanceof ServerPlayerEntity shooter
                && hit.getEntity() instanceof ServerPlayerEntity victim && bow != null) {
            if (bow.isOf(SparkDlcItems.detectiveBow())) DetectiveCombat.hit(shooter, victim);
            if (bow.isOf(SparkDlcItems.dreamBow())) DreamRole.arrowHit(shooter, victim);
        }
        arrow.discard();
        ci.cancel();
    }
}

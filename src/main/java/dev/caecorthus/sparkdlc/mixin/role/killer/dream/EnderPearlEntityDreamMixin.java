package dev.caecorthus.sparkdlc.mixin.role.killer.dream;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnderPearlEntity.class)
public abstract class EnderPearlEntityDreamMixin {
    @WrapOperation(method = "onCollision", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;damage(Lnet/minecraft/entity/damage/DamageSource;F)Z"))
    private boolean sparkdlc$dreamPearlDamage(Entity owner, DamageSource source, float amount,
                                               Operation<Boolean> original) {
        EnderPearlEntity pearl = (EnderPearlEntity) (Object) this;
        return !pearl.getStack().isOf(SparkDlcItems.dreamPearl()) && original.call(owner, source, amount);
    }
}

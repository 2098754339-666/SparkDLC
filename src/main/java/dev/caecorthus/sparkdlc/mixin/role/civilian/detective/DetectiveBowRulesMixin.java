package dev.caecorthus.sparkdlc.mixin.role.civilian.detective;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.role.killer.dream.DreamRole;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Role-bound gear that never drops on death through Wathe's {@code shouldDropOnDeath}: the detective bow (a dead
 * detective's bow is cleared with his role state) and the Dream's shop mask (the mask's own end restores the head it
 * replaced). / 经 Wathe {@code shouldDropOnDeath} 判定为死亡不掉落的职业装备：侦探之弓（侦探死亡时随其职业状态一起清除）
 * 与巨幕的商店面具（面具结束时自行换回被替换的头部物品）。
 */
@Mixin(GameFunctions.class)
public abstract class DetectiveBowRulesMixin {
    @Inject(method = "shouldDropOnDeath", at = @At("HEAD"), cancellable = true)
    private static void sparkdlc$keepDetectiveBow(ItemStack stack, PlayerEntity player,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (stack.isOf(SparkDlcItems.detectiveBow())
                || DreamRole.isMask(stack)) cir.setReturnValue(false);
    }
}

package dev.caecorthus.sparkdlc.mixin.role.civilian.detective;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameFunctions.class)
public abstract class DetectiveBowRulesMixin {
    @Inject(method = "shouldDropOnDeath", at = @At("HEAD"), cancellable = true)
    private static void sparkdlc$keepDetectiveBow(ItemStack stack, PlayerEntity player,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (stack.isOf(SparkDlcItems.detectiveBow())
                || dev.caecorthus.sparkdlc.role.killer.dream.DreamRole.isMask(stack)) cir.setReturnValue(false);
    }
}

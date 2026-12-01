package dev.caecorthus.sparkdlc.mixin.role.killer.natsume;

import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeTasks;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PlayerMoodComponent.class, remap = false)
public abstract class PlayerMoodNatsumeTasksMixin {
    @Shadow @Final private PlayerEntity player;

    @ModifyVariable(method = "setMood", at = @At("HEAD"), argsOnly = true)
    private float sparkdlc$keepManiaAboveBreakdown(float mood) {
        return NatsumeTasks.manic(player) ? Math.max(-0.99F, mood) : mood;
    }

    @Inject(method = "setMood", at = @At("RETURN"))
    private void sparkdlc$checkMania(float value, CallbackInfo ci) {
        NatsumeTasks.onMoodChanged(player, (PlayerMoodComponent) (Object) this);
    }
}

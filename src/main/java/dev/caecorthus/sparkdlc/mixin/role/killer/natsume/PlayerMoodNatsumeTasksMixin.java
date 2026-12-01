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

/**
 * Wathe seam for 夏目安安's mania on {@code PlayerMoodComponent#setMood(float)}, both sides. HEAD: while the mania timer
 * runs, the new value is kept at -0.99 or above, so Wathe's native -1 breakdown never pre-empts the 20 s mania death.
 * RETURN: {@link NatsumeTasks#onMoodChanged} starts the mania (server only) the first time her sanity goes below 0.
 * Only {@code float} in the selector, so {@code remap = false} holds; the {@code player} shadow is remapped with the class.
 * 夏目安安疯魔在 {@code PlayerMoodComponent#setMood(float)} 上的 Wathe 接缝，两端生效。HEAD：疯魔计时期间，新值保持在 -0.99
 * 及以上，使 Wathe 原生的 -1 崩溃不会抢在 20 秒疯魔死亡之前触发。RETURN：她的理智首次低于 0 时由
 * {@link NatsumeTasks#onMoodChanged} 启动疯魔（仅服务端）。选择器只含 {@code float}，因此 {@code remap = false} 成立；
 * {@code player} 影子字段随类重映射。
 */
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

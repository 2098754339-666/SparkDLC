package dev.caecorthus.sparkdlc.mixin.role.civilian.xiake;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.caecorthus.sparkdlc.role.civilian.xiake.XiaKe;
import dev.doctor4t.wathe.api.event.KillPlayer;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Execution bypasses shield listeners; Last Escape still runs at the death commit.
 * 处决跳过护盾监听器，绝处逢生仍在死亡提交时判定。 */
@Mixin(value = GameFunctions.class, remap = false)
public abstract class XiaKeExecutionMixin {
    @WrapOperation(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At(value = "INVOKE", target = "Ldev/doctor4t/wathe/api/event/KillPlayer$Before;beforeKillPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;)Ldev/doctor4t/wathe/api/event/KillPlayer$KillResult;"))
    private static KillPlayer.KillResult sparkdlc$bypassConsumableShields(KillPlayer.Before listener,
            ServerPlayerEntity victim, ServerPlayerEntity killer, Identifier reason,
            Operation<KillPlayer.KillResult> original) {
        return XiaKe.EXECUTION.equals(reason) ? null : original.call(listener, victim, killer, reason);
    }
}

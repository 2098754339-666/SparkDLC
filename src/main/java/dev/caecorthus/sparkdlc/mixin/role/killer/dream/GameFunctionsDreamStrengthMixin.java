package dev.caecorthus.sparkdlc.mixin.role.killer.dream;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.role.civilian.usec.UsecShieldPierce;
import dev.caecorthus.sparkdlc.role.killer.dream.DreamRole;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GameFunctions.class, remap = false)
public abstract class GameFunctionsDreamStrengthMixin {
    @WrapMethod(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V")
    private static void sparkdlc$applyStrength(ServerPlayerEntity victim, boolean body,
            @Nullable ServerPlayerEntity killer, Identifier reason, boolean force, Operation<Void> original) {
        if (!force && killer != null && killer != victim && reason != null && DreamRole.strengthActive(killer)
                && !UsecShieldPierce.isScoped(victim, killer, reason)) {
            UsecShieldPierce.run(killer.getUuid(), victim.getUuid(), reason, null, 1,
                    () -> original.call(victim, body, killer, reason, force));
        } else {
            original.call(victim, body, killer, reason, force);
        }
    }
}

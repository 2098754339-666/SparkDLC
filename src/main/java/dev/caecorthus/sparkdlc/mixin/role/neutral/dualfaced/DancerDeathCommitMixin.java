package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DancerFeignService;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The weapon's nonlethal result is applied after the victim's ordinary protections. /
 * 在所有普通护盾判定后，将独舞者武器的致死结果替换为假死。 */
@Mixin(GameFunctions.class)
public abstract class DancerDeathCommitMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At("HEAD"), cancellable = true, order = 0)
    private static void sparkdlc$protectFeign(ServerPlayerEntity victim, boolean spawnBody,
                                               @Nullable ServerPlayerEntity killer, Identifier reason,
                                               boolean force, CallbackInfo ci) {
        if (DancerFeignService.isFeigned(victim) && !DancerFeignService.isExecuting(victim)
                && !(force && dev.caecorthus.sparkdlc.role.civilian.xiake.XiaKe.EXECUTION.equals(reason))) ci.cancel();
    }

    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;changeGameMode(Lnet/minecraft/world/GameMode;)Z"),
            cancellable = true, order = 1250)
    private static void sparkdlc$replaceCommittedDeath(ServerPlayerEntity victim, boolean spawnBody,
                                                        @Nullable ServerPlayerEntity killer, Identifier reason,
                                                        boolean force, CallbackInfo ci) {
        if (!DancerFeignService.isExecuting(victim) && killer != null && DualFacedWeapons.dancerAttack(killer, victim, reason)) {
            DancerFeignService.tryFeign(killer, victim, reason);
            ci.cancel();
        }
    }
}

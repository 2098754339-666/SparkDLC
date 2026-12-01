package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DancerFeignService;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The weapon's nonlethal result is applied after the victim's ordinary protections. A feigning victim is untouchable
 * except by the dancer's own execution and by forced terminal penalties ({@link SparkTraitsApi#isTerminalDeathReason}:
 * the shadow oath's linked death, spent anger, the XiaKe's execution), as for Hiro's feign. Wathe member,
 * {@code remap = false}; the vanilla {@code changeGameMode} target says {@code remap = true}.
 * 在所有普通护盾判定后，将独舞者武器的致死结果替换为假死。假死者无法被触及，只有独舞者自己的处决与强制的终结惩罚
 * （{@link SparkTraitsApi#isTerminalDeathReason}：影誓同归、愤怒平息、侠客处决）例外，与希罗的假死一致。Wathe 成员，
 * {@code remap = false}；原版 {@code changeGameMode} 目标显式写 {@code remap = true}。 */
@Mixin(value = GameFunctions.class, remap = false)
public abstract class DancerDeathCommitMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At("HEAD"), cancellable = true, order = 0)
    private static void sparkdlc$protectFeign(ServerPlayerEntity victim, boolean spawnBody,
                                               @Nullable ServerPlayerEntity killer, Identifier reason,
                                               boolean force, CallbackInfo ci) {
        if (DancerFeignService.isFeigned(victim) && !DancerFeignService.isExecuting(victim)
                && !(force && SparkTraitsApi.isTerminalDeathReason(reason))) ci.cancel();
    }

    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;changeGameMode(Lnet/minecraft/world/GameMode;)Z",
                    remap = true),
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

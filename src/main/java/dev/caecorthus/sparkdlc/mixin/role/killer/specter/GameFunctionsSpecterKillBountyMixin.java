package dev.caecorthus.sparkdlc.mixin.role.killer.specter;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.caecorthus.sparkdlc.role.civilian.judge.JudgeKillAttribution;
import dev.caecorthus.sparkdlc.role.killer.specter.SpecterRules;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Capture sanity before Wathe clears it and pay after death listeners settle any feign or revival.
 * 在 Wathe 重置理智前记下奖励资格，等待死亡监听器处理完假死或复活后入账。 */
@Mixin(value = GameFunctions.class, remap = false)
public abstract class GameFunctionsSpecterKillBountyMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At(value = "INVOKE", target = "Ldev/doctor4t/wathe/cca/PlayerMoodComponent;reset()V"),
            require = 1, allow = 1)
    private static void sparkdlc$captureBountyRecipient(ServerPlayerEntity victim, boolean spawnBody,
            @Nullable ServerPlayerEntity killer, Identifier reason, boolean force, CallbackInfo ci,
            @Share("specterBountyRecipient") LocalRef<ServerPlayerEntity> recipient) {
        GameWorldComponent game = GameWorldComponent.KEY.get(victim.getWorld());
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) return;
        var responsible = JudgeKillAttribution.committedResponsible(victim);
        ServerPlayerEntity actor = responsible == null || (killer != null && responsible.equals(killer.getUuid()))
                ? killer : victim.getServerWorld().getServer().getPlayerManager().getPlayer(responsible);
        if (actor == null || actor.getUuid().equals(victim.getUuid()) || !SpecterRules.isSpecter(game.getRole(actor))
                || !SpecterRules.hasRealSanity(victim)) return;
        float sanity = PlayerMoodComponent.KEY.get(victim).getMood() * 100.0F;
        if (sanity < SpecterRules.KILL_BOUNTY_SANITY_THRESHOLD) recipient.set(actor);
    }

    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At("TAIL"), require = 1, allow = 1)
    private static void sparkdlc$payConfirmedBounty(ServerPlayerEntity victim, boolean spawnBody,
            @Nullable ServerPlayerEntity killer, Identifier reason, boolean force, CallbackInfo ci,
            @Share("specterBountyRecipient") LocalRef<ServerPlayerEntity> recipient) {
        ServerPlayerEntity actor = recipient.get();
        if (actor != null && GameWorldComponent.KEY.get(victim.getWorld()).isPlayerDead(victim.getUuid())
                && !SparkTraitsApi.isLastStandDeathIntercepted(victim)) {
            PlayerShopComponent.KEY.get(actor).addToBalance(SpecterRules.LOW_SANITY_KILL_BOUNTY);
        }
    }
}

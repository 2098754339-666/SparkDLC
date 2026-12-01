package dev.caecorthus.sparkdlc.mixin.faction;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.trait.civilian.depression.DepressionFakeKillCooldowns;
import dev.doctor4t.wathe.index.WatheItems;
import net.minecraft.util.Identifier;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.util.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Guards Wathe knife stabs before veteran charges, records, kills, or cooldowns.
 * 在老兵次数、记录、击杀或冷却生效前拦截 Wathe 匕首刺杀。
 */
@Mixin(value = KnifeStabPayload.Receiver.class, remap = false)
public abstract class KnifeStabPayloadReceiverMixin {
    @WrapOperation(method = "receive(Ldev/doctor4t/wathe/util/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At(value = "INVOKE", target = "Ldev/doctor4t/wathe/game/GameFunctions;killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;)V"))
    private void sparkdlc$identifyCommittedKnife(ServerPlayerEntity victim, boolean spawnBody,
                                                ServerPlayerEntity actor, Identifier reason, Operation<Void> original) {
        DepressionFakeKillCooldowns.withThreatWeaponHint(WatheItems.KNIFE, actor, victim,
                () -> original.call(victim, spawnBody, actor, reason));
    }

    @Inject(
            method = "receive(Ldev/doctor4t/wathe/util/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void sparkdlc$guardKnifeStab(
            KnifeStabPayload payload,
            ServerPlayNetworking.Context context,
            CallbackInfo ci
    ) {
        ServerPlayerEntity actor = context.player();
        if (actor.isSpectator()) {
            return;
        }
        if (!(actor.getServerWorld().getEntityById(payload.target()) instanceof ServerPlayerEntity target)
                || target.isSpectator()
                || target.distanceTo(actor) > 3.0) {
            return;
        }

        GameWorldComponent gameComponent = GameWorldComponent.KEY.get(actor.getWorld());
        if (!SparkFactionApi.canAffectPlayer(
                actor,
                target,
                GameConstants.DeathReasons.KNIFE,
                gameComponent
        )) {
            ci.cancel();
        }
    }
}

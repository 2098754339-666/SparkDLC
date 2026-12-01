package dev.caecorthus.sparkdlc.mixin.role.killer.commander;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.util.KnifeStabPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Names the knife as the weapon of a Wathe knife-stab kill, so the Commander's threat settlement halves the knife's
 * cooldown without having to infer the weapon from the held items (a Veteran's last stab removes the knife before the
 * kill). Only the threat settlement reads this name; Depression fake-kill attribution is unchanged.
 * 将 Wathe 匕首刺杀的武器指明为匕首，使指挥官的威胁结算无需从手持物品推断武器即可把匕首冷却减半（老兵最后一刺会在击杀前
 * 移除匕首）。只有威胁结算读取这一指明；抑郁假死的归因不变。
 */
@Mixin(value = KnifeStabPayload.Receiver.class, remap = false)
public abstract class CommanderThreatKnifeMixin {
    @WrapOperation(method = "receive(Ldev/doctor4t/wathe/util/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At(value = "INVOKE", target = "Ldev/doctor4t/wathe/game/GameFunctions;killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;)V"))
    private void sparkdlc$nameThreatKnife(ServerPlayerEntity victim, boolean spawnBody,
                                          ServerPlayerEntity actor, Identifier reason, Operation<Void> original) {
        SparkTraitsApi.runWithKillWeapon(WatheItems.KNIFE, actor, victim,
                () -> original.call(victim, spawnBody, actor, reason));
    }
}

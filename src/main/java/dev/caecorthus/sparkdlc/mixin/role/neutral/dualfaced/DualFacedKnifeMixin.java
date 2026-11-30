package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedWeapons;
import dev.doctor4t.wathe.util.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Validate marked knife stabs before entering Wathe's normal receiver. / 在原始处理前校验带标记的刺杀。 */
@Mixin(value = KnifeStabPayload.Receiver.class, remap = false)
public abstract class DualFacedKnifeMixin {
    @WrapMethod(method = "receive(Ldev/doctor4t/wathe/util/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V")
    private void sparkdlc$dualFacedAttack(KnifeStabPayload payload, ServerPlayNetworking.Context context,
                                         Operation<Void> original) {
        DualFacedWeapons.receive(context.player(), payload.target(), true,
                id -> original.call(id == payload.target() ? payload : new KnifeStabPayload(id), context));
    }

    @Inject(method = "receive(Ldev/doctor4t/wathe/util/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At(value = "INVOKE", target = "Ldev/doctor4t/wathe/record/GameRecordManager;recordItemUse(Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/nbt/NbtCompound;)V"))
    private void sparkdlc$dualFacedAccepted(KnifeStabPayload payload, ServerPlayNetworking.Context context, CallbackInfo ci) {
        DualFacedWeapons.accepted(context.player());
    }

    @WrapWithCondition(method = "receive(Ldev/doctor4t/wathe/util/KnifeStabPayload;Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ItemCooldownManager;set(Lnet/minecraft/item/Item;I)V", remap = true))
    private boolean sparkdlc$keepOrdinaryKnifeTimer(ItemCooldownManager manager, Item item, int ticks) {
        return !DualFacedWeapons.ignoresStabCooldown(manager, item);
    }
}

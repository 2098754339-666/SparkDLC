package dev.caecorthus.sparkdlc.mixin.role.killer.natsume;

import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeTasks;
import dev.doctor4t.wathe.record.GameRecordManager;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRecordManager.class, remap = false)
public abstract class NatsumePoisonTaskMixin {
    @Inject(method = "recordItemUse(Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/nbt/NbtCompound;)V",
            at = @At("HEAD"))
    private static void sparkdlc$recordSuccessfulVialUse(ServerPlayerEntity actor, Identifier item,
            ServerPlayerEntity target, NbtCompound details, CallbackInfo ci) {
        if (actor != null) NatsumeTasks.poisoned(actor, item);
    }
}

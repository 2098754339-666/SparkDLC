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

/**
 * Wathe seam for 夏目安安's poison task: Wathe records an item use in {@code GameRecordManager#recordItemUse} only after
 * the use went through, so HEAD hands the actor and item id to {@link NatsumeTasks#poisoned}, which completes the task
 * for a living, non-manic 夏目安安 using {@code wathe:poison_vial}. Observe only: never cancels and changes no
 * argument.
 * 夏目安安下毒任务的 Wathe 接缝：Wathe 只在物品使用成功后才于 {@code GameRecordManager#recordItemUse} 记录，因此在 HEAD 把
 * 使用者与物品 id 交给 {@link NatsumeTasks#poisoned}；存活且未疯魔的夏目安安使用 {@code wathe:poison_vial} 时完成该任务。
 * 只观察：从不取消、不改参数。
 */
@Mixin(value = GameRecordManager.class, remap = false)
public abstract class NatsumePoisonTaskMixin {
    @Inject(method = "recordItemUse(Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/nbt/NbtCompound;)V",
            at = @At("HEAD"))
    private static void sparkdlc$recordSuccessfulVialUse(ServerPlayerEntity actor, Identifier item,
            ServerPlayerEntity target, NbtCompound details, CallbackInfo ci) {
        if (actor != null) NatsumeTasks.poisoned(actor, item);
    }
}

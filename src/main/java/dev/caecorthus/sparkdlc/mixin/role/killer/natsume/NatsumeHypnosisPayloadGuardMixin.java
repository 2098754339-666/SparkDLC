package dev.caecorthus.sparkdlc.mixin.role.killer.natsume;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeHypnosisGuards;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.impl.networking.server.ServerPlayNetworkAddon;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * External seam (Fabric networking internals, like the stun, Seeker, Riftwalker and crow-body payload guards): wraps the
 * single main-thread hand-off in {@code receive} so an item-action payload from an item-locked sender (a timed-out
 * purple task) is dropped on the server thread, atomically with the handler it would have run. On Netty only the id is
 * checked ({@link NatsumeHypnosisGuards#blocksPayloadWhileLocked}: the stun deny-list plus the hypnosis extras); inside
 * the scheduled Runnable {@link NatsumeHypnosisGuards#refusesPayload} reads the lock and drops only the item actions
 * among them. Every other payload, role skills included, runs unchanged. Server authority: a modified client cannot
 * shoot, stab or use a duel weapon while item-locked. Chains with the other {@code MinecraftServer#execute} wraps.
 * 外部接缝（Fabric 网络内部实现，与眩晕、搜寻者、隙行者、化鸦本体的数据包拦截相同）：包装 {@code receive} 中唯一一次移交主线程的调用，
 * 使物品被锁定（紫色任务超时）的发送者的物品动作数据包在服务端主线程上、与其原本要执行的处理器原子地被丢弃。Netty 线程上只判断 id
 * （{@link NatsumeHypnosisGuards#blocksPayloadWhileLocked}：眩晕拦截名单加上催眠额外名单）；在被调度的 Runnable 内由
 * {@link NatsumeHypnosisGuards#refusesPayload} 读取锁状态，只丢弃其中的物品动作。其他数据包（包括职业技能）照常执行。服务端权威：
 * 修改过的客户端在物品被锁定时无法开枪、刺击或使用决斗武器。
 * 与其他 {@code MinecraftServer#execute} 包装链式叠加。
 */
@Mixin(value = ServerPlayNetworkAddon.class, remap = false)
public abstract class NatsumeHypnosisPayloadGuardMixin {
    @Shadow
    @Final
    private ServerPlayNetworking.Context context;

    @WrapOperation(
            method = "receive(Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$PlayPayloadHandler;"
                    + "Lnet/minecraft/network/packet/CustomPayload;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;execute(Ljava/lang/Runnable;)V")
    )
    private void sparkdlc$dropHypnotisedPayload(
            MinecraftServer server,
            Runnable handler,
            Operation<Void> original,
            @Local(argsOnly = true) CustomPayload payload
    ) {
        Identifier payloadId = payload == null || payload.getId() == null ? null : payload.getId().id();
        if (!NatsumeHypnosisGuards.blocksPayloadWhileLocked(payloadId)) {
            original.call(server, handler);
            return;
        }
        original.call(server, (Runnable) () -> {
            if (!NatsumeHypnosisGuards.refusesPayload(context.player(), payloadId)) {
                handler.run();
            }
        });
    }
}

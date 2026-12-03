package dev.caecorthus.sparkdlc.client.role.killer.natsume;

import dev.caecorthus.sparkdlc.net.OpenNatsumeMenuS2CPacket;
import dev.caecorthus.sparkdlc.net.RequestNatsumeMenuC2SPacket;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/** Opens the server-validated target and task picker. / 打开由服务端校验的目标与任务选择器。 */
public final class NatsumeClientModule {

    private NatsumeClientModule() {
    }

    public static void register() {
        // Fabric 0.116.7 runs play receivers on the render thread, so the screen opens directly.
        // Fabric 0.116.7 在渲染线程执行 play 阶段接收器，因此直接打开界面。
        ClientPlayNetworking.registerGlobalReceiver(OpenNatsumeMenuS2CPacket.ID, (payload, context) ->
                context.client().setScreen(new NatsumeTargetScreen(payload.targets(), payload.names())));
    }

    public static void onAbilityKey(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }
        if (!NatsumeClientState.isNatsume(GameWorldComponent.KEY.get(player.getWorld()).getRole(player))) {
            return;
        }
        if (ClientPlayNetworking.canSend(RequestNatsumeMenuC2SPacket.ID)) {
            ClientPlayNetworking.send(new RequestNatsumeMenuC2SPacket());
        }
    }
}

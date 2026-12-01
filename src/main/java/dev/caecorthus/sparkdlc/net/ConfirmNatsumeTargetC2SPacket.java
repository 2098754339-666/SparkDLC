package dev.caecorthus.sparkdlc.net;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.Uuids;

import java.util.UUID;

/**
 * Confirms the hypnosis target picked in the menu and the purple task for it (an ordinal of Wathe's
 * {@code PlayerMoodComponent.Task}; the server ignores an out-of-range value).
 * 确认菜单里选中的催眠目标及其紫色任务（Wathe {@code PlayerMoodComponent.Task} 的序号；越界值由服务端忽略）。
 */
public record ConfirmNatsumeTargetC2SPacket(UUID target, int task) implements CustomPayload {
    public static final Identifier PAYLOAD_ID = SparkDLC.id("confirm_natsume_target");
    public static final Id<ConfirmNatsumeTargetC2SPacket> ID = new Id<>(PAYLOAD_ID);
    public static final PacketCodec<RegistryByteBuf, ConfirmNatsumeTargetC2SPacket> CODEC =
            PacketCodec.tuple(Uuids.PACKET_CODEC, ConfirmNatsumeTargetC2SPacket::target,
                    PacketCodecs.VAR_INT, ConfirmNatsumeTargetC2SPacket::task, ConfirmNatsumeTargetC2SPacket::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

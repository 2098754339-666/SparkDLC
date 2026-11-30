package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record DualFacedAbilityC2SPacket() implements CustomPayload {
    public static final Identifier PAYLOAD_ID = SparkDLC.id("dual_faced_ability");
    public static final Id<DualFacedAbilityC2SPacket> ID = new Id<>(PAYLOAD_ID);
    public static final PacketCodec<RegistryByteBuf, DualFacedAbilityC2SPacket> CODEC =
            PacketCodec.unit(new DualFacedAbilityC2SPacket());

    public static void register() {
        PayloadTypeRegistry.playC2S().register(DualFacedAbilityC2SPacket.ID, DualFacedAbilityC2SPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, (packet, context) ->
                context.server().execute(() -> DualFacedPairing.use(context.player())));
    }

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}

package dev.caecorthus.sparkdlc.role.civilian.detective;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Uuids;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public final class DetectiveDeductionPackets {
    private DetectiveDeductionPackets() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(Menu.ID, Menu.CODEC);
        PayloadTypeRegistry.playS2C().register(Marks.ID, Marks.CODEC);
        PayloadTypeRegistry.playC2S().register(Submit.ID, Submit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Submit.ID, (packet, ctx) ->
                DetectiveCombat.submit(ctx.player(), packet.token(), packet.guess()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> DetectiveCombat.syncMarks(handler.player));
    }

    static void syncMarks(ServerPlayerEntity player, Collection<UUID> marks) {
        if (ServerPlayNetworking.canSend(player, Marks.ID)) {
            ServerPlayNetworking.send(player, new Marks(List.copyOf(marks)));
        }
    }

    public record Menu(UUID token, NbtCompound names) implements CustomPayload {
        public static final Id<Menu> ID = new Id<>(SparkDLC.id("detective_deduction_menu"));
        static final PacketCodec<RegistryByteBuf, Menu> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, Menu::token, PacketCodecs.NBT_COMPOUND, Menu::names, Menu::new);
        @Override public Id<Menu> getId() { return ID; }
    }

    public record Submit(UUID token, UUID guess) implements CustomPayload {
        public static final Id<Submit> ID = new Id<>(SparkDLC.id("detective_deduction_submit"));
        static final PacketCodec<RegistryByteBuf, Submit> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, Submit::token, Uuids.PACKET_CODEC, Submit::guess, Submit::new);
        @Override public Id<Submit> getId() { return ID; }
    }

    public record Marks(List<UUID> targets) implements CustomPayload {
        public static final Id<Marks> ID = new Id<>(SparkDLC.id("detective_deduction_marks"));
        static final PacketCodec<RegistryByteBuf, Marks> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC.collect(PacketCodecs.toList()), Marks::targets, Marks::new);
        @Override public Id<Marks> getId() { return ID; }
    }
}

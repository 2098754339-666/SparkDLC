package dev.caecorthus.sparkdlc.role.killer.commander;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Uuids;

import java.util.List;
import java.util.UUID;

public final class CommanderPackets {
    private CommanderPackets() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Request.ID, Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Select.ID, Select.CODEC);
        PayloadTypeRegistry.playS2C().register(Menu.ID, Menu.CODEC);
        PayloadTypeRegistry.playS2C().register(Status.ID, Status.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.ID,
                (packet, context) -> context.server().execute(() -> CommanderRole.requestMenu(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(Select.ID,
                (packet, context) -> context.server().execute(() ->
                        CommanderRole.select(context.player(), packet.target(), packet.token())));
    }

    public record Request() implements CustomPayload {
        public static final Id<Request> ID = new Id<>(SparkDLC.id("request_commander_menu"));
        public static final PacketCodec<RegistryByteBuf, Request> CODEC = PacketCodec.unit(new Request());
        @Override public Id<Request> getId() { return ID; }
    }

    public record Select(UUID target, int token) implements CustomPayload {
        public static final Id<Select> ID = new Id<>(SparkDLC.id("select_commander_threat"));
        public static final PacketCodec<RegistryByteBuf, Select> CODEC = PacketCodec.tuple(
                Uuids.PACKET_CODEC, Select::target, PacketCodecs.VAR_INT, Select::token, Select::new);
        @Override public Id<Select> getId() { return ID; }
    }

    public record Menu(int token, List<UUID> targets, List<String> names) implements CustomPayload {
        public static final Id<Menu> ID = new Id<>(SparkDLC.id("open_commander_menu"));
        public static final PacketCodec<RegistryByteBuf, Menu> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Menu::token, Uuids.PACKET_CODEC.collect(PacketCodecs.toList()), Menu::targets,
                PacketCodecs.STRING.collect(PacketCodecs.toList()), Menu::names, Menu::new);
        @Override public Id<Menu> getId() { return ID; }
    }

    public record Status(boolean lastKiller, List<UUID> threats) implements CustomPayload {
        public static final Id<Status> ID = new Id<>(SparkDLC.id("commander_status"));
        public static final Status EMPTY = new Status(false, List.of());
        public static final PacketCodec<RegistryByteBuf, Status> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, Status::lastKiller, Uuids.PACKET_CODEC.collect(PacketCodecs.toList()),
                Status::threats, Status::new);
        @Override public Id<Status> getId() { return ID; }
    }
}

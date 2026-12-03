package dev.caecorthus.sparkdlc.round.revive;

import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.jetbrains.annotations.Nullable;

/** Owns one pending decision per dead player on the server thread. / 服务端主线程上每名死者只保留一份待答复邀请。 */
public final class RevivalOffers {
    private static final int TIMEOUT_TICKS = 15 * 20;
    private static final Map<ServerPlayerEntity, Pending> OFFERS = new HashMap<>();

    private RevivalOffers() {}

    private record Pending(UUID token, ServerWorld world, int expires, Consumer<Boolean> answer) {}

    private static boolean registered;

    /**
     * Start-up step of the shared core (listeners, so not from the packet hub): expiry, disconnect and the round and
     * server boundaries.
     * 共享核心的启动步骤（注册的是监听器，因此不放在数据包注册中心）：过期、断线以及回合与服务器边界。
     */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        ServerTickEvents.END_SERVER_TICK.register(RevivalOffers::expire);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> finish(handler.player, false));
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) -> discardWorld(world));
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> discardWorld(world));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerWorld world : server.getWorlds()) discardWorld(world);
        });
    }

    public static @Nullable UUID offer(ServerPlayerEntity player, Consumer<Boolean> answer) {
        if (!canAnswer(player) || OFFERS.containsKey(player)
                || !ServerPlayNetworking.canSend(player, RevivalOfferPackets.Offer.ID)) return null;
        UUID token = UUID.randomUUID();
        OFFERS.put(player, new Pending(token, player.getServerWorld(),
                player.getServerWorld().getServer().getTicks() + TIMEOUT_TICKS, answer));
        ServerPlayNetworking.send(player, new RevivalOfferPackets.Offer(token, true));
        return token;
    }

    public static void cancel(ServerPlayerEntity player, UUID token) {
        Pending pending = OFFERS.get(player);
        if (pending != null && pending.token().equals(token)) finish(player, false);
    }

    static void answer(ServerPlayerEntity player, UUID token, boolean accepted) {
        Pending pending = OFFERS.get(player);
        if (pending == null || !pending.token().equals(token)) return;
        finish(player, accepted && stillValid(player, pending));
    }

    private static void expire(MinecraftServer server) {
        for (var row : List.copyOf(OFFERS.entrySet())) {
            if (row.getValue().world().getServer() == server && !stillValid(row.getKey(), row.getValue())) {
                cancel(row.getKey(), row.getValue().token());
            }
        }
    }

    private static boolean stillValid(ServerPlayerEntity player, Pending pending) {
        return player.getServerWorld() == pending.world()
                && pending.world().getServer().getTicks() - pending.expires() < 0
                && canAnswer(player);
    }

    private static boolean canAnswer(ServerPlayerEntity player) {
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getWorld());
        return game.getGameStatus() == GameWorldComponent.GameStatus.ACTIVE
                && game.hasAnyRole(player.getUuid()) && game.isPlayerDead(player.getUuid()) && player.isSpectator();
    }

    private static void discardWorld(net.minecraft.world.World world) {
        for (var row : List.copyOf(OFFERS.entrySet())) {
            if (row.getValue().world() == world) close(row.getKey());
        }
    }

    private static void finish(ServerPlayerEntity player, boolean accepted) {
        Pending pending = close(player);
        if (pending != null) pending.answer().accept(accepted);
    }

    private static @Nullable Pending close(ServerPlayerEntity player) {
        Pending pending = OFFERS.remove(player);
        if (pending != null && ServerPlayNetworking.canSend(player, RevivalOfferPackets.Offer.ID)) {
            ServerPlayNetworking.send(player, new RevivalOfferPackets.Offer(pending.token(), false));
        }
        return pending;
    }
}

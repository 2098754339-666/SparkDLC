package dev.caecorthus.sparkdlc.role.killer.ninja;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.compat.noellesroles.NoellesSilenceBridge;
import dev.caecorthus.sparkdlc.component.WitchPlayerComponent;
import dev.caecorthus.sparkdlc.role.civilian.controlexpert.ControlExpertStatusComponent;
import dev.caecorthus.sparkdlc.role.civilian.controlexpert.ControlExpertStun;
import dev.caecorthus.sparkdlc.role.witch.grandwitch.GrandWitchFearService;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NinjaSecondSkill {
    private static final int HOLD_TICKS = 200;
    private static final Map<UUID, State> STATES = new HashMap<>();

    private record State(long ready, long until, Vec3d position) {}

    private NinjaSecondSkill() {}

    public static void register() {
        PayloadTypeRegistry.playC2S().register(UseNinjaSecondSkillC2SPacket.ID, UseNinjaSecondSkillC2SPacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UseNinjaSecondSkillC2SPacket.ID,
                (payload, context) -> use(context.player()));
    }

    static void registerLifecycle() {
        ResetPlayer.EVENT.register(player -> assign(player, false));
        dev.doctor4t.wathe.api.event.GameEvents.ON_FINISH_FINALIZE.register((world, game) ->
                world.getPlayers().forEach(player -> {
                    if (player instanceof ServerPlayerEntity serverPlayer) assign(serverPlayer, false);
                }));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
        dev.caecorthus.sparkdlc.util.ServerDisconnectCleanup.register((player, server) -> {
            State state = STATES.get(player.getUuid());
            if (state != null && state.until() != 0) {
                STATES.put(player.getUuid(), new State(state.ready(), 0, null));
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var world : server.getWorlds()) {
                for (ServerPlayerEntity player : world.getPlayers()) {
                    tick(player);
                }
            }
        });
    }

    static void assign(ServerPlayerEntity player, boolean ninja) {
        STATES.remove(player.getUuid());
        ControlExpertStatusComponent.KEY.get(player).setInputHold(false);
        if (ninja) {
            STATES.put(player.getUuid(), new State(player.getWorld().getTime() + 1200, 0, null));
        }
    }

    private static void use(ServerPlayerEntity player) {
        long now = player.getWorld().getTime();
        State state = STATES.get(player.getUuid());
        if (!eligible(player) || state == null
                || ControlExpertStun.isStunned(player) || NinjaGrappleService.isHeld(player)
                || NoellesSilenceBridge.isSilenced(player) || SparkTraitsApi.isRoleSkillBlocked(player)
                || GrandWitchFearService.denyRoleSkillIfFeared(player)) {
            return;
        }
        if (state.ready() > now) {
            player.sendMessage(Text.translatable("message.sparkdlc.ninja.focus_cooldown",
                    (state.ready() - now + 19) / 20), true);
            return;
        }
        NinjaGrappleService.discardHook(player);
        player.clearActiveItem();
        player.setVelocity(Vec3d.ZERO);
        STATES.put(player.getUuid(), new State(now + 900, now + HOLD_TICKS, player.getPos()));
        ControlExpertStatusComponent.KEY.get(player).setInputHold(true);
        player.sendMessage(Text.translatable("message.sparkdlc.ninja.focus"), true);
    }

    private static void tick(ServerPlayerEntity player) {
        State state = STATES.get(player.getUuid());
        if (state == null || state.until() == 0) {
            return;
        }
        if (!eligible(player)) {
            assign(player, false);
            return;
        }
        if (player.getWorld().getTime() < state.until()) {
            // The input lock handles the client; the anchor is authoritative for server movement.
            // 输入锁负责客户端，服务端用锚点约束实际位置。
            if (player.getPos().squaredDistanceTo(state.position()) > 0.01) {
                Vec3d pos = state.position();
                player.networkHandler.requestTeleport(pos.x, pos.y, pos.z, player.getYaw(), player.getPitch());
            }
            player.setVelocity(Vec3d.ZERO);
            return;
        }
        STATES.put(player.getUuid(), new State(state.ready(), 0, null));
        ControlExpertStatusComponent.KEY.get(player).setInputHold(false);
        WitchPlayerComponent witch = WitchPlayerComponent.KEY.get(player);
        witch.clearNinjaParryWindow();
        witch.setCooldownTicks(0);
        player.getItemCooldownManager().remove(SparkDlcItems.ninjaKnife());
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, 4));
        player.sendMessage(Text.translatable("message.sparkdlc.ninja.focus_ready"), true);
    }

    private static boolean eligible(ServerPlayerEntity player) {
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getWorld());
        return game.getGameStatus() == GameWorldComponent.GameStatus.ACTIVE
                && NinjaRules.isNinja(game.getRole(player)) && GameFunctions.isPlayerPlayingAndAlive(player);
    }
}

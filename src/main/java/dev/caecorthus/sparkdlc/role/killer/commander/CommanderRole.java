package dev.caecorthus.sparkdlc.role.killer.commander;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.compat.noellesroles.NoellesSilenceBridge;
import dev.caecorthus.sparkdlc.compat.noellesroles.NoellesTaotieSeekerBridge;
import dev.caecorthus.sparkdlc.economy.KillerTeamEconomyService;
import dev.caecorthus.sparkdlc.faction.api.FactionIds;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.role.civilian.controlexpert.ControlExpertStun;
import dev.caecorthus.sparkdlc.role.civilian.undercover.UndercoverRoleRules;
import dev.caecorthus.sparkdlc.role.killer.ninja.NinjaGrappleService;
import dev.caecorthus.sparkdlc.role.witch.grandwitch.GrandWitchFearService;
import dev.caecorthus.sparkdlc.role.witch.riftwalker.session.RiftSessionService;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.caecorthus.sparkdlc.trait.api.TraitIds;
import dev.caecorthus.sparkdlc.trait.effective.EffectiveTraitService;
import dev.caecorthus.sparkdlc.trait.civilian.depression.DepressionFakeKillCooldowns;
import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.api.event.RoleAssigned;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class CommanderRole {
    public static final Identifier ID = SparkDLC.id("commander");
    public static final String NAME_KEY = "announcement.role.sparkdlc.commander";
    public static final int COLOR = 0x808080;
    public static final int THREAT_COLOR = 0xFF9B36;
    static final int OPENING_COOLDOWN = 50 * 20;
    static final int THREAT_DEATH_COOLDOWN = 30 * 20;
    private static final Map<ServerWorld, Round> ROUNDS = new HashMap<>();
    private static CommanderPackets.Status clientStatus = CommanderPackets.Status.EMPTY;

    private CommanderRole() {}

    private static final class Round {
        final Map<UUID, State> commanders = new HashMap<>();
        final Map<UUID, CommanderPackets.Status> sent = new HashMap<>();
    }

    private static final class State {
        final LinkedHashSet<UUID> threats = new LinkedHashSet<>();
        long cooldownUntil;
        long openedAt = Long.MIN_VALUE;
        int selectionToken;
        boolean menuOpen;
        boolean lastKiller;

        State(long now) {
            cooldownUntil = now + OPENING_COOLDOWN;
        }
    }

    public static void register() {
        CommanderShop.register();
        RoleAssigned.EVENT.register((player, role) -> {
            if (player instanceof ServerPlayerEntity server) {
                remove(server);
                if (isCommander(role)) stateFor(server);
            }
        });
        ResetPlayer.EVENT.register(CommanderRole::remove);
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) -> {
            if (!(world instanceof ServerWorld server)) return;
            for (ServerPlayerEntity commander : server.getPlayers()) {
                if (!isCommander(game.getRole(commander))) continue;
                State state = stateFor(commander);
                state.cooldownUntil = world.getTime() + OPENING_COOLDOWN;
                for (ServerPlayerEntity candidate : server.getPlayers()) {
                    if (isTraitor(candidate, game)) {
                        Role role = game.getRole(candidate);
                        commander.sendMessage(Text.translatable("message.sparkdlc.commander.traitor_role",
                                Text.translatable("announcement.role." + role.identifier().getPath())), false);
                    }
                }
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(
                server -> ROUNDS.keySet().removeIf(world -> world.getServer() == server));
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            if (world instanceof ServerWorld server) clearRound(server);
        });
        ServerTickEvents.END_WORLD_TICK.register(CommanderRole::tick);
    }

    public static boolean isCommander(@Nullable Role role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isCommander(PlayerEntity player) {
        return isCommander(GameWorldComponent.KEY.get(player.getWorld()).getRole(player));
    }

    public static boolean isEffectiveKiller(PlayerEntity player, GameWorldComponent game) {
        return FactionIds.KILLER.equals(SparkFactionApi.resolveEffectiveFaction(player, game));
    }

    public static boolean isTraitor(ServerPlayerEntity player, GameWorldComponent game) {
        Role role = game.getRole(player);
        return role != null && EffectiveTraitService.isOriginalKiller(role)
                && SparkTraitsApi.hasActiveTrait(player, TraitIds.CONSCIENCE);
    }

    private static boolean alive(ServerPlayerEntity player) {
        return !player.isSpectator() && GameFunctions.isPlayerPlayingAndAlive(player);
    }

    static boolean active(ServerPlayerEntity player) {
        return GameWorldComponent.KEY.get(player.getWorld()).getGameStatus() == GameWorldComponent.GameStatus.ACTIVE
                && alive(player);
    }

    private static State stateFor(ServerPlayerEntity player) {
        return ROUNDS.computeIfAbsent(player.getServerWorld(), ignored -> new Round()).commanders
                .computeIfAbsent(player.getUuid(), ignored -> new State(player.getWorld().getTime()));
    }

    private static @Nullable State findState(ServerPlayerEntity player) {
        Round round = ROUNDS.get(player.getServerWorld());
        return round == null ? null : round.commanders.get(player.getUuid());
    }

    private static void remove(ServerPlayerEntity player) {
        Round round = ROUNDS.get(player.getServerWorld());
        if (round != null) {
            round.commanders.remove(player.getUuid());
            if (round.sent.remove(player.getUuid()) != null) sendStatus(player, CommanderPackets.Status.EMPTY);
        }
    }

    private static void clearRound(ServerWorld world) {
        Round round = ROUNDS.remove(world);
        if (round != null) {
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (round.sent.containsKey(player.getUuid())) sendStatus(player, CommanderPackets.Status.EMPTY);
            }
        }
    }

    static void tick(ServerWorld world) {
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) return;
        Round round = ROUNDS.get(world);
        if (round == null) return;
        syncRound(world, game, round, livingKillers(world, game));
    }

    private static List<ServerPlayerEntity> livingKillers(ServerWorld world, GameWorldComponent game) {
        // A feign can put a living killer in spectator mode without committing a death.
        // 假死可能让仍然存活的杀手进入旁观模式，阵营存活人数以实际死亡记录为准。
        return world.getPlayers(player -> game.hasAnyRole(player) && !game.isPlayerDead(player.getUuid())
                && isEffectiveKiller(player, game));
    }

    private static void syncRound(ServerWorld world, GameWorldComponent game, Round round,
                                  List<ServerPlayerEntity> killers) {
        if (killers.size() == 1) {
            ServerPlayerEntity last = killers.getFirst();
            State state = round.commanders.get(last.getUuid());
            if (state != null && isCommander(game.getRole(last)) && !state.lastKiller) {
                state.lastKiller = true;
                int remaining = ExactItemCooldowns.remainingTicks(last, WatheItems.REVOLVER);
                if (remaining > 0) ExactItemCooldowns.setPastModifiers(last, WatheItems.REVOLVER, remaining * 7 / 10);
            }
        }
        Set<UUID> threats = new TreeSet<>();
        round.commanders.values().forEach(state -> threats.addAll(state.threats));
        for (ServerPlayerEntity player : world.getPlayers()) {
            UUID id = player.getUuid();
            State state = round.commanders.get(id);
            CommanderPackets.Status next = alive(player) && isEffectiveKiller(player, game)
                    ? new CommanderPackets.Status(state != null && state.lastKiller, List.copyOf(threats))
                    : CommanderPackets.Status.EMPTY;
            if (next.equals(round.sent.getOrDefault(id, CommanderPackets.Status.EMPTY))) continue;
            if (sendStatus(player, next)) {
                if (next.equals(CommanderPackets.Status.EMPTY)) round.sent.remove(id);
                else round.sent.put(id, next);
            }
        }
        round.sent.keySet().removeIf(id -> world.getPlayerByUuid(id) == null);
    }

    private static boolean sendStatus(ServerPlayerEntity player, CommanderPackets.Status status) {
        if (player.networkHandler == null || !ServerPlayNetworking.canSend(player, CommanderPackets.Status.ID)) return false;
        ServerPlayNetworking.send(player, status);
        return true;
    }

    public static void setClientStatus(CommanderPackets.Status status) {
        clientStatus = status;
    }

    public static boolean isClientThreat(UUID player) {
        return clientStatus.threats().contains(player);
    }

    public static boolean lastKillerUnlocked(PlayerEntity player) {
        if (player.getWorld().isClient) return clientStatus.lastKiller();
        if (!(player instanceof ServerPlayerEntity server)) return false;
        State state = findState(server);
        return state != null && state.lastKiller;
    }

    private static boolean mayUse(ServerPlayerEntity player, State state) {
        long now = player.getWorld().getTime();
        if (now < state.cooldownUntil) {
            player.sendMessage(Text.translatable("message.sparkdlc.commander.cooldown",
                    (state.cooldownUntil - now + 19) / 20), true);
            return false;
        }
        return !NinjaGrappleService.isHeld(player) && !ControlExpertStun.isStunned(player)
                && !NoellesTaotieSeekerBridge.isSwallowed(player) && !NoellesSilenceBridge.isSilenced(player)
                && !RiftSessionService.isInside(player) && !SparkTraitsApi.isRoleSkillBlocked(player)
                && !GrandWitchFearService.denyRoleSkillIfFeared(player);
    }

    static void requestMenu(ServerPlayerEntity player) {
        if (!active(player) || !isCommander(player)) return;
        State state = stateFor(player);
        long now = player.getWorld().getTime();
        if (state.openedAt == now || !mayUse(player, state)
                || !ServerPlayNetworking.canSend(player, CommanderPackets.Menu.ID)) return;
        List<ServerPlayerEntity> targets = player.getServerWorld().getPlayers(CommanderRole::alive);
        state.openedAt = now;
        state.menuOpen = true;
        ServerPlayNetworking.send(player, new CommanderPackets.Menu(++state.selectionToken,
                targets.stream().map(PlayerEntity::getUuid).toList(),
                targets.stream().map(target -> target.getGameProfile().getName()).toList()));
    }

    static void select(ServerPlayerEntity player, UUID targetId, int token) {
        State state = findState(player);
        if (!active(player) || !isCommander(player) || state == null
                || !state.menuOpen || state.selectionToken != token || !mayUse(player, state)) return;
        state.menuOpen = false;
        if (player.getServerWorld().getPlayerByUuid(targetId) instanceof ServerPlayerEntity target) mark(player, target);
    }

    static boolean mark(ServerPlayerEntity player, ServerPlayerEntity target) {
        if (!active(player) || !isCommander(player) || !alive(target) || target.getWorld() != player.getWorld()) return false;
        State state = stateFor(player);
        if (player.getWorld().getTime() < state.cooldownUntil || !state.threats.add(target.getUuid())) return false;
        if (state.threats.size() > 2) state.threats.removeFirst();
        ServerWorld world = player.getServerWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        List<ServerPlayerEntity> killers = livingKillers(world, game);
        notifyKillers(killers, "message.sparkdlc.commander.marked", target, true);
        NbtCompound replay = new NbtCompound();
        replay.putString("action", "mark_threat");
        dev.doctor4t.wathe.record.GameRecordManager.recordSkillUse(player, ID, target, replay);
        syncRound(world, game, ROUNDS.get(world), killers);
        return true;
    }

    /** Called after death interception has settled. Capture trait/source before Wathe resets the victim.
     *  在死亡拦截结算之后调用；受害者词条和武器来源在 Wathe 重置之前采集。 */
    public static void confirmedDeath(ServerPlayerEntity victim, @Nullable ServerPlayerEntity actor, Identifier reason,
                                      boolean traitor, boolean needle) {
        ServerWorld world = victim.getServerWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        Round round = ROUNDS.get(world);
        if (round == null || game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) return;
        UUID id = victim.getUuid();
        round.commanders.remove(id);
        List<ServerPlayerEntity> killers = livingKillers(world, game);
        Role victimRole = game.getRole(victim);
        boolean undercover = UndercoverRoleRules.isUndercover(victimRole);
        if (isCommander(victimRole)) {
            Text message = Text.translatable("message.sparkdlc.commander.died", victim.getGameProfile().getName());
            for (ServerPlayerEntity player : world.getPlayers()) {
                if (alive(player) && (isEffectiveKiller(player, game)
                        || UndercoverRoleRules.isUndercover(game.getRole(player)))) player.sendMessage(message, false);
            }
        }
        boolean marked = false;
        for (ServerPlayerEntity commander : world.getPlayers()) {
            State state = round.commanders.get(commander.getUuid());
            if (state == null || !alive(commander) || !isCommander(game.getRole(commander))) continue;
            if (state.threats.remove(id)) {
                marked = true;
                state.cooldownUntil = world.getTime() + THREAT_DEATH_COOLDOWN;
                state.menuOpen = false;
            }
            if (traitor || undercover) {
                commander.sendMessage(Text.translatable(undercover ? "message.sparkdlc.commander.undercover_dead"
                        : "message.sparkdlc.commander.traitor_dead", victim.getGameProfile().getName()), false);
            }
        }
        if (marked && actor != null && actor.getWorld() == world && isEffectiveKiller(actor, game)) {
            DepressionFakeKillCooldowns.onThreatKilled(actor, victim, reason, needle);
            KillerTeamEconomyService.creditBonus(world, (killers.size() + 1) * 25);
            notifyKillers(killers, "message.sparkdlc.commander.cleared", victim, false);
        }
        syncRound(world, game, round, killers);
    }

    private static void notifyKillers(List<ServerPlayerEntity> killers, String key, ServerPlayerEntity target,
                                      boolean actionBar) {
        Text message = Text.translatable(key, target.getGameProfile().getName());
        for (ServerPlayerEntity killer : killers) {
            if (alive(killer)) killer.sendMessage(message, actionBar);
        }
    }
}

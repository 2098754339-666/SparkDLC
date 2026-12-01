package dev.caecorthus.sparkdlc.role.civilian.detective;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.role.FeigningVictims;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.caecorthus.sparkdlc.trait.api.TraitIds;
import dev.doctor4t.wathe.api.event.CanSeeMoney;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.KillPlayer;
import dev.doctor4t.wathe.api.event.RoleAssigned;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.api.event.TaskComplete;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.entity.PlayerBodyEntity;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.record.GameRecordManager;
import dev.doctor4t.wathe.record.GameRecordTypes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DetectiveCombat {
    public static final Identifier SHAME = SparkDLC.id("shame");
    public static final Identifier ARROW = SparkDLC.id("poison_arrow");
    private static final int PRICE = 50;
    private static final Map<ServerWorld, Map<UUID, Long>> RECENT_KILLS = new HashMap<>();
    private static final Map<UUID, State> DETECTIVES = new HashMap<>();

    private static final class State {
        final Set<UUID> marked = new HashSet<>();
        long replenishAt;
        @Nullable Session session;
    }

    private record Session(UUID token, UUID body, UUID killer, Set<UUID> choices) {}

    private DetectiveCombat() {}

    public static void register() {
        RoleAssigned.EVENT.register((player, role) -> {
            if (!(player instanceof ServerPlayerEntity detective)) return;
            clear(detective);
            if (DetectiveRules.isDetective(role)) {
                DETECTIVES.put(player.getUuid(), new State());
                player.giveItemStack(SparkDlcItems.detectiveBow().getDefaultStack());
                player.giveItemStack(SparkDlcItems.poisonArrow().getDefaultStack());
                PlayerShopComponent.KEY.get(player).setBalance(0);
            }
        });
        KillPlayer.AFTER.register((victim, killer, reason) -> {
            if (!SparkTraitsApi.isLastStandDeathIntercepted(victim)) clear(victim);
        });
        ResetPlayer.EVENT.register(DetectiveCombat::clear);
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            RECENT_KILLS.remove(world);
            for (var player : world.getPlayers()) {
                if (player instanceof ServerPlayerEntity serverPlayer) clear(serverPlayer);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            RECENT_KILLS.clear();
            DETECTIVES.clear();
        });
        TaskComplete.EVENT.register((player, task) -> {
            if (eligible(player) && !hasImpostor(player)) PlayerShopComponent.KEY.get(player).addToBalance(50);
        });
        CanSeeMoney.EVENT.register(player -> isDetective(player) && GameFunctions.isPlayerPlayingAndAlive(player)
                ? CanSeeMoney.Result.ALLOW : null);
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (player instanceof ServerPlayerEntity detective && hand == Hand.MAIN_HAND
                    && entity instanceof PlayerBodyEntity body && eligible(detective)
                    && detective.getMainHandStack().isEmpty()
                    && !dev.caecorthus.sparkdlc.role.AbilityLocks.isLocked(detective, dev.caecorthus.sparkdlc.role.AbilityLocks.of(
                        dev.caecorthus.sparkdlc.role.AbilityLocks.Lock.ROLE_SKILL_BLOCK,
                        dev.caecorthus.sparkdlc.role.AbilityLocks.Lock.CONTROL_EXPERT_STUN))) {
                open(detective, body);
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
        ServerTickEvents.END_WORLD_TICK.register(DetectiveCombat::tick);
        ServerLifecycleEvents.SERVER_STARTING.register(server -> SparkTraitsApi.registerTerminalDeathReason(SHAME));
    }

    public static boolean isDetective(PlayerEntity player) {
        return DetectiveRules.isDetective(GameWorldComponent.KEY.get(player.getWorld()).getRole(player));
    }

    private static boolean eligible(PlayerEntity player) {
        return isDetective(player) && GameFunctions.isPlayerPlayingAndAlive(player)
                && GameWorldComponent.KEY.get(player.getWorld()).getGameStatus() == GameWorldComponent.GameStatus.ACTIVE;
    }

    private static boolean hasImpostor(PlayerEntity player) {
        return SparkTraitsApi.hasActiveTrait(player, TraitIds.IMPOSTOR);
    }

    public static void fired(ServerPlayerEntity player) {
        DETECTIVES.computeIfAbsent(player.getUuid(), ignored -> new State()).replenishAt =
                player.getWorld().getTime() + 60;
    }

    private static void tick(ServerWorld world) {
        long now = world.getTime();
        for (ServerPlayerEntity player : world.getPlayers()) {
            State state = DETECTIVES.get(player.getUuid());
            if (state == null || !eligible(player)) continue;
            if (state.replenishAt > 0 && now >= state.replenishAt) {
                ItemStack ammo = SparkDlcItems.poisonArrow().getDefaultStack();
                if (player.getInventory().contains(stack -> stack.isOf(SparkDlcItems.poisonArrow()))
                        || player.getInventory().insertStack(ammo)) {
                    state.replenishAt = 0;
                }
            }
        }
    }

    public static void recordKill(ServerPlayerEntity actor, ServerPlayerEntity victim) {
        if (actor.getWorld() == victim.getWorld()) {
            RECENT_KILLS.computeIfAbsent(victim.getServerWorld(), ignored -> new HashMap<>())
                    .put(actor.getUuid(), victim.getWorld().getTime());
        }
    }

    public static void hit(ServerPlayerEntity player, ServerPlayerEntity target) {
        if (!eligible(player) || player == target || !GameFunctions.isPlayerPlayingAndAlive(target)) return;
        boolean impostor = hasImpostor(player);
        State state = DETECTIVES.computeIfAbsent(player.getUuid(), ignored -> new State());
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getWorld());
        PlayerShopComponent wallet = PlayerShopComponent.KEY.get(player);
        if (impostor) {
            if (wallet.getBalance() < PRICE || player.getItemCooldownManager().isCoolingDown(SparkDlcItems.detectiveBow())) {
                return;
            }
        } else if (!state.marked.contains(target.getUuid()) && !killedRecently(target)) {
            GameFunctions.killPlayer(player, true, null, SHAME, true);
            return;
        }
        if (!SparkFactionApi.canAffectPlayer(player, target, ARROW, game)) return;
        GameFunctions.killPlayer(target, true, player, ARROW);
        if (impostor && game.isPlayerDead(target.getUuid()) && !SparkTraitsApi.isLastStandDeathIntercepted(target)) {
            // The arrow costs 50 from the pre-hit wallet; native kill rewards may have already been applied.
            // 从命中前的余额收取 50 元，保留击杀流程已发出的正常奖励。
            wallet.addToBalance(-PRICE);
            player.getItemCooldownManager().set(SparkDlcItems.detectiveBow(), 300);
        }
    }

    private static boolean killedRecently(ServerPlayerEntity target) {
        Map<UUID, Long> kills = RECENT_KILLS.get(target.getServerWorld());
        Long tick = kills == null ? null : kills.get(target.getUuid());
        return tick != null && target.getWorld().getTime() - tick <= 600;
    }

    private static void open(ServerPlayerEntity detective, PlayerBodyEntity body) {
        if (!withinReach(detective, body)) return;
        UUID killer = killerOf(body);
        if (killer == null) {
            detective.sendMessage(Text.translatable("message.sparkdlc.detective.no_evidence"), true);
            return;
        }
        Map<UUID, String> candidates = new LinkedHashMap<>();
        var match = GameRecordManager.getCurrentMatch();
        if (match != null) {
            for (UUID id : GameWorldComponent.KEY.get(detective.getWorld()).getAllPlayers()) {
                if (id.equals(body.getPlayerUuid())) continue;
                var profile = detective.getServer().getUserCache().getByUuid(id);
                candidates.put(id, profile.map(com.mojang.authlib.GameProfile::getName).orElse(id.toString()));
            }
        }
        State state = DETECTIVES.computeIfAbsent(detective.getUuid(), ignored -> new State());
        UUID token = UUID.randomUUID();
        state.session = new Session(token, body.getUuid(), killer, Set.copyOf(candidates.keySet()));
        NbtCompound names = new NbtCompound();
        candidates.forEach((uuid, name) -> names.putString(uuid.toString(), name));
        ServerPlayNetworking.send(detective, new DetectiveDeductionPackets.Menu(token, names));
    }

    static void submit(ServerPlayerEntity detective, UUID token, UUID guess) {
        State state = DETECTIVES.get(detective.getUuid());
        if (!eligible(detective) || state == null || state.session == null || !state.session.token.equals(token)
                || !state.session.choices.contains(guess)) return;
        Session session = state.session;
        state.session = null;
        if (!(detective.getServerWorld().getEntity(session.body) instanceof PlayerBodyEntity body)
                || !withinReach(detective, body) || !session.killer.equals(killerOf(body))) return;
        PlayerShopComponent wallet = PlayerShopComponent.KEY.get(detective);
        if (wallet.getBalance() < PRICE) {
            detective.sendMessage(Text.translatable("message.sparkdlc.detective.cannot_pay"), true);
            return;
        }
        wallet.addToBalance(-PRICE);
        if (!session.killer.equals(guess)) {
            detective.sendMessage(Text.translatable("message.sparkdlc.detective.wrong_guess"), true);
            return;
        }
        state.marked.add(guess);
        DetectiveDeductionPackets.syncMarks(detective, state.marked);
        if (detective.getServerWorld().getPlayerByUuid(guess) instanceof ServerPlayerEntity murderer) {
            murderer.sendMessage(Text.translatable("message.sparkdlc.detective.marked"), true);
        }
    }

    static void syncMarks(ServerPlayerEntity detective) {
        State state = DETECTIVES.get(detective.getUuid());
        DetectiveDeductionPackets.syncMarks(detective, state == null ? Set.of() : state.marked);
    }

    private static boolean withinReach(ServerPlayerEntity player, PlayerBodyEntity body) {
        return player.getWorld() == body.getWorld() && body.isAlive() && player.canSee(body)
                && player.getEyePos().squaredDistanceTo(body.getBoundingBox().getCenter()) <= 4.5 * 4.5;
    }

    private static @Nullable UUID killerOf(PlayerBodyEntity body) {
        if (!GameWorldComponent.KEY.get(body.getWorld()).isPlayerDead(body.getPlayerUuid())
                || FeigningVictims.isFakeBody(body) || SparkTraitsApi.isFakeDeathBody(body)
                || !GameRecordManager.hasActiveMatch()) return null;
        var match = GameRecordManager.getCurrentMatch();
        if (match == null || !match.getDimensionId().equals(body.getWorld().getRegistryKey().getValue())) return null;
        var events = match.getEvents();
        for (int index = events.size() - 1; index >= 0; index--) {
            var event = events.get(index);
            if (event.worldTick() < body.getDeathGameTime()) break;
            if (event.worldTick() != body.getDeathGameTime() || !GameRecordTypes.DEATH.equals(event.type())) continue;
            NbtCompound data = event.data();
            if (data.containsUuid("target") && body.getPlayerUuid().equals(data.getUuid("target"))
                    && body.getDeathReason().toString().equals(data.getString("death_reason"))
                    && data.containsUuid("actor")) {
                return data.getUuid("actor");
            }
        }
        return null;
    }

    private static void clear(ServerPlayerEntity player) {
        if (DETECTIVES.remove(player.getUuid()) == null) return;
        player.getInventory().remove(stack -> stack.isOf(SparkDlcItems.detectiveBow()), Integer.MAX_VALUE, player.playerScreenHandler.getCraftingInput());
        DetectiveDeductionPackets.syncMarks(player, Set.of());
    }
}

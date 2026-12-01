package dev.caecorthus.sparkdlc.role.killer.bellringer;

import dev.caecorthus.sparkdlc.faction.api.FactionIds;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.role.witch.abysslistener.AbyssSuppression;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

public final class BellRingerBuffs {
    private record Aura(long next, int remaining) {}
    private static final Map<UUID, Aura> AURAS = new HashMap<>();
    private static final Map<UUID, Integer> LOW_SANITY_KILLS = new HashMap<>();
    private static final HashSet<UUID> SHIELDS = new HashSet<>();

    private BellRingerBuffs() {}

    static void register() {
        PlacedBell.register();
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            AURAS.clear();
            LOW_SANITY_KILLS.clear();
            SHIELDS.clear();
        });
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) -> {
            for (var player : world.getPlayers()) {
                LOW_SANITY_KILLS.remove(player.getUuid());
                SHIELDS.remove(player.getUuid());
            }
        });
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            for (var player : world.getPlayers()) {
                AURAS.remove(player.getUuid());
                LOW_SANITY_KILLS.remove(player.getUuid());
                SHIELDS.remove(player.getUuid());
            }
        });
        ServerTickEvents.END_WORLD_TICK.register(BellRingerBuffs::tick);
    }

    static void startAura(ServerPlayerEntity caster) {
        AURAS.put(caster.getUuid(), new Aura(caster.getWorld().getTime() + 20, 10));
    }

    private static void tick(ServerWorld world) {
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) {
            return;
        }
        long now = world.getTime();
        for (ServerPlayerEntity ringer : world.getPlayers()) {
            Aura aura = AURAS.get(ringer.getUuid());
            if (!GameFunctions.isPlayerPlayingAndAlive(ringer) || !BellRingerRules.isBellRinger(game.getRole(ringer))) {
                AURAS.remove(ringer.getUuid());
                continue;
            }
            if (aura != null && now >= aura.next()) {
                drain(world, ringer.getPos(), 5, 0.05F, ringer, false);
                if (aura.remaining() == 1) AURAS.remove(ringer.getUuid());
                else AURAS.put(ringer.getUuid(), new Aura(now + 20, aura.remaining() - 1));
            }
            if (now % 5 == 0) {
                var low = new HashSet<UUID>();
                for (ServerPlayerEntity target : world.getPlayers()) {
                    if (target != ringer && GameFunctions.isPlayerPlayingAndAlive(target) && lowSanity(target)) {
                        low.add(target.getUuid());
                    }
                }
                BellEchoPlayerComponent.KEY.get(ringer).setLowSanityTargets(low);
            }
        }
    }

    static void drain(ServerWorld world, Vec3d center, double radius, float amount,
                      ServerPlayerEntity source, boolean notify) {
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player == source || !GameFunctions.isPlayerPlayingAndAlive(player)
                    || player.getPos().squaredDistanceTo(center) > radius * radius
                    || killerFaction(player, game) || !AbyssSuppression.hasRealSanity(player)
                    || source != null && !SparkFactionApi.canAffectPlayer(source, player, BellRingerRules.ECHO_SKILL_ID, game)) {
                continue;
            }
            PlayerMoodComponent mood = PlayerMoodComponent.KEY.get(player);
            mood.setMood(mood.getMood() - amount);
            if (notify) player.sendMessage(net.minecraft.text.Text.translatable("message.sparkdlc.placed_bell.heard"), true);
        }
    }

    static boolean killerFaction(ServerPlayerEntity player, GameWorldComponent game) {
        return FactionIds.KILLER.equals(SparkFactionApi.resolveEffectiveFaction(player, game));
    }

    public static boolean lowSanity(ServerPlayerEntity player) {
        return AbyssSuppression.hasRealSanity(player) && PlayerMoodComponent.KEY.get(player).getMood() < 0.5F;
    }

    public static void reward(ServerPlayerEntity player) {
        PlayerShopComponent.KEY.get(player).addToBalance(50);
        if (LOW_SANITY_KILLS.merge(player.getUuid(), 1, Integer::sum) == 2) {
            SHIELDS.add(player.getUuid());
        }
    }

    public static boolean absorbShield(ServerPlayerEntity victim, ServerPlayerEntity killer,
                                       net.minecraft.util.Identifier reason, boolean force) {
        if (force || !SHIELDS.contains(victim.getUuid())
                || !BellRingerRules.isBellRinger(GameWorldComponent.KEY.get(victim.getWorld()).getRole(victim))) {
            return false;
        }
        SHIELDS.remove(victim.getUuid());
        victim.getWorld().playSound(null, victim.getBlockPos(),
                dev.doctor4t.wathe.index.WatheSounds.ITEM_PSYCHO_ARMOUR,
                net.minecraft.sound.SoundCategory.PLAYERS, 1.0F, 1.0F);
        return !dev.caecorthus.sparkdlc.role.civilian.usec.UsecShieldPierce.tryPierce(victim, killer, reason);
    }
}

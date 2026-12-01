package dev.caecorthus.sparkdlc.role.killer.dream;

import com.mojang.authlib.GameProfile;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveCombat;
import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveRules;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerPsychoComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RoleBalanceSmokeGameTest implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void shieldedHitsAndDetectiveEligibility(TestContext test) {
        ServerWorld world = test.getWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        NbtCompound oldGame = new NbtCompound();
        game.writeToNbt(oldGame, world.getRegistryManager());
        List<ServerPlayerEntity> players = new ArrayList<>();
        BlockPos anchor = test.getAbsolutePos(new BlockPos(1, 12, 1));
        try {
            game.setGameStatus(GameWorldComponent.GameStatus.ACTIVE);
            var dream = add(world, game, players, WatheRoles.getRole(DreamRole.ID), anchor);
            var axeTarget = add(world, game, players, WatheRoles.CIVILIAN, anchor.east());
            var arrowTarget = add(world, game, players, WatheRoles.CIVILIAN, anchor.north());
            shield(axeTarget);
            shield(arrowTarget);

            test.assertTrue(DreamRole.axeHit(dream, axeTarget), "the first axe strike registers");
            test.assertFalse(game.isPlayerDead(axeTarget.getUuid()), "the first axe strike is nonlethal");
            DreamRole.axeHit(dream, axeTarget);
            test.assertFalse(game.isPlayerDead(axeTarget.getUuid()), "a shield blocks the second axe strike");
            DreamRole.axeHit(dream, axeTarget);
            test.assertFalse(game.isPlayerDead(axeTarget.getUuid()), "the blocked axe combo restarts at one");
            DreamRole.axeHit(dream, axeTarget);
            test.assertTrue(game.isPlayerDead(axeTarget.getUuid()), "the next axe strike commits the kill");

            DreamRole.arrowHit(dream, arrowTarget);
            test.assertFalse(game.isPlayerDead(arrowTarget.getUuid()), "the poison arrow respects the shield");
            test.assertTrue(dream.getItemCooldownManager().isCoolingDown(SparkDlcItems.dreamBow()),
                    "the bow cools down even when the hit is blocked");

            var detective = add(world, game, players, WatheRoles.getRole(DetectiveRules.DETECTIVE_ID), anchor.south());
            var recentKiller = add(world, game, players, WatheRoles.KILLER, anchor.west());
            var victim = add(world, game, players, WatheRoles.CIVILIAN, anchor.west(2));
            GameFunctions.killPlayer(victim, false, recentKiller, GameConstants.DeathReasons.KNIFE);
            DetectiveCombat.hit(detective, recentKiller);
            test.assertTrue(game.isPlayerDead(recentKiller.getUuid()), "a confirmed recent killer is an eligible target");
            test.assertFalse(game.isPlayerDead(detective.getUuid()), "a valid shot does not punish the detective");
            DetectiveCombat.hit(detective, arrowTarget);
            test.assertTrue(game.isPlayerDead(detective.getUuid()), "an invalid shot causes the detective's shame death");
            test.assertFalse(game.isPlayerDead(arrowTarget.getUuid()), "the invalid target is not killed");
        } finally {
            for (ServerPlayerEntity player : players) {
                world.removePlayer(player, Entity.RemovalReason.DISCARDED);
            }
            game.readFromNbt(oldGame, world.getRegistryManager());
        }
        test.complete();
    }

    private static ServerPlayerEntity add(ServerWorld world, GameWorldComponent game, List<ServerPlayerEntity> players,
                                          Role role, BlockPos position) {
        var player = FakePlayer.get(world, new GameProfile(UUID.randomUUID(), "balance-" + players.size()));
        players.add(player);
        player.setPosition(position.toCenterPos());
        player.changeGameMode(GameMode.SURVIVAL);
        world.onPlayerConnected(player);
        game.addRole(player, role);
        return player;
    }

    private static void shield(ServerPlayerEntity player) {
        var shield = PlayerPsychoComponent.KEY.get(player);
        shield.setPsychoTicks(100);
        shield.setArmour(1);
    }
}

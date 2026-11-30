package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import com.mojang.authlib.GameProfile;
import dev.caecorthus.sparkdlc.SparkDlcRoles;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheItems;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.agmas.noellesroles.ModEffects;
import org.agmas.noellesroles.professor.IronManPlayerComponent;

public final class DualFacedSettlementGameTest implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void finalKillStartsCurtainAndIgnoresOnlyExcludedSurvivors(TestContext test) {
        ServerWorld world = test.getWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        DualFacedRound round = DualFacedRound.KEY.get(world);
        NbtCompound oldGame = new NbtCompound();
        NbtCompound oldRound = new NbtCompound();
        game.writeToNbt(oldGame, world.getRegistryManager());
        round.writeToNbt(oldRound, world.getRegistryManager());
        List<FakePlayer> players = new ArrayList<>();
        try {
            game.setGameStatus(GameWorldComponent.GameStatus.ACTIVE);
            FakePlayer gun = add(world, players, "OathGun", DualFacedRoles.resolve(DualFacedRoles.GUN));
            FakePlayer blade = add(world, players, "OathBlade", DualFacedRoles.resolve(DualFacedRoles.BLADE));
            FakePlayer killer = add(world, players, "LastKiller", WatheRoles.KILLER);
            FakePlayer civilian = add(world, players, "Passenger", WatheRoles.CIVILIAN);
            add(world, players, "Stowaway", SparkDlcRoles.stowaway());
            add(world, players, "BlackRaven", SparkDlcRoles.blackRaven());
            round.reset(18);
            round.phase = DualFacedRound.Phase.OATH;
            round.gun = gun.getUuid();
            round.blade = blade.getUuid();
            round.kills = 3;

            GameFunctions.killPlayer(killer, false, gun, GameConstants.DeathReasons.GUN, true);
            test.assertEquals(DualFacedRound.Phase.CURTAIN, round.phase, "fourth kill beats killer elimination");
            test.assertEquals(4, round.kills, "a committed kill counts exactly once");
            test.assertTrue(blade.getInventory().contains(s -> s.isOf(WatheItems.REVOLVER)), "curtain gives blade the gun");
            test.assertEquals(1, gun.getStatusEffect(StatusEffects.SPEED).getAmplifier(), "curtain gives Speed II");
            test.assertTrue(round.gunShield && round.bladeShield, "each member has its own shield");
            var blocked = DualFacedService.checkWin(world, game, GameFunctions.WinStatus.PASSENGERS);
            test.assertEquals(GameFunctions.WinStatus.NONE, blocked.status(), "living passenger blocks the pair");
            GameFunctions.killPlayer(civilian, false, blade, GameConstants.DeathReasons.KNIFE, true);
            var won = DualFacedService.checkWin(world, game, GameFunctions.WinStatus.KILLERS);
            test.assertEquals(GameFunctions.WinStatus.NEUTRAL, won.status(), "excluded survivors may live");
            test.assertTrue(won.winner() == gun && won.coWinners().contains(blade), "both oath partners win");
        } finally {
            for (FakePlayer player : players) world.removePlayer(player, Entity.RemovalReason.DISCARDED);
            game.readFromNbt(oldGame, world.getRegistryManager());
            round.readFromNbt(oldRound, world.getRegistryManager());
        }
        test.complete();
    }

    private static FakePlayer add(ServerWorld world, List<FakePlayer> players, String name, Role role) {
        FakePlayer player = FakePlayer.get(world, new GameProfile(UUID.randomUUID(), name));
        world.onPlayerConnected(player);
        players.add(player);
        GameWorldComponent.KEY.get(world).addRole(player.getUuid(), role);
        return player;
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void outsiderKillThenPersonalRevengePromotesTheSurvivor(TestContext test) {
        ServerWorld world = test.getWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        DualFacedRound round = DualFacedRound.KEY.get(world);
        NbtCompound oldGame = new NbtCompound();
        NbtCompound oldRound = new NbtCompound();
        game.writeToNbt(oldGame, world.getRegistryManager());
        round.writeToNbt(oldRound, world.getRegistryManager());
        List<FakePlayer> players = new ArrayList<>();
        try {
            game.setGameStatus(GameWorldComponent.GameStatus.ACTIVE);
            round.reset(18);
            Role initial = DualFacedRoles.resolve(DualFacedRoles.INITIAL);
            FakePlayer survivor = add(world, players, "Survivor", initial);
            FakePlayer fallen = add(world, players, "Partner", initial);
            FakePlayer killer = add(world, players, "Nemesis", WatheRoles.KILLER);
            DualFacedPair.KEY.get(survivor).reset(fallen.getUuid());
            DualFacedPair.KEY.get(fallen).reset(survivor.getUuid());
            GameFunctions.killPlayer(fallen, false, killer, GameConstants.DeathReasons.KNIFE, true);
            test.assertTrue(DualFacedRoles.is(game.getRole(survivor), DualFacedRoles.AVENGER), "promotion before first tasks");
            test.assertEquals(killer.getUuid(), DualFacedService.revengeTarget(survivor), "actual killer remembered");
            GameFunctions.killPlayer(killer, false, survivor, GameConstants.DeathReasons.KNIFE, true);
            test.assertTrue(DualFacedRoles.is(game.getRole(survivor), DualFacedRoles.DANCER), "personal revenge promotes");
            test.assertTrue(IronManPlayerComponent.KEY.get(survivor).hasBuff(), "one iron-man shield");
            test.assertTrue(survivor.hasStatusEffect(ModEffects.WHISKEY_SHIELD), "one bartender shield");
        } finally {
            for (FakePlayer player : players) world.removePlayer(player, Entity.RemovalReason.DISCARDED);
            game.readFromNbt(oldGame, world.getRegistryManager());
            round.readFromNbt(oldRound, world.getRegistryManager());
        }
        test.complete();
    }

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void curtainAndHarvestUseOpeningRoster(TestContext test) {
        test.assertEquals(DualFacedRound.Phase.OATH, DualFacedRound.nextPhase(23, 3, true, true), "23 starts at four kills");
        test.assertEquals(DualFacedRound.Phase.CURTAIN, DualFacedRound.nextPhase(23, 4, true, false), "23 ends at four kills");
        test.assertEquals(DualFacedRound.Phase.HARVEST, DualFacedRound.nextPhase(24, 4, false, true), "24 requires five kills");
        test.assertEquals(DualFacedRound.Phase.CURTAIN, DualFacedRound.nextPhase(24, 5, false, true), "fifth beats harvest");
        test.complete();
    }
}

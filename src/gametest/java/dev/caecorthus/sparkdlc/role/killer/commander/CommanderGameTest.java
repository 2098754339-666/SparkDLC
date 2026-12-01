package dev.caecorthus.sparkdlc.role.killer.commander;

import com.mojang.authlib.GameProfile;
import dev.caecorthus.sparkdlc.economy.KillerTeamEconomyRules;
import dev.caecorthus.sparkdlc.economy.KillerTeamEconomyWorldComponent;
import dev.caecorthus.sparkdlc.trait.civilian.depression.DepressionFakeKillCooldowns;
import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerPsychoComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.util.KnifeStabPayload;
import dev.doctor4t.wathe.util.ShopEntry;
import dev.doctor4t.wathe.util.ShopUtils;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CommanderGameTest implements FabricGameTest {
    private record WeaponContext(MinecraftServer server, ServerPlayerEntity player,
                                 PacketSender responseSender) implements ServerPlayNetworking.Context {}

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void threatsRewardsAndLastKillerPsycho(TestContext test) throws ReflectiveOperationException {
        ServerWorld world = test.getWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        var wallet = KillerTeamEconomyWorldComponent.KEY.get(world);
        var savedGame = new NbtCompound();
        var savedWallet = new NbtCompound();
        game.writeToNbt(savedGame, world.getRegistryManager());
        wallet.writeToNbt(savedWallet, world.getRegistryManager());
        var clock = world.getServer().getSaveProperties().getMainWorldProperties();
        long start = world.getTime();
        List<ServerPlayerEntity> players = new ArrayList<>();
        Map<UUID, ServerPlayerEntity> online = playerMap(world);
        BlockPos anchor = test.getAbsolutePos(new BlockPos(1, 12, 1));
        try {
            game.setGameStatus(GameWorldComponent.GameStatus.ACTIVE);
            wallet.initializeRound(2);
            var commander = add(world, game, online, players, WatheRoles.getRole(CommanderRole.ID), anchor);
            var ally = add(world, game, online, players, WatheRoles.KILLER, anchor);
            var first = add(world, game, online, players, WatheRoles.CIVILIAN, anchor);
            var second = add(world, game, online, players, WatheRoles.CIVILIAN, anchor);
            var third = add(world, game, online, players, WatheRoles.CIVILIAN, anchor);
            var fourth = add(world, game, online, players, WatheRoles.CIVILIAN, anchor);
            var fifth = add(world, game, online, players, WatheRoles.CIVILIAN, anchor);
            var sixth = add(world, game, online, players, WatheRoles.CIVILIAN, anchor);

            var opening = ShopUtils.getShopEntriesForPlayer(commander);
            test.assertEquals(4, opening.size(), "Commander has four opening shop entries");
            test.assertEquals(200, find(opening, "revolver").price(), "opening revolver price");
            test.assertEquals(50, find(opening, "body_bag").price(), "opening body bag price");
            test.assertFalse(CommanderRole.mark(commander, first), "marks are locked at round start");
            clock.setTime(start + CommanderRole.OPENING_COOLDOWN - 1);
            test.assertFalse(CommanderRole.mark(commander, first), "marks stay locked until the full 50 seconds");
            clock.setTime(start + CommanderRole.OPENING_COOLDOWN);
            test.assertTrue(CommanderRole.mark(commander, first), "first mark");
            test.assertTrue(CommanderRole.mark(commander, second), "second mark");
            test.assertFalse(CommanderRole.mark(commander, first), "a repeated mark does not reorder targets");
            test.assertTrue(CommanderRole.mark(commander, third), "third mark replaces the oldest");
            kill(first, ally);
            int ordinaryTeamIncome = wallet.getBalance();
            test.assertTrue(ordinaryTeamIncome > 0 && ordinaryTeamIncome < 75,
                    "the evicted target yields only the normal kill share");
            test.assertFalse(CommanderRole.mark(commander, second), "the second mark is still present");

            var shield = PlayerPsychoComponent.KEY.get(third);
            shield.setPsychoTicks(100);
            shield.setArmour(1);
            kill(third, ally);
            test.assertFalse(game.isPlayerDead(third.getUuid()), "shield prevents real death");
            test.assertEquals(ordinaryTeamIncome, wallet.getBalance(), "the shielded hit yields no bounty");
            test.assertFalse(CommanderRole.mark(commander, third), "the shielded hit leaves the third mark intact");

            ExactItemCooldowns.setPastModifiers(ally, WatheItems.REVOLVER, 200);
            killWithWeapon(second, ally, WatheItems.KNIFE, 400, world);
            test.assertTrue(game.isPlayerDead(second.getUuid()), "marked player really dies");
            test.assertEquals(ordinaryTeamIncome, wallet.getBalance() - ordinaryTeamIncome - 75,
                    "two living killers produce a 75-coin team bounty in addition to the normal kill share");
            test.assertEquals(200, ExactItemCooldowns.remainingTicks(ally, WatheItems.KNIFE), "kill weapon is halved");
            test.assertEquals(200, ExactItemCooldowns.remainingTicks(ally, WatheItems.REVOLVER), "another weapon is untouched");
            test.assertFalse(CommanderRole.mark(commander, fourth), "a marked death starts the 30-second skill cooldown");

            wallet.clearRoundState();
            killWithWeapon(third, ally, WatheItems.KNIFE, 400, world);
            test.assertEquals(0, wallet.getBalance(), "a disabled wallet receives no bounty");
            test.assertEquals(200, ExactItemCooldowns.remainingTicks(ally, WatheItems.KNIFE), "cooldown reward still applies");

            ExactItemCooldowns.setPastModifiers(commander, WatheItems.REVOLVER, 400);
            int publicPsychoCount = game.getPsychosActive();
            test.assertFalse(PlayerShopComponent.usePsychoMode(commander), "psycho is locked with another killer alive");
            ally.changeGameMode(GameMode.SPECTATOR);
            CommanderRole.tick(world);
            test.assertFalse(CommanderRole.lastKillerUnlocked(commander),
                    "temporary spectator mode without a committed death does not unlock the kit");
            ally.changeGameMode(GameMode.SURVIVAL);
            kill(ally, fifth);
            test.assertTrue(CommanderRole.lastKillerUnlocked(commander), "the last killer immediately unlocks the kit");
            test.assertEquals(280, ExactItemCooldowns.remainingTicks(commander, WatheItems.REVOLVER),
                    "existing revolver cooldown is shortened by 30 percent");
            commander.getItemCooldownManager().set(WatheItems.REVOLVER, 400);
            test.assertEquals(280, ExactItemCooldowns.remainingTicks(commander, WatheItems.REVOLVER),
                    "new revolver cooldowns also get the 30 percent reduction");

            var unlocked = ShopUtils.getShopEntriesForPlayer(commander);
            test.assertEquals(opening.stream().map(ShopEntry::id).toList(),
                    unlocked.subList(0, opening.size()).stream().map(ShopEntry::id).toList(), "normal shop indices stay stable");
            test.assertEquals(6, unlocked.size(), "only grenade and psycho unlock");
            test.assertEquals(350, find(unlocked, "grenade").price(), "grenade keeps the native price");
            int psychoIndex = unlocked.indexOf(find(unlocked, "psycho_mode"));
            test.assertEquals(350, unlocked.get(psychoIndex).price(), "psycho keeps the native price");
            var shop = PlayerShopComponent.KEY.get(commander);
            shop.initializeShop(unlocked);
            shop.setBalance(1000);
            commander.getInventory().selectedSlot = 2;
            shop.tryBuy(psychoIndex);
            var psycho = PlayerPsychoComponent.KEY.get(commander);
            test.assertEquals(GameConstants.PSYCHO_TIMER, psycho.getPsychoTicks(), "native psycho duration");
            test.assertEquals(1, psycho.getArmour(), "native psycho shield");
            test.assertEquals(publicPsychoCount + 1, game.getPsychosActive(), "native public psycho music path");
            test.assertFalse(commander.getInventory().contains(WatheItems.BAT.getDefaultStack()), "no bat is granted");
            test.assertEquals(2, commander.getInventory().selectedSlot, "selected hotbar slot is preserved");
            commander.getInventory().setStack(0, WatheItems.BAT.getDefaultStack());
            psycho.clientTick();
            test.assertEquals(2, commander.getInventory().selectedSlot, "psycho client tick does not force the bat slot");
            test.assertEquals(100, ExactItemCooldowns.remainingTicks(commander, WatheItems.REVOLVER),
                    "starting psycho caps the running revolver cooldown at five seconds");

            clock.setTime(start + CommanderRole.OPENING_COOLDOWN + CommanderRole.THREAT_DEATH_COOLDOWN);
            test.assertTrue(CommanderRole.mark(commander, fourth), "skill reopens after 30 seconds");
            fourth.setPosition(commander.getPos().add(0, 0, 2));
            commander.setStackInHand(Hand.MAIN_HAND, WatheItems.KNIFE.getDefaultStack());
            var context = new WeaponContext(world.getServer(), commander, ServerPlayNetworking.getSender(commander));
            new KnifeStabPayload.Receiver().receive(new KnifeStabPayload(fourth.getId()), context);
            DepressionFakeKillCooldowns.flushAll(world.getServer());
            test.assertTrue(game.isPlayerDead(fourth.getUuid()), "the native knife stab commits a marked kill");
            test.assertEquals(50, ExactItemCooldowns.remainingTicks(commander, WatheItems.KNIFE),
                    "threat kill halves the five-second psycho knife cooldown to 2.5 seconds");
            commander.getItemCooldownManager().set(WatheItems.REVOLVER, 400);
            test.assertEquals(100, ExactItemCooldowns.remainingTicks(commander, WatheItems.REVOLVER),
                    "revolver cooldown is five seconds during psycho");
            psycho.stopPsycho();
            test.assertEquals(publicPsychoCount, game.getPsychosActive(), "public psycho counter is released");
            test.assertTrue(commander.getInventory().contains(WatheItems.BAT.getDefaultStack()), "a pre-existing bat survives");

            clock.setTime(world.getTime() + CommanderRole.THREAT_DEATH_COOLDOWN);
            test.assertTrue(CommanderRole.mark(commander, sixth), "a live mark remains before the Commander dies");
            kill(commander, fifth);
            var replacement = add(world, game, online, players, WatheRoles.KILLER, anchor);
            wallet.initializeRound(2);
            var replacementShop = PlayerShopComponent.KEY.get(replacement);
            int initialPersonalBalance = replacementShop.getBalance();
            killWithWeapon(sixth, replacement, WatheItems.KNIFE, 400, world);
            int normalShare = KillerTeamEconomyRules.contribution(
                    replacementShop.getBalance() - initialPersonalBalance, 2);
            test.assertEquals(normalShare, wallet.getBalance(), "Commander death immediately clears the remaining marks");
            test.assertEquals(400, ExactItemCooldowns.remainingTicks(replacement, WatheItems.KNIFE),
                    "cleared marks yield no cooldown reward");
        } finally {
            DepressionFakeKillCooldowns.flushAll(world.getServer());
            for (var player : players) {
                ResetPlayer.EVENT.invoker().onReset(player);
                online.remove(player.getUuid());
                world.removePlayer(player, Entity.RemovalReason.DISCARDED);
            }
            clock.setTime(start);
            wallet.readFromNbt(savedWallet, world.getRegistryManager());
            game.readFromNbt(savedGame, world.getRegistryManager());
        }
        test.complete();
    }

    private static ShopEntry find(List<ShopEntry> entries, String id) {
        return entries.stream().filter(entry -> entry.id().equals(id)).findFirst().orElseThrow();
    }

    private static void kill(ServerPlayerEntity victim, ServerPlayerEntity killer) {
        GameFunctions.killPlayer(victim, false, killer, GameConstants.DeathReasons.KNIFE);
    }

    private static void killWithWeapon(ServerPlayerEntity victim, ServerPlayerEntity killer, Item weapon, int ticks,
                                       ServerWorld world) {
        DepressionFakeKillCooldowns.withWeaponHint(weapon, () -> kill(victim, killer));
        killer.getItemCooldownManager().set(weapon, ticks);
        DepressionFakeKillCooldowns.flushAll(world.getServer());
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, ServerPlayerEntity> playerMap(ServerWorld world) throws ReflectiveOperationException {
        var field = PlayerManager.class.getDeclaredField("playerMap");
        field.setAccessible(true);
        return (Map<UUID, ServerPlayerEntity>) field.get(world.getServer().getPlayerManager());
    }

    private static ServerPlayerEntity add(ServerWorld world, GameWorldComponent game, Map<UUID, ServerPlayerEntity> online,
                                          List<ServerPlayerEntity> players, Role role, BlockPos anchor) {
        var player = FakePlayer.get(world, new GameProfile(UUID.randomUUID(), "commander-" + players.size()));
        player.setPosition(anchor.east(players.size()).toCenterPos());
        players.add(player);
        player.changeGameMode(GameMode.SURVIVAL);
        world.onPlayerConnected(player);
        online.put(player.getUuid(), player);
        game.addRole(player, role);
        return player;
    }
}

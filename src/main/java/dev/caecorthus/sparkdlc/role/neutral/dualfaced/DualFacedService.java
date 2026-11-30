package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.SparkDlcSounds;
import dev.caecorthus.sparkdlc.role.civilian.judge.JudgeKillAttribution;
import dev.caecorthus.sparkdlc.role.special.wraith.runtime.WraithRoleAnnouncementService;
import dev.caecorthus.sparkdlc.round.settlement.SettlementExclusions;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.event.CheckWinCondition;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.KillPlayer;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.index.WatheSounds;
import dev.doctor4t.wathe.record.GameRecordManager;
import dev.doctor4t.wathe.record.GameRecordTypes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.agmas.noellesroles.effect.WhiskeyShieldEffect;
import org.agmas.noellesroles.professor.IronManPlayerComponent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public final class DualFacedService {
    private static final Identifier OATH_DEATH = SparkDLC.id("shadow_oath_death");
    private static final Identifier ANGER_SPENT = SparkDLC.id("anger_spent");

    private DualFacedService() {}

    /** These two forced deaths also end a victim's temporary feign. / 影誓同归与愤怒平息也会终结受害者的假死。 */
    public static boolean isTerminalDeathReason(Identifier reason) {
        return OATH_DEATH.equals(reason) || ANGER_SPENT.equals(reason);
    }

    public static void register() {
        DualFacedWeapons.register();
        DualFacedDancer.register();
        SparkTraitsApi.registerTerminalDeathReason(OATH_DEATH);
        SparkTraitsApi.registerTerminalDeathReason(ANGER_SPENT);
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) ->
                DualFacedRound.KEY.get(world).reset(game.getAllPlayers().size()));
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            DualFacedRound round = DualFacedRound.KEY.get(world);
            if (world instanceof ServerWorld serverWorld) DualFacedMusic.stopPhase(serverWorld, round);
            round.reset(0);
        });
        KillPlayer.AFTER.register(DualFacedService::afterDeath);
        ServerTickEvents.END_WORLD_TICK.register(DualFacedMusic::tick);
    }

    public static @Nullable UUID partner(ServerPlayerEntity player) {
        return DualFacedPair.partner(player);
    }

    public static @Nullable UUID revengeTarget(ServerPlayerEntity player) {
        DualFacedRound round = DualFacedRound.KEY.get(player.getServerWorld());
        return player.getUuid().equals(round.avenger) ? round.revengeTarget : null;
    }

    public static void onTasksComplete(ServerPlayerEntity player) {
        give(player, DualFacedWeapons.undecidedKnife());
        DualFacedMusic.bell(player.getServerWorld());
    }

    public static void onOath(ServerPlayerEntity proposer, ServerPlayerEntity accepter) {
        ServerWorld world = proposer.getServerWorld();
        DualFacedRound round = DualFacedRound.KEY.get(world);
        if (round.phase != DualFacedRound.Phase.UNBOUND) return;
        round.gun = proposer.getUuid();
        round.blade = accepter.getUuid();
        round.phase = DualFacedRound.Phase.OATH;
        changeRole(proposer, DualFacedRoles.GUN);
        changeRole(accepter, DualFacedRoles.BLADE);
        give(proposer, DualFacedWeapons.oathGun());
        give(accepter, DualFacedWeapons.oathBlade());
    }

    private static void afterDeath(ServerPlayerEntity victim, @Nullable ServerPlayerEntity killer, Identifier reason) {
        ServerWorld world = victim.getServerWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) return;
        DualFacedRound round = DualFacedRound.KEY.get(world);
        UUID victimId = victim.getUuid();
        if (victimId.equals(round.dancer)) {
            DualFacedMusic.stopPhase(world, round);
            round.dancer = null;
        }
        if (DancerFeignService.isExecuting(victim)) return;
        if (round.isBound(victimId)) {
            ServerPlayerEntity other = living(world, victimId.equals(round.gun) ? round.blade : round.gun);
            DualFacedMusic.stopPhase(world, round);
            round.reset(round.entrants); // Clear first, before a second synchronous AFTER. / 先清状态，再触发同归死亡事件。
            if (other != null) GameFunctions.killPlayer(other, true, null, OATH_DEATH, true);
            return;
        }
        UUID responsible = JudgeKillAttribution.committedResponsible(victim);
        if (responsible == null && killer != null) responsible = killer.getUuid();
        if (round.isBound(responsible) && !victimId.equals(responsible)) round.kills++;
        if (victimId.equals(round.avenger)) {
            round.avenger = round.revengeTarget = null;
        } else if (victimId.equals(round.revengeTarget)) {
            ServerPlayerEntity avenger = living(world, round.avenger);
            round.avenger = round.revengeTarget = null;
            if (avenger != null) {
                if (avenger.getUuid().equals(responsible)) becomeDancer(avenger);
                else GameFunctions.killPlayer(avenger, true, null, ANGER_SPENT, true);
            }
        } else if (hasRole(game, victimId, DualFacedRoles.INITIAL) && responsible != null
                && !responsible.equals(victimId)) {
            ServerPlayerEntity survivor = living(world, partner(victim));
            if (survivor == null || !hasRole(game, survivor.getUuid(), DualFacedRoles.INITIAL)) return;
            if (survivor.getUuid().equals(responsible)) {
                becomeDancer(survivor);
            } else if (!hasRole(game, responsible, DualFacedRoles.INITIAL)) {
                round.avenger = survivor.getUuid();
                round.revengeTarget = responsible;
                changeRole(survivor, DualFacedRoles.AVENGER);
                give(survivor, DualFacedWeapons.revengeKnife());
                ServerPlayerEntity target = world.getServer().getPlayerManager().getPlayer(responsible);
                if (target != null) survivor.sendMessage(
                        Text.translatable("message.sparkdlc.dual_faced.revenge_target", target.getDisplayName()), false);
                if (game.isPlayerDead(responsible)) GameFunctions.killPlayer(survivor, true, null, ANGER_SPENT, true);
            }
        }
        if (round.phase == DualFacedRound.Phase.OATH) advancePhase(world, game, round);
    }

    static boolean hasRole(GameWorldComponent game, UUID player, Identifier id) {
        return DualFacedRoles.is(game.getRole(player), id);
    }

    private static @Nullable ServerPlayerEntity living(ServerWorld world, @Nullable UUID id) {
        if (id == null || !(world.getPlayerByUuid(id) instanceof ServerPlayerEntity player)) return null;
        return GameFunctions.isPlayerPlayingAndAlive(player) ? player : null;
    }

    private static void becomeDancer(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        DualFacedRound round = DualFacedRound.KEY.get(world);
        round.dancer = player.getUuid();
        round.entranceTime = world.getTime();
        changeRole(player, DualFacedRoles.DANCER);
        give(player, DualFacedWeapons.dancerGun());
        give(player, DualFacedWeapons.dancerBlade());
        give(player, WatheItems.CROWBAR.getDefaultStack());
        IronManPlayerComponent.KEY.get(player).applyBuff();
        WhiskeyShieldEffect.addShieldLayer(player, StatusEffectInstance.INFINITE);
        DualFacedMusic.bell(world);
        DualFacedDancer.enter(player);
    }

    private static void changeRole(ServerPlayerEntity player, Identifier id) {
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getServerWorld());
        clearSpecialWeapons(player);
        game.addRole(player, DualFacedRoles.resolve(id));
        game.sync();
        WraithRoleAnnouncementService.announceCurrentRole(player);
    }

    private static void clearSpecialWeapons(ServerPlayerEntity player) {
        player.getInventory().remove(DualFacedWeapons::isMarked, -1, player.getInventory());
    }

    private static void give(ServerPlayerEntity player, ItemStack stack) {
        player.getInventory().offerOrDrop(stack);
    }

    private static void advancePhase(ServerWorld world, GameWorldComponent game, DualFacedRound round) {
        ServerPlayerEntity gun = living(world, round.gun);
        ServerPlayerEntity blade = living(world, round.blade);
        if (gun == null || blade == null) return;
        boolean civiliansAlive = false, killersAlive = false;
        for (ServerPlayerEntity other : world.getPlayers()) {
            if (!GameFunctions.isPlayerPlayingAndAlive(other) || round.isBound(other.getUuid())
                    || SettlementExclusions.isExcluded(game, other.getUuid())) continue;
            Role role = game.getRole(other);
            civiliansAlive |= SparkTraitsApi.isEffectiveCivilian(role, other);
            killersAlive |= SparkTraitsApi.isEffectiveKiller(role, other);
        }
        round.phase = DualFacedRound.nextPhase(round.entrants, round.kills, civiliansAlive, killersAlive);
        if (round.phase == DualFacedRound.Phase.OATH) return;
        boolean curtain = round.phase == DualFacedRound.Phase.CURTAIN;
        if (curtain) {
            round.gunShield = round.bladeShield = true;
            give(gun, DualFacedWeapons.oathBlade());
            give(blade, DualFacedWeapons.oathGun());
        }
        for (ServerPlayerEntity member : List.of(gun, blade)) {
            if (!curtain) {
                member.getInventory().clear();
                member.currentScreenHandler.setCursorStack(ItemStack.EMPTY);
                member.playerScreenHandler.setCursorStack(ItemStack.EMPTY);
                var crafting = member.playerScreenHandler.getCraftingInput();
                crafting.clear();
                member.playerScreenHandler.onContentChanged(crafting);
                member.currentScreenHandler.sendContentUpdates();
                give(member, WatheItems.DERRINGER.getDefaultStack());
                give(member, WatheItems.KNIFE.getDefaultStack());
            }
            give(member, WatheItems.CROWBAR.getDefaultStack());
            member.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,
                    StatusEffectInstance.INFINITE, curtain ? 1 : 0));
        }
        Text phaseName = Text.translatable(curtain ? "message.sparkdlc.dual_faced.curtain" : "message.sparkdlc.dual_faced.harvest");
        for (ServerPlayerEntity player : world.getPlayers()) player.sendMessage(phaseName, true);
        DualFacedMusic.play(world, curtain ? SparkDlcSounds.DUAL_FACED_CURTAIN : SparkDlcSounds.DUAL_FACED_HARVEST);
    }

    /** Called before Wathe dispatches other winners. / 仅在本职业接管终局时覆盖上游结算。 */
    public static @Nullable CheckWinCondition.WinResult checkWin(ServerWorld world, GameWorldComponent game,
                                                                  GameFunctions.WinStatus status) {
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) return null;
        CheckWinCondition.WinResult dancer = DualFacedDancer.checkWin(world, game, status);
        if (dancer != null) return dancer;
        DualFacedRound round = DualFacedRound.KEY.get(world);
        if (round.phase == DualFacedRound.Phase.UNBOUND || status == GameFunctions.WinStatus.TIME) return null;
        if (round.phase == DualFacedRound.Phase.OATH) advancePhase(world, game, round);
        if (round.phase == DualFacedRound.Phase.OATH) return null;
        ServerPlayerEntity gun = living(world, round.gun);
        ServerPlayerEntity blade = living(world, round.blade);
        if (gun == null || blade == null) return null;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (GameFunctions.isPlayerPlayingAndAlive(player) && !round.isBound(player.getUuid())
                    && !SettlementExclusions.isExcluded(game, player.getUuid())) return CheckWinCondition.WinResult.block();
        }
        return CheckWinCondition.WinResult.neutralWin(gun, List.of(blade));
    }

    /** Wathe's armour gate already checked force and piercing. / 复用疯魔护盾的穿透判定，免于开启完整疯魔模式。 */
    public static boolean absorbCurtainHit(ServerPlayerEntity victim, @Nullable ServerPlayerEntity killer, Identifier reason) {
        DualFacedRound round = DualFacedRound.KEY.get(victim.getServerWorld());
        if (!round.consumeShield(victim.getUuid())) return false;
        victim.playSoundToPlayer(WatheSounds.ITEM_PSYCHO_ARMOUR, SoundCategory.MASTER, 5F, 1F);
        var event = GameRecordManager.event(GameRecordTypes.SHIELD_BLOCKED).actor(victim)
                .put("source", "wathe:psycho_mode").put("death_reason", reason.toString()).putInt("armour_remaining", 0);
        if (killer != null) event.target(killer);
        event.record();
        return true;
    }
}

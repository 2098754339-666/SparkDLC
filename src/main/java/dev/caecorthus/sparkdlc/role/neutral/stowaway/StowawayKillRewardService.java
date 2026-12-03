package dev.caecorthus.sparkdlc.role.neutral.stowaway;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.SparkDlcFactions;
import dev.caecorthus.sparkdlc.component.WitchPlayerComponent;
import dev.caecorthus.sparkdlc.faction.api.FactionIds;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.role.civilian.judge.JudgeKillAttribution;
import dev.caecorthus.sparkdlc.role.civilian.usec.UsecShieldPierce;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.index.WatheSounds;
import dev.doctor4t.wathe.record.GameRecordManager;
import dev.doctor4t.wathe.record.GameRecordTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/** Rewards the effective faction of the responsible killer after a camouflaged Stowaway's real death.
 * 变色偷渡客真正死亡后，按责任凶手的有效阵营发放奖励。 */
public final class StowawayKillRewardService {
    private static final int BONUS = 50;
    private static final Identifier SHIELD_SOURCE = SparkDLC.id("stowaway_earned_shield");

    private StowawayKillRewardService() {}

    public static void afterConfirmedDeath(ServerPlayerEntity victim, @Nullable ServerPlayerEntity killer,
            boolean wasCamouflaged) {
        GameWorldComponent game = GameWorldComponent.KEY.get(victim.getWorld());
        if (!game.isPlayerDead(victim.getUuid()) || SparkTraitsApi.isLastStandDeathIntercepted(victim)) return;
        StowawayPlayerComponent.KEY.get(victim).clear();
        if (!wasCamouflaged) return;
        var responsibleId = JudgeKillAttribution.committedResponsible(victim);
        ServerPlayerEntity responsible = responsibleId == null || killer != null && responsibleId.equals(killer.getUuid())
                ? killer : victim.getServerWorld().getServer().getPlayerManager().getPlayer(responsibleId);
        if (responsible == null || responsible == victim || responsible.getWorld() != victim.getWorld()) return;

        Identifier faction = SparkFactionApi.resolveEffectiveFaction(responsible, game);
        if (FactionIds.CIVILIAN.equals(faction)) {
            StowawayPlayerComponent.KEY.get(responsible).addShield();
            responsible.sendMessage(Text.translatable("message.sparkdlc.stowaway.bounty_shield"), true);
        } else if (SparkDlcFactions.WITCH.equals(faction)) {
            PlayerShopComponent.KEY.get(responsible).addToBalance(BONUS);
            WitchPlayerComponent.KEY.get(responsible).addMana(BONUS);
            responsible.sendMessage(Text.translatable("message.sparkdlc.stowaway.bounty_witch", BONUS, BONUS), true);
        } else if (FactionIds.KILLER.equals(faction) || SparkDlcFactions.JIAHAO.equals(faction)) {
            PlayerShopComponent.KEY.get(responsible).addToBalance(BONUS);
            responsible.sendMessage(Text.translatable("message.sparkdlc.stowaway.bounty_gold", BONUS), true);
        }
    }

    /** The earned shield uses Wathe's armour gate without starting psycho or changing the player's appearance.
     * 奖励护盾沿用疯魔护甲的结算点，不进入疯魔或改变外观。 */
    public static boolean absorbShield(ServerPlayerEntity victim, @Nullable ServerPlayerEntity killer, Identifier reason) {
        if (GameWorldComponent.KEY.get(victim.getWorld()).getGameStatus() != GameWorldComponent.GameStatus.ACTIVE) return false;
        var state = StowawayPlayerComponent.KEY.get(victim);
        if (!state.consumeShield()) return false;
        if (UsecShieldPierce.tryPierce(victim, killer, reason)) return false;
        victim.sendMessage(Text.translatable("message.sparkdlc.stowaway.shield_blocked", state.shieldLayers()), true);
        victim.playSoundToPlayer(WatheSounds.ITEM_PSYCHO_ARMOUR, SoundCategory.MASTER, 5.0F, 1.0F);
        var event = GameRecordManager.event(GameRecordTypes.SHIELD_BLOCKED)
                .actor(victim).put("source", SHIELD_SOURCE.toString()).put("death_reason", reason.toString())
                .putInt("armour_remaining", state.shieldLayers());
        if (killer != null) event.target(killer);
        event.record();
        return true;
    }
}

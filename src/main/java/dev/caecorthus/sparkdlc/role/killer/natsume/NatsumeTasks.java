package dev.caecorthus.sparkdlc.role.killer.natsume;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.role.FeigningVictims;
import dev.caecorthus.sparkdlc.role.witch.grandwitch.factor.WitchFactorService;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import dev.doctor4t.wathe.entity.PlayerBodyEntity;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheItems;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public final class NatsumeTasks {
    public static final Identifier MANIA_DEATH = SparkDLC.id("natsume_mania");
    private static final int WATCH = 1;
    private static final int KNIFE = 2;
    private static final int ALONE = 4;
    private static final int POISON = 8;

    private NatsumeTasks() {}

    public static boolean manic(PlayerEntity player) {
        return NatsumeComponent.KEY.get(player).isManic();
    }

    public static boolean suppressNormalTasks(PlayerEntity player) {
        return NatsumeService.isNatsume(player) || NatsumeComponent.KEY.get(player).purpleType() != null;
    }

    public static void onMoodChanged(PlayerEntity player, PlayerMoodComponent mood) {
        if (!(player instanceof ServerPlayerEntity server) || !NatsumeService.isNatsume(player)
                || !NatsumeService.active(server) || mood.getMood() >= 0 || manic(player)) return;
        NatsumeComponent.KEY.get(player).setMania(player.getWorld().getTime() + 400);
        WitchFactorService.grantSelfMade(server);
        WitchFactorService.exposeRoleColor(server);
        player.getItemCooldownManager().remove(WatheItems.KNIFE);
        server.sendMessage(Text.translatable("message.sparkdlc.natsume.mania"), true);
        // Never fall into the native -1 breakdown while the independent twenty-second timer is armed.
        // 独立的 20 秒计时启动后，避免再触发原生 -1 理智崩溃。
        if (mood.getMood() <= -1.0F) mood.setMood(-0.99F);
    }

    static void tick(ServerPlayerEntity player, NatsumeComponent state, long now) {
        PlayerMoodComponent mood = PlayerMoodComponent.KEY.get(player);
        if (state.maniaUntil > 0) {
            if (now >= state.maniaUntil) {
                GameFunctions.killPlayer(player, true, null, MANIA_DEATH, true);
            } else {
                player.getItemCooldownManager().remove(WatheItems.KNIFE);
            }
            return;
        }
        int pending = 4 - Integer.bitCount(state.taskMask);
        mood.setMood(mood.getMood() - pending * GameConstants.MOOD_DRAIN);
        if (manic(player)) return;
        watchCorpse(player, state);
        if ((state.taskMask & ALONE) == 0) {
            boolean surrounded = player.getServerWorld().getPlayers().stream().anyMatch(other -> other != player
                    && GameFunctions.isPlayerPlayingAndAlive(other) && player.squaredDistanceTo(other) <= 100);
            state.aloneTicks = surrounded ? 0 : state.aloneTicks + 1;
            if (state.aloneTicks >= 100) complete(player, state, ALONE);
        }
    }

    private static void watchCorpse(ServerPlayerEntity player, NatsumeComponent state) {
        if ((state.taskMask & WATCH) != 0) return;
        Vec3d eye = player.getEyePos();
        Vec3d ray = player.getRotationVec(1.0F).multiply(4.5);
        var hit = ProjectileUtil.raycast(player, eye, eye.add(ray),
                player.getBoundingBox().stretch(ray).expand(1),
                target -> target instanceof PlayerBodyEntity, 4.5 * 4.5);
        Entity target = hit == null ? null : hit.getEntity();
        if (!(target instanceof PlayerBodyEntity body) || !player.canSee(body) || !body.isAlive()
                || FeigningVictims.isFakeBody(body) || SparkTraitsApi.isFakeDeathBody(body)
                || !GameWorldComponent.KEY.get(player.getWorld()).isPlayerDead(body.getPlayerUuid())) {
            state.watchedCorpse = null;
            state.corpseTicks = 0;
            return;
        }
        if (!body.getUuid().equals(state.watchedCorpse)) {
            state.watchedCorpse = body.getUuid();
            state.corpseTicks = 0;
        }
        if (++state.corpseTicks >= 100) complete(player, state, WATCH);
    }

    static void knifeHit(ServerPlayerEntity player) {
        if (!NatsumeService.active(player) || !NatsumeService.isNatsume(player) || manic(player)) return;
        NatsumeComponent state = NatsumeComponent.KEY.get(player);
        if ((state.taskMask & KNIFE) != 0) return;
        if (++state.knifeHits >= 10) complete(player, state, KNIFE);
        else state.sync();
    }

    public static void poisoned(ServerPlayerEntity actor, Identifier item) {
        if (!Identifier.of("wathe", "poison_vial").equals(item) || !NatsumeService.active(actor)
                || !NatsumeService.isNatsume(actor) || manic(actor)) return;
        complete(actor, NatsumeComponent.KEY.get(actor), POISON);
    }

    private static void complete(ServerPlayerEntity player, NatsumeComponent state, int task) {
        if ((state.taskMask & task) != 0) return;
        PlayerMoodComponent mood = PlayerMoodComponent.KEY.get(player);
        mood.setMood(mood.getMood() + 0.5F);
        state.completeTask(task);
    }
}

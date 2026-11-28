package dev.caecorthus.sparkdlc.role.civilian.fruitvendor;

import dev.caecorthus.sparkdlc.SparkDlcEntities;
import dev.caecorthus.sparkdlc.role.special.wraith.WraithStateService;
import dev.caecorthus.sparkdlc.util.ServerDisconnectCleanup;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.game.GameFunctions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * The slip itself: one random direction, a solid shove, Slowness 255 for the whole duration so the player cannot steer,
 * and the shove decays a little every tick. It ends early when the player stops being a living participant (Wathe's
 * kill moves the victim to spectator, so that is how a death is seen), on a player reset, at either edge of a round and
 * on a disconnect; damage alone does not end it. An early end takes the slip's Slowness back.
 * 滑倒本身：一个随机方向、一记推力、整段期间施加缓慢 255 让玩家无法转向，推力每刻轻微衰减。玩家不再是存活参与者时提前结束
 * （Wathe 的击杀会把受害者切到旁观，死亡就是这样被察觉的），玩家重置、对局两端以及断线时同样提前结束；单纯受伤不会结束它。
 * 提前结束时会收回滑倒施加的缓慢。
 */
public final class BananaPeelService {

    /**
     * The shove still to apply and the server tick ({@code MinecraftServer.getTicks}) the slip ends on.
     * 尚待施加的推力，以及滑倒结束时的服务器刻。
     */
    private record Slip(Vec3d velocity, int untilTick) {
    }

    private static final Map<UUID, Slip> SLIPS = new HashMap<>();
    private static boolean registered;

    private BananaPeelService() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        ServerTickEvents.END_SERVER_TICK.register(BananaPeelService::tick);
        // Players are saved while the server stops: take the Slowness back first, then forget everything.
        // 停服时会保存玩家：先收回缓慢，再清空全部记录。
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                end(player);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SLIPS.clear());
        ResetPlayer.EVENT.register(BananaPeelService::end);
        // A leaver neither stays in the map nor keeps Slowness 255 in their saved data.
        // 离开的玩家既不会留在表里，也不会把缓慢 255 存进存档。
        ServerDisconnectCleanup.register((player, server) -> end(player));
        // Peels are world entities and slips are per-player state: both edges of a round sweep them, so nothing piles up
        // across matches and nothing outlives the round into the lobby.
        // 果皮是世界实体，滑倒是玩家状态：对局两端都会清理，既不会跨局堆积，也不会带进大厅。
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) -> {
            if (world instanceof ServerWorld serverWorld) {
                cleanupRound(serverWorld);
            }
        });
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            if (world instanceof ServerWorld serverWorld) {
                cleanupRound(serverWorld);
            }
        });
    }

    /**
     * Who a peel can slip, and who stays slipping: a living player of the running game (Wathe
     * {@code isPlayerPlayingAndAlive}), in survival or adventure, who is not an active Wraith. These are the Hunter
     * trap's gates plus Wathe's round gate, so a peel dropped outside a round slips nobody. Creative players,
     * spectators (the dead included), lobby players and active Wraiths walk over it untouched and unrevealed.
     * 果皮能滑倒谁、谁会继续滑：进行中对局里的存活玩家（Wathe {@code isPlayerPlayingAndAlive}），生存或冒险模式，且不是激活
     * 冤魂。即猎人捕兽夹的条件再加上 Wathe 的对局条件，因此在对局之外放下的果皮不会滑倒任何人。创造模式玩家、旁观者（含死者）、
     * 大厅玩家与激活冤魂从上面走过不受影响，也不会因此暴露。
     */
    public static boolean canSlip(ServerPlayerEntity player) {
        return GameFunctions.isPlayerPlayingAndAlive(player)
                && GameFunctions.isPlayerAliveAndSurvival(player)
                && !WraithStateService.isActive(player);
    }

    /**
     * Steps on a peel: returns false when this player is already slipping. The caller has checked {@link #canSlip}.
     * 踩到果皮：该玩家已在滑倒时返回 false。调用方已检查 {@link #canSlip}。
     */
    public static boolean slip(ServerPlayerEntity player, Random random) {
        if (SLIPS.containsKey(player.getUuid())) {
            return false;
        }
        int ticks = FruitVendorRules.SLIP_MIN_TICKS
                + random.nextInt((FruitVendorRules.SLIP_MAX_TICKS - FruitVendorRules.SLIP_MIN_TICKS) / 10 + 1) * 10;
        double angle = random.nextDouble() * Math.PI * 2.0D;
        Vec3d velocity = new Vec3d(Math.cos(angle) * FruitVendorRules.SLIP_SPEED, 0.0D,
                Math.sin(angle) * FruitVendorRules.SLIP_SPEED);
        // The end tick and the tick handler read the same clock, the server tick counter, which also is what the
        // Slowness counts down on. / 结束刻与逐刻处理读取同一个时钟（服务器刻计数），缓慢效果的倒计时也以它为准。
        SLIPS.put(player.getUuid(), new Slip(velocity, player.server.getTicks() + ticks));
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ticks,
                FruitVendorRules.SLIP_SLOWNESS_AMPLIFIER, true, false, false));
        player.setVelocity(velocity);
        player.velocityModified = true;
        player.sendMessage(Text.translatable("message.sparkdlc.fruit_vendor.slipped"), true);
        ServerWorld world = player.getServerWorld();
        world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_SLIME_BLOCK_BREAK, SoundCategory.PLAYERS,
                1.0F, 0.7F);
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.PLAYERS,
                0.8F, 1.4F);
        for (int i = 0; i < 12; i++) {
            double a = random.nextDouble() * Math.PI * 2.0D;
            double r = 0.2D + random.nextDouble() * 0.5D;
            world.spawnParticles(ParticleTypes.CRIT,
                    player.getX() + Math.cos(a) * r, player.getY() + 0.1D, player.getZ() + Math.sin(a) * r,
                    1, Math.cos(a) * 0.2D, 0.05D, Math.sin(a) * 0.2D, 0.0D);
        }
        return true;
    }

    private static void tick(MinecraftServer server) {
        if (SLIPS.isEmpty()) {
            return;
        }
        int now = server.getTicks();
        Iterator<Map.Entry<UUID, Slip>> iterator = SLIPS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Slip> entry = iterator.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            Slip next = player == null ? null : advance(player, entry.getValue(), now);
            if (next == null) {
                iterator.remove();
            } else {
                entry.setValue(next);
            }
        }
    }

    /**
     * One tick of one slip; null once it is over. Never touches {@link #SLIPS}, which the caller is iterating.
     * 单次滑倒的一刻；结束后返回 null。绝不改动调用方正在遍历的 {@link #SLIPS}。
     */
    @Nullable
    private static Slip advance(ServerPlayerEntity player, Slip slip, int now) {
        if (now >= slip.untilTick()) {
            // Ran its full length: the Slowness was given the same length and runs out by itself.
            // 滑满全程：缓慢的时长与之相同，会自行到期。
            return null;
        }
        if (!canSlip(player)) {
            // Killed (now a spectator), turned Wraith or out of the round: stop pushing and give the movement back.
            // 被击杀（已成旁观者）、化为冤魂或离开对局：停止推动并归还移动能力。
            removeSlipSlowness(player);
            return null;
        }
        if (now % 4 == 0) {
            player.getServerWorld().spawnParticles(ParticleTypes.CLOUD,
                    player.getX(), player.getY() + 0.05D, player.getZ(), 2, 0.15D, 0.0D, 0.15D, 0.01D);
        }
        if (slip.velocity().equals(Vec3d.ZERO)) {
            // The shove has died down: the player only stands there until the Slowness ends, and no velocity is sent.
            // 推力已经衰减完：玩家只是原地站到缓慢结束，不再下发速度。
            return slip;
        }
        // Keep pushing along the same direction and damp it slowly, so it reads as a slide rather than a launch.
        // 沿同一方向持续推动并缓慢衰减，看起来像打滑而不是被弹射。
        Vec3d next = slip.velocity().multiply(FruitVendorRules.SLIP_DAMPING);
        if (next.horizontalLengthSquared() < FruitVendorRules.SLIP_STOP_SPEED_SQUARED) {
            return new Slip(Vec3d.ZERO, slip.untilTick());
        }
        // Only a player on the ground is pushed. A velocity packet replaces all three axes on the client, and the
        // server does not know a player's real vertical speed, so pushing someone who slid off a ledge or jumped would
        // reset their fall every tick. The shove keeps decaying in the air and resumes, weaker, on landing.
        // 只推动站在地面上的玩家。速度包会覆盖客户端的全部三个轴，而服务端并不知道玩家真实的垂直速度，因此推动滑出边缘或
        // 起跳的玩家会每刻重置其下落。推力在空中继续衰减，落地后以更弱的力度接续。
        if (player.isOnGround()) {
            player.setVelocity(next.x, player.getVelocity().y, next.z);
            player.velocityModified = true;
        }
        return new Slip(next, slip.untilTick());
    }

    /** Ends this player's slip now, if any, and takes its Slowness back. / 立即结束该玩家的滑倒（如有），并收回其缓慢。 */
    private static void end(ServerPlayerEntity player) {
        if (SLIPS.remove(player.getUuid()) != null) {
            removeSlipSlowness(player);
        }
    }

    /**
     * Removes Slowness only when the running instance is at the slip's own level, so a weaker Slowness from another
     * source (a taser stun, a time theft, a fire poker hit) that is running instead is left alone. Vanilla removes the
     * whole instance, so a weaker Slowness the slip was still hiding underneath goes with it.
     * 仅当生效中的缓慢恰为滑倒自己的等级时才移除，因此此时生效的若是其他来源的较弱缓慢（电击、窃时、火钳命中）则不受影响。
     * 原版会移除整个效果实例，因此仍被滑倒压在下面的较弱缓慢也会一并消失。
     */
    private static void removeSlipSlowness(ServerPlayerEntity player) {
        StatusEffectInstance slowness = player.getStatusEffect(StatusEffects.SLOWNESS);
        if (slowness != null && slowness.getAmplifier() == FruitVendorRules.SLIP_SLOWNESS_AMPLIFIER) {
            player.removeStatusEffect(StatusEffects.SLOWNESS);
        }
    }

    private static void cleanupRound(ServerWorld world) {
        for (Entity peel : world.getEntitiesByType(SparkDlcEntities.bananaPeel(), entity -> true)) {
            peel.discard();
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            end(player);
        }
    }
}

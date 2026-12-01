package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.SparkDlcSounds;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;

final class DualFacedMusic {
    private DualFacedMusic() {}

    static void bell(ServerWorld world) {
        for (ServerPlayerEntity listener : world.getPlayers()) {
            listener.playSoundToPlayer(SparkDlcSounds.SAINT_BELL, SoundCategory.PLAYERS, 1F, 1F);
        }
    }

    static void play(ServerWorld world, SoundEvent music) {
        long seed = world.random.nextLong();
        for (ServerPlayerEntity listener : world.getPlayers()) play(listener, music, seed);
    }

    private static void play(ServerPlayerEntity listener, SoundEvent music, long seed) {
        listener.networkHandler.sendPacket(new PlaySoundFromEntityS2CPacket(
                Registries.SOUND_EVENT.getEntry(music), SoundCategory.MUSIC, listener, 1F, 1F, seed));
    }

    /** A rejoining player missed the start of the running tracks; they restart from the beginning for them alone.
     * 重新加入的玩家错过了正在播放的曲目开头，仅为其从头重播。 */
    static void resend(ServerPlayerEntity listener, DualFacedRound round) {
        long seed = listener.getServerWorld().random.nextLong();
        if (round.phase == DualFacedRound.Phase.CURTAIN) play(listener, SparkDlcSounds.DUAL_FACED_CURTAIN, seed);
        if (round.phase == DualFacedRound.Phase.HARVEST) play(listener, SparkDlcSounds.DUAL_FACED_HARVEST, seed);
        if (!round.dancers.isEmpty() && round.entranceTime < 0) play(listener, SparkDlcSounds.DUAL_FACED_DANCER, seed);
    }

    static void stop(ServerWorld world, SoundEvent music) {
        var stop = new StopSoundS2CPacket(music.getId(), SoundCategory.MUSIC);
        for (ServerPlayerEntity listener : world.getPlayers()) listener.networkHandler.sendPacket(stop);
    }

    static void tick(ServerWorld world) {
        DualFacedRound round = DualFacedRound.KEY.get(world);
        if (round.entranceTime < 0) return;
        long elapsed = world.getTime() - round.entranceTime;
        if (elapsed == 13 || elapsed == 26) bell(world);
        if (elapsed >= 40) {
            round.entranceTime = -1;
            play(world, SparkDlcSounds.DUAL_FACED_DANCER);
        }
    }

    static void stopOath(ServerWorld world, DualFacedRound round) {
        if (round.phase == DualFacedRound.Phase.CURTAIN) stop(world, SparkDlcSounds.DUAL_FACED_CURTAIN);
        if (round.phase == DualFacedRound.Phase.HARVEST) stop(world, SparkDlcSounds.DUAL_FACED_HARVEST);
    }

    static void stopDancer(ServerWorld world, DualFacedRound round) {
        stop(world, SparkDlcSounds.DUAL_FACED_DANCER);
        round.entranceTime = -1;
    }

    static void stopAll(ServerWorld world, DualFacedRound round) {
        stopOath(world, round);
        if (!round.dancers.isEmpty()) stopDancer(world, round);
        round.entranceTime = -1;
    }
}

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
        for (ServerPlayerEntity listener : world.getPlayers()) {
            listener.networkHandler.sendPacket(new PlaySoundFromEntityS2CPacket(
                    Registries.SOUND_EVENT.getEntry(music), SoundCategory.MUSIC, listener, 1F, 1F, seed));
        }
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

    static void stopPhase(ServerWorld world, DualFacedRound round) {
        if (round.phase == DualFacedRound.Phase.CURTAIN) stop(world, SparkDlcSounds.DUAL_FACED_CURTAIN);
        if (round.phase == DualFacedRound.Phase.HARVEST) stop(world, SparkDlcSounds.DUAL_FACED_HARVEST);
        if (round.dancer != null) stop(world, SparkDlcSounds.DUAL_FACED_DANCER);
        round.entranceTime = -1;
    }
}

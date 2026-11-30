package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.civilian.engineer.EngineerStunnedPlayerComponent;
import dev.doctor4t.wathe.api.event.CheckWinCondition;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.cca.GameRoundEndComponent;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheSounds;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class DualFacedDancer {
    private static final Set<ServerWorld> FINISHING = new HashSet<>();

    private DualFacedDancer() {}

    public static void register() {
        DancerFeignService.register();
    }

    public static void enter(ServerPlayerEntity dancer) {
        ServerWorld world = dancer.getServerWorld();
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (GameFunctions.isPlayerPlayingAndAlive(player)) {
                EngineerStunnedPlayerComponent.KEY.get(player).freeze(40);
            }
        }
    }

    /** A feigning victim is still a living round participant, including neutral roles.
     * 假死者和其他中立职业均计入存活参赛者。 */
    static boolean tryFinish(ServerPlayerEntity dancer) {
        ServerWorld world = dancer.getServerWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE || FINISHING.contains(world)
                || !DualFacedRoles.is(game.getRole(dancer), DualFacedRoles.DANCER)
                || game.isPlayerDead(dancer.getUuid()) || DancerFeignService.isFeigned(dancer)) {
            return false;
        }
        for (UUID id : game.getRoles().keySet()) {
            if (!id.equals(dancer.getUuid()) && game.hasAnyRole(id) && !game.isPlayerDead(id)
                    && world.getServer().getPlayerManager().getPlayer(id) != null
                    && !DancerFeignService.heldBy(id, dancer.getUuid())) {
                return false;
            }
        }
        FINISHING.add(world);
        try {
            DancerFeignService.executeVictims(dancer);
            world.playSound(null, dancer.getX(), dancer.getEyeY(), dancer.getZ(), WatheSounds.ITEM_REVOLVER_SHOOT,
                    SoundCategory.PLAYERS, 5.0F, 1.0F);
            DancerFeignService.execute(dancer, dancer, GameConstants.DeathReasons.GUN);
            // This winner is deliberately dead when Wathe writes the row. / 写入胜者行时，舞者已经自尽。
            GameEvents.ON_WIN_DETERMINED.invoker().onWinDetermined(world, game, GameFunctions.WinStatus.NEUTRAL, dancer);
            GameRoundEndComponent.KEY.get(world.getScoreboard()).setRoundEndData(world, dancer.getUuid());
            GameFunctions.stopGame(world);
            return true;
        } finally {
            FINISHING.remove(world);
        }
    }

    /** Runs before ordinary Wathe win selection. A timeout uses the normal result.
     * 先于常规胜负判定；时间耗尽沿用正常结算。 */
    public static @Nullable CheckWinCondition.WinResult checkWin(ServerWorld world, GameWorldComponent game,
                                                                 GameFunctions.WinStatus currentStatus) {
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE || currentStatus == GameFunctions.WinStatus.TIME) {
            return null;
        }
        boolean dancerAlive = false;
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (DualFacedRoles.is(game.getRole(player), DualFacedRoles.DANCER) && !game.isPlayerDead(player.getUuid())) {
                dancerAlive = true;
                if (tryFinish(player)) {
                    break;
                }
            }
        }
        return dancerAlive ? CheckWinCondition.WinResult.block() : null;
    }
}

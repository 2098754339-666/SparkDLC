package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedService;
import dev.doctor4t.wathe.api.event.CheckWinCondition;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.game.gamemode.MurderGameMode;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Resolve a live finale before the first-wins listeners. / 在原有胜利监听器决出赢家前处理本职业的终局。 */
@Mixin(value = MurderGameMode.class, remap = false)
public abstract class MurderGameModeDualFacedWinMixin {
    @WrapOperation(method = "tickServerGameLoop", at = @At(value = "INVOKE",
            target = "Ldev/doctor4t/wathe/api/event/CheckWinCondition;checkWin(Lnet/minecraft/server/world/ServerWorld;Ldev/doctor4t/wathe/cca/GameWorldComponent;Ldev/doctor4t/wathe/game/GameFunctions$WinStatus;)Ldev/doctor4t/wathe/api/event/CheckWinCondition$WinResult;"),
            require = 1, allow = 1)
    private static CheckWinCondition.WinResult sparkdlc$resolveFinale(CheckWinCondition event, ServerWorld world,
            GameWorldComponent game, GameFunctions.WinStatus status, Operation<CheckWinCondition.WinResult> original) {
        var result = DualFacedService.checkWin(world, game, status);
        return result != null ? result : original.call(event, world, game, status);
    }
}

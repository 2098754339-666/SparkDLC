package dev.caecorthus.sparkdlc.client.mixin.role.killer.natsume;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.caecorthus.sparkdlc.net.version.SparkDlcServerConnection;
import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeService;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.MapEnhancementsWorldComponent;
import dev.doctor4t.wathe.client.WatheClient;
import dev.doctor4t.wathe.config.datapack.MapEnhancementsConfiguration.CameraShakeConfig;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Cancels Wathe's (2 - mood) scale on train shake amplitude. / 抵消 Wathe 对列车晃动幅度的 (2 - 理智值) 倍率。 */
@Mixin(value = MapEnhancementsWorldComponent.class, remap = false)
public abstract class NatsumeCameraShakeMixin {
    @ModifyReturnValue(method = "getCameraShakeConfig", at = @At("RETURN"))
    private CameraShakeConfig sparkdlc$removeLowSanityShake(CameraShakeConfig config) {
        var player = MinecraftClient.getInstance().player;
        if (config == null || !config.enabled() || player == null || player.isSpectator()
                || WatheClient.moodComponent == null || !SparkDlcServerConnection.isConfirmedServer()
                || GameWorldComponent.KEY.get(player.getWorld()).getGameStatus() != GameWorldComponent.GameStatus.ACTIVE
                || !NatsumeService.isNatsume(player)) return config;
        float scale = 2F - WatheClient.moodComponent.getMood();
        return new CameraShakeConfig(true, config.amplitudeIndoor() / scale, config.amplitudeOutdoor() / scale,
                config.strengthIndoor(), config.strengthOutdoor());
    }
}

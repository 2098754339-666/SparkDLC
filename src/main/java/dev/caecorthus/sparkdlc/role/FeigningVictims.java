package dev.caecorthus.sparkdlc.role;

import dev.caecorthus.sparkdlc.role.killer.hiro.returning.HiroVictimFeignService;
import dev.caecorthus.sparkdlc.role.killer.hiro.returning.HiroFakeBodies;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DancerFeignService;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Shared action and spectator guards for living victims suspended by Hiro or the Lone Dancer.
 * 希罗和独舞者共用的受害者交互、旁观视角守卫。 */
public final class FeigningVictims {
    private FeigningVictims() {}

    public static boolean isFeigned(@Nullable PlayerEntity player) {
        return HiroVictimFeignService.isFeigned(player) || DancerFeignService.isFeigned(player);
    }

    public static boolean isFeigned(MinecraftServer server, @Nullable UUID id) {
        return HiroVictimFeignService.isFeigned(server, id) || DancerFeignService.isFeigned(id);
    }

    public static boolean vetoesCamera(ServerPlayerEntity player, @Nullable Entity camera) {
        return HiroVictimFeignService.vetoesCamera(player, camera) || DancerFeignService.vetoesCamera(player, camera);
    }

    public static boolean isFakeBody(@Nullable Entity body) {
        return HiroFakeBodies.isFake(body) || DancerFeignService.isFakeBody(body);
    }

    public static <T extends Entity> List<T> withoutFakeBodies(List<T> found) {
        List<T> kept = HiroFakeBodies.withoutFakes(found);
        if (kept == null || kept.stream().noneMatch(DancerFeignService::isFakeBody)) return kept;
        List<T> result = new ArrayList<>(kept);
        result.removeIf(DancerFeignService::isFakeBody);
        return result;
    }
}

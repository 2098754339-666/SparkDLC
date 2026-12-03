package dev.caecorthus.sparkdlc.role;

import dev.caecorthus.sparkdlc.role.killer.hiro.returning.HiroVictimFeignService;
import dev.caecorthus.sparkdlc.role.killer.hiro.returning.HiroFakeBodies;
import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DancerFeignService;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Shared action and spectator guards for living victims suspended by Hiro or the Lone Dancer.
 * 希罗和独舞者共用的受害者交互、旁观视角守卫。 */
public final class FeigningVictims {
    private FeigningVictims() {}

    /** Forced death reasons that end a feign instead of being refused by it; registered at start-up by the feature
     * that owns each reason. 能够终结假死、而不被假死拒绝的强制死亡原因；由各原因所属的功能在启动时登记。 */
    private static final Set<Identifier> FEIGN_PIERCING_REASONS = ConcurrentHashMap.newKeySet();

    /**
     * Lets a forced kill with {@code reason} end a Hiro or Lone Dancer feign. Only penalties that belong to the
     * feigned player's own story register here (the shadow oath's linked death, spent anger, the XiaKe's execution);
     * other forced terminal deaths, such as a Time Stealer curse or the Bell's toll, stay refused as before PR #21.
     * 允许以 {@code reason} 进行的强制击杀终结希罗或独舞者的假死。只有与被假死者自身相关的惩罚在此登记（影誓同归、愤怒平息、
     * 侠客处决）；其他强制终结死亡（如时间窃贼诅咒、钟声）仍与 PR #21 之前一样被拒绝。
     */
    public static void registerFeignPiercingReason(Identifier reason) {
        FEIGN_PIERCING_REASONS.add(reason);
    }

    /** Whether a kill ends a feign rather than being refused by it. / 该击杀是否终结假死，而非被假死拒绝。 */
    public static boolean piercesFeign(boolean force, @Nullable Identifier reason) {
        return force && reason != null && FEIGN_PIERCING_REASONS.contains(reason);
    }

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

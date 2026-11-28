package dev.caecorthus.sparkdlc.client.mixin.role.civilian.bear;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.client.role.civilian.bear.smoke.shaderpack.SmokeEntityOcclusion;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Client-only BEAR smoke outline veto ({@code SmokeEntityOcclusion}), with or without an Iris shader pack: an entity
 * behind smoke has no outline, decided on the CPU, so it holds even where the GPU outline mask silently fails (a
 * phone's GL translation layer, 2026-11-24). A whole-method wrap, so it encloses Wathe's instinct RETURN and every
 * other {@code hasOutline} injection (instinct, faction colours, vanilla glowing, corpses). It only vetoes, so its
 * nesting with the Blind gate (2000) and the Black Raven veto (1900) does not matter. Safe off the render thread
 * (Entity Culling's CullThread): it reads a published set only, which is empty without smoke.
 * 纯客户端的 BEAR 烟雾描边否决（{@code SmokeEntityOcclusion}），有无 Iris 光影包皆然：烟后面的实体没有描边，由 CPU 判定，
 * 因此即使 GPU 描边遮罩静默失效（手机的 GL 转译层，2026-11-24）也成立。整方法包装，因此包住 Wathe 的本能 RETURN 与
 * {@code hasOutline} 上的其他全部注入（本能、阵营颜色、原版发光、尸体）。它只会否决，因此与盲人门禁（2000）及黑羽鸦否决
 * （1900）的嵌套顺序无关。可在渲染线程之外安全调用（Entity Culling 的 CullThread）：只读取已发布的集合，没有烟时集合为空。
 */
@Mixin(value = MinecraftClient.class, priority = 1800)
public abstract class SmokeOutlineVetoMixin {
    @WrapMethod(method = "hasOutline")
    private boolean sparkdlc$vetoSmokeHiddenOutline(Entity entity, Operation<Boolean> original) {
        if (SmokeEntityOcclusion.hides(entity)) {
            return false;
        }
        return original.call(entity);
    }
}

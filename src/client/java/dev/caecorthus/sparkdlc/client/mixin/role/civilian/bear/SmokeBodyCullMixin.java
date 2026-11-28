package dev.caecorthus.sparkdlc.client.mixin.role.civilian.bear;

import dev.caecorthus.sparkdlc.client.role.civilian.bear.smoke.shaderpack.SmokeEntityOcclusion;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only BEAR smoke body culling ({@code SmokeEntityOcclusion#hidesBody}), only while the billboard fallback
 * runs: a living entity or corpse standing deep in smoke, as seen from the camera of the world render asking, is not
 * drawn (body, held items, armour, name tag, shadow), so a device whose smoke does not show still cannot see it. At
 * RETURN, and only when vanilla (and every HEAD hook, such as the Black Raven body hide) answered true, so vanilla's
 * distance and frustum culls run first. It only ever turns true into false. Without smoke or the fallback it returns
 * at once and nothing changes.
 * 纯客户端的 BEAR 烟雾身体剔除（{@code SmokeEntityOcclusion#hidesBody}），只在公告板兜底运行时生效：从发起询问的那次世界渲染的
 * 相机看深陷烟中的生物或尸体不绘制（身体、手持物、护甲、名牌、影子），因此烟显示不出来的设备也看不到它。在 RETURN 处，且只在
 * 原版（以及黑羽鸦本体隐藏等全部 HEAD 钩子）回答 true 时运行，使原版的距离与视锥剔除先行。它只会把 true 变成 false。没有烟或
 * 未处于兜底时立即返回，一切照旧。
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class SmokeBodyCullMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void sparkdlc$cullBodyDeepInSmoke(E entity, Frustum frustum, double x, double y,
                                                                   double z, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && SmokeEntityOcclusion.hidesBody(entity, x, y, z)) {
            cir.setReturnValue(false);
        }
    }
}

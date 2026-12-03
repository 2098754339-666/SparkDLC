package dev.caecorthus.sparkdlc.client.mixin.role.killer.blackraven;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.client.role.killer.blackraven.BlackRavenInstinctVeto;
import dev.caecorthus.sparkdlc.role.killer.blackraven.crow.BlackRavenCrowForm;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Final outline veto for a living Black Raven disguised as a civilian role (plan §3.2, narrowed by PR #21; rules in
 * {@link BlackRavenInstinctVeto}), like {@code WraithMinecraftClientMixin} but as a whole-method wrap, so it also
 * encloses Wathe's instinct RETURN and every other {@code hasOutline} injection: for a non-exempt viewer no instinct or
 * skill outline (instinct, always-on marks) is drawn on that Raven, while server GLOWING still shows; a Raven Form body
 * or crow gets no outline at all. An undisguised Raven is outlined normally. It only vetoes, so its nesting with the
 * role kits' wrappers does not matter; priority 1900 keeps it inside the Blind's priority-2000 gate, which stays this
 * mod's outermost {@code hasOutline} wrap.
 * 伪装成平民职业的存活黑羽鸦的最终描边否决（计划 §3.2，PR #21 收窄；规则见 {@link BlackRavenInstinctVeto}），与
 * {@code WraithMinecraftClientMixin} 相同但采用整方法包装，因此也包住 Wathe 的本能 RETURN 与其他在 {@code hasOutline} 上的
 * 全部注入：对非豁免观察者，不在该黑羽鸦身上绘制本能或技能描边（本能、常驻标记），但服务端发光仍然显示；化鸦本体与乌鸦
 * 完全不描边。未伪装的黑羽鸦照常描边。它只会否决，因此与职业套件包装的嵌套顺序无关；优先级 1900 使其位于盲人
 * 优先级 2000 的门禁之内，后者仍是本模组最外层的 {@code hasOutline} 包装。
 */
@Mixin(value = MinecraftClient.class, priority = 1900)
public abstract class BlackRavenOutlineVetoMixin {
    @WrapMethod(method = "hasOutline")
    private boolean sparkdlc$vetoBlackRavenOutline(Entity entity, Operation<Boolean> original) {
        if (BlackRavenInstinctVeto.hides(MinecraftClient.getInstance().player, entity)) {
            return !BlackRavenCrowForm.isBodyOrCrow(entity) && entity.isGlowing();
        }
        return original.call(entity);
    }
}

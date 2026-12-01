package dev.caecorthus.sparkdlc.client.mixin.role.killer.blackraven;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.caecorthus.sparkdlc.client.role.killer.blackraven.BlackRavenInstinctVeto;
import dev.doctor4t.wathe.client.WatheClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Outermost instinct veto for a living Black Raven disguised as a civilian role and for a Raven Form body or crow
 * (plan §3.2, narrowed by PR #21; rules in {@link BlackRavenInstinctVeto}), written like the Obscure/Fear/swallow
 * veto in {@code WatheClientFearInstinctMixin}.
 * MixinExtras applies {@code @WrapMethod} after every {@code @Inject} and {@code @ModifyReturnValue} on
 * {@code WatheClient}, so returning -1 without {@code original.call()} drops every event result (killer instinct
 * listeners, tablet suspects, Seeker and Emma marks), HEAD answer (the Conscience/Impostor traits, Fiend
 * Moment, Final Moment, Wraith) and RETURN fallback (Judge sentence, factor/Emma, Vendetta) and Wathe's own killer
 * default. It only vetoes, so its nesting with the other wrappers (Fear, USEC cloak, Control Expert, the role kits)
 * never matters for the answer; {@code BlackRavenOutlineVetoMixin} stays the final outline guarantee. A Magician
 * puppet copying the Raven re-asks this method for its stand-in, so it follows the same rule. {@code remap = false}: Wathe
 * is not a Minecraft class.
 * 对伪装成平民职业的存活黑羽鸦以及化鸦本体与乌鸦的最外层本能否决（计划 §3.2，PR #21 收窄；规则见
 * {@link BlackRavenInstinctVeto}），写法同
 * {@code WatheClientFearInstinctMixin} 的障眼/恐惧/吞噬否决。MixinExtras 在 {@code WatheClient} 上的全部 {@code @Inject} 与
 * {@code @ModifyReturnValue} 之后应用 {@code @WrapMethod}，因此不调用 {@code original.call()} 直接返回 -1 会丢弃所有事件结果
 * （杀手本能监听、平板嫌疑人、搜寻者与艾玛标记）、HEAD 结果（善良/内鬼词条、魔人时刻、终局时刻、冤魂）、
 * RETURN 兜底（法官判决、因子/艾玛、复仇）以及 Wathe 自身的杀手默认逻辑。它只会否决，因此与其他包装（恐惧、USEC 隐蔽、控场专家、
 * 职业套件）的嵌套顺序不影响结果；{@code BlackRavenOutlineVetoMixin} 仍是最终的描边保证。复制黑羽鸦的魔术师皮套会以
 * 替身重新调用本方法，因此遵循同一规则。{@code remap = false}：Wathe 不是原版类。
 */
@Mixin(value = WatheClient.class, remap = false, priority = 3000)
public abstract class BlackRavenInstinctVetoMixin {
    @WrapMethod(method = "getInstinctHighlight")
    private static int sparkdlc$vetoBlackRavenInstinct(Entity target, Operation<Integer> original) {
        if (BlackRavenInstinctVeto.hides(MinecraftClient.getInstance().player, target)) {
            return -1;
        }
        return original.call(target);
    }
}

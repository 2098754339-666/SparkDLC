package dev.caecorthus.sparkdlc.client.hud;

import dev.caecorthus.sparkdlc.client.SparkDLCClient;
import dev.caecorthus.sparkdlc.client.role.killer.natsume.NatsumeClientState;
import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeComponent;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * 夏目安安's readout, from her own synced component: a centred line (hypnosis ready with the ability key, or the cooldown
 * seconds, plus her charges out of 2) and her four special tasks on the left (purple pending, green with a check when
 * done, the knife count). Drawn by the {@code RoleHudDispatcher.renderNatsume} layer, which owns the confirmed-server
 * and liveness gates; hidden with F1 or a screen open.
 * 夏目安安的信息，读取她自身同步的组件：居中一行（催眠就绪及技能键，或冷却秒数，加上催眠次数 n/2），以及左侧四项特殊任务
 * （未完成为紫色，完成为绿色并带对勾，含持刀击打计数）。由 {@code RoleHudDispatcher.renderNatsume} 层绘制，已确认服务器与存活
 * 门槛由该层负责；按 F1 或打开界面时隐藏。
 */
public final class NatsumeHudRenderer {

    private NatsumeHudRenderer() {
    }

    public static void render(DrawContext context, ClientPlayerEntity player) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.options.hudHidden || client.currentScreen != null) {
            return;
        }
        if (!NatsumeClientState.isNatsume(GameWorldComponent.KEY.get(player.getWorld()).getRole(player))) {
            return;
        }
        NatsumeComponent component = NatsumeComponent.KEY.get(player);
        Text line = component.getCooldownSeconds() > 0
                ? Text.translatable("message.sparkdlc.natsume.cooldown",
                        component.getCooldownSeconds()).formatted(Formatting.GRAY)
                : Text.translatable("hud.sparkdlc.natsume.ready",
                        SparkDLCClient.abilityKeyText()).formatted(Formatting.LIGHT_PURPLE);
        line = line.copy().append(Text.literal("  ")).append(
                Text.translatable("hud.sparkdlc.natsume.charges", component.charges()).formatted(Formatting.LIGHT_PURPLE));
        String[] tasks = { "watch", "knife", "alone", "poison" };
        for (int index = 0; index < tasks.length; index++) {
            Text task = Text.translatable("hud.sparkdlc.natsume.task." + tasks[index], component.knifeHits());
            Formatting color = (component.taskMask() & (1 << index)) == 0 ? Formatting.LIGHT_PURPLE : Formatting.GREEN;
            String prefix = color == Formatting.GREEN ? "✓ " : "• ";
            context.drawTextWithShadow(client.textRenderer, Text.literal(prefix).append(task).formatted(color),
                    8, context.getScaledWindowHeight() - 104 + index * 11, 0xFFFFFF);
        }
        // Same slot as the other skill readouts: centred, just above the action bar.
        // 与其它技能提示同位置：居中，动作栏正上方。
        context.drawCenteredTextWithShadow(client.textRenderer, line,
                context.getScaledWindowWidth() / 2,
                context.getScaledWindowHeight() - 86, 0xFFFFFF);
    }
}

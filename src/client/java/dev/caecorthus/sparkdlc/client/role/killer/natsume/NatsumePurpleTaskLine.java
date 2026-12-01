package dev.caecorthus.sparkdlc.client.role.killer.natsume;

import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeComponent;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the light-purple line for 夏目安安's purple task in Wathe's top-left task list: the task name with the seconds
 * left on its deadline. Wathe renders that list only for the local player, and the purple task and its seconds come
 * from the owner-only {@code sparkdlc:natsume_anan_player} sync, so the client only restyles what the server assigned.
 * Called from the Bell Ringer's task-row mixin before the Echo line, so a purple task keeps this style.
 * 为 Wathe 左上角任务列表中夏目安安的紫色任务构造浅紫色文本行：任务名加期限剩余秒数。Wathe 只为本地玩家渲染该列表，
 * 紫色任务及其秒数来自仅拥有者同步的 {@code sparkdlc:natsume_anan_player}，因此客户端只重设服务端已分配任务的样式。
 * 由敲钟人的任务行 mixin 在回响文本之前调用，因此紫色任务保持此样式。
 */
public final class NatsumePurpleTaskLine {
    private NatsumePurpleTaskLine() {
    }

    /**
     * Returns the replacement text when {@code task} is the local player's purple task, else {@code null} (keep looking).
     * 当 {@code task} 是本地玩家的紫色任务时返回替换文本，否则返回 {@code null}（继续由其他样式处理）。
     */
    public static @Nullable Text resolve(@Nullable PlayerMoodComponent.TrainTask task) {
        ClientPlayerEntity viewer = MinecraftClient.getInstance().player;
        if (viewer == null || task == null) {
            return null;
        }
        NatsumeComponent hypnosis = NatsumeComponent.KEY.get(viewer);
        if (hypnosis.purpleType() != task.getType()) {
            return null;
        }
        return Text.translatable("hud.sparkdlc.natsume.purple_task", Text.translatable(task.getName()),
                hypnosis.getHypnosisSeconds()).formatted(Formatting.LIGHT_PURPLE);
    }
}

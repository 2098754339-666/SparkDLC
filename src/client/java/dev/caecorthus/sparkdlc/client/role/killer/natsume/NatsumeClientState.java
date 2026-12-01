package dev.caecorthus.sparkdlc.client.role.killer.natsume;

import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeRules;
import dev.doctor4t.wathe.api.Role;
import org.jetbrains.annotations.Nullable;

/**
 * 夏目安安 local client reads: the raw role check shared by her HUD, ability key and mood icon. Her own
 * {@code sparkdlc:natsume_anan_player} copy (synced to its owner only) is read directly where it is shown; the server
 * decides every task, deadline, lock and cooldown and the client never predicts them.
 * 夏目安安的本地客户端读取：她的 HUD、技能键与心情图标共用的真实职业判断。她自身的
 * {@code sparkdlc:natsume_anan_player} 副本（仅同步给拥有者）在显示处直接读取；任务、期限、锁与冷却都由服务端决定，
 * 客户端从不预测。
 */
public final class NatsumeClientState {
    private NatsumeClientState() {
    }

    /** Pure: whether a raw Wathe role is 夏目安安. / 纯函数：Wathe 真实职业是否为夏目安安。 */
    public static boolean isNatsume(@Nullable Role role) {
        return role != null && NatsumeRules.ROLE_ID.equals(role.identifier());
    }
}

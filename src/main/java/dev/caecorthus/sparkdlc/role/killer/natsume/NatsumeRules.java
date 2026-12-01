package dev.caecorthus.sparkdlc.role.killer.natsume;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.util.TickTime;
import dev.doctor4t.wathe.api.Role;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * 夏目安安 Natsume Anan — killer hypnotist (PR #194, reworked in PR #21). Her special tasks ({@link NatsumeTasks}) earn
 * hypnosis charges; the ability key opens a menu of every living participant, herself included, with no distance or
 * line-of-sight limit (owner design). Confirming spends a charge and hands the pick one of Wathe's four tasks as a
 * 20 s "purple" task in place of their own; missing the deadline locks their items for 15 s ({@link NatsumeService}).
 * There is no opening cooldown, and {@link #COOLDOWN_TICKS} (30 s) follows each landed hypnosis (owner decision).
 * 夏目安安——杀手阵营的催眠师（PR #194，PR #21 重做）。完成特殊任务（{@link NatsumeTasks}）获得催眠次数；技能键打开
 * 所有存活参与者（包括她自己）的菜单，没有距离与视线限制（所有者设计）。确认后消耗一次次数，把 Wathe 四种任务之一作为
 * 20 秒的“紫色”任务替换目标原有任务；超时未完成则物品冷却 15 秒（{@link NatsumeService}）。没有开局冷却，每次催眠
 * 成功后冷却 {@link #COOLDOWN_TICKS}（30 秒）（所有者决定）。
 */
public final class NatsumeRules {

    public static final Identifier ROLE_ID = SparkDLC.id("natsume_anan");

    /**
     * Stable id of the hypnosis skill: the id of its role-skill cooldown store and the
     * {@code canAffectPlayer} action id (Wraith, Vendetta and Rift occupant policies answer it).
     * 催眠技能的稳定 id：职业技能冷却存储的 id，同时也是 {@code canAffectPlayer} 的行为 id
     * （冤魂、复仇者与裂隙门内玩家策略据此作答）。
     */
    public static final Identifier HYPNOSIS_SKILL_ID = SparkDLC.id("natsume_hypnosis");

    /** Identity colour C5B4FF. 身份色 C5B4FF。 */
    public static final int COLOR = 0xC5B4FF;

    /**
     * Cooldown after each landed hypnosis: 30 s (owner decision). There is no opening cooldown: role assignment clears
     * the component, so she is ready at once. A refused target without real sanity or a Savior costs 5 s instead.
     * 每次催眠成功后的冷却：30 秒（所有者决定）。没有开局冷却：分配职业时组件被清空，因此立即就绪。目标没有真实理智或为
     * 救世主而被拒绝时，改为冷却 5 秒。
     */
    public static final int COOLDOWN_TICKS = 30 * TickTime.TICKS_PER_SECOND;

    private NatsumeRules() {
    }

    public static boolean isNatsume(@Nullable Role role) {
        return role != null && ROLE_ID.equals(role.identifier());
    }

    /**
     * Whether a menu request arriving at world tick {@code now} is answered: at most one roster scan and menu packet
     * per tick per caster, so a flood of requests cannot multiply them. A legitimate client sends one per key press.
     * {@code last} is the tick of the previous answered request, negative for none; a clock that went back never blocks.
     * 在世界刻 {@code now} 到达的菜单请求是否应答：每名施放者每刻至多一次名单扫描与菜单数据包，刷请求无法将其成倍放大。
     * 正常客户端每次按键只发一次。{@code last} 为上一次已应答请求所在的刻，负数表示没有；时钟倒退时绝不拦截。
     */
    static boolean menuRequestDue(long now, long last) {
        return last < 0 || now != last;
    }

    /** Whole seconds from {@code now} to {@code tick}, rounded up; 0 once reached. / 由 now 到 tick 的整秒（向上取整），到达后为 0。 */
    static int secondsLeft(long tick, long now) {
        return (int) Math.min(Integer.MAX_VALUE, TickTime.ceilSeconds(tick - now));
    }
}

package dev.caecorthus.sparkdlc.role.jiahao.insider;

import dev.caecorthus.sparkdlc.faction.api.ThirdFactionDrawContext;
import dev.caecorthus.sparkdlc.SparkDlcRoles;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;

/**
 * Maps the Team Jiahao seats to registered roles. The third-faction draw deals the result.
 * The same role-enabled settings apply to all three partner candidates.
 * 将嘉豪阵营的席位映射为已注册的职业，由第三方阵营抽取流程发放。
 * 三个同伴候选都遵循服务器的职业启用设置。
 */
public final class JiahaoThirdFactionLineup {
    private JiahaoThirdFactionLineup() {
    }

    public static List<Role> rolesToDeal(ThirdFactionDrawContext context) {
        return rolesFor(
                context.presentMembers(),
                context.remainingSlots(),
                context.gameComponent()::isRoleEnabled,
                registeredCorruptCop(WatheRoles.ROLES),
                SparkDlcRoles.insider(),
                SparkDlcRoles.sphinxHao(),
                SparkDlcRoles.sniper(),
                context.world().getRandom()::nextInt
        );
    }

    static List<Role> rolesFor(
            List<Role> presentMembers,
            int remainingSlots,
            Predicate<Role> enabled,
            @Nullable Role corruptCop,
            Role insider,
            Role sphinxHao,
            Role sniper,
            IntUnaryOperator randomIndex
    ) {
        int corruptCops = 0;
        int partners = 0;
        for (Role member : presentMembers) {
            if (InsiderParticipation.isCorruptCopRole(member)) {
                corruptCops++;
            } else if (InsiderParticipation.isPartnerRole(member) || InsiderParticipation.isSniperRole(member)) {
                partners++;
            }
        }
        List<Role> roles = new ArrayList<>();
        for (JiahaoThirdFactionLineupRules.Seat seat : JiahaoThirdFactionLineupRules.seats(
                corruptCops,
                partners,
                corruptCop != null && enabled.test(corruptCop),
                enabled.test(insider),
                enabled.test(sphinxHao),
                enabled.test(sniper),
                randomIndex,
                remainingSlots
        )) {
            roles.add(switch (seat) {
                case CORRUPT_COP -> corruptCop;
                case INSIDER -> insider;
                case SPHINX_HAO -> sphinxHao;
                case SNIPER -> sniper;
            });
        }
        return List.copyOf(roles);
    }

    /** NoellesRoles' Corrupt Cop by exact id; null only if it is not registered. / 按精确 id 查找黑警；仅在未注册时为 null。 */
    static @Nullable Role registeredCorruptCop(List<Role> registeredRoles) {
        for (Role role : registeredRoles) {
            if (InsiderParticipation.isCorruptCopRole(role)) {
                return role;
            }
        }
        return null;
    }
}

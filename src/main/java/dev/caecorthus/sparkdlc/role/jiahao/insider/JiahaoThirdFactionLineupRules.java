package dev.caecorthus.sparkdlc.role.jiahao.insider;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * Team Jiahao's round-start lineup: one Corrupt Cop and, when a second slot is free, one enabled partner
 * (Insider, Sphinx Hao or Sniper). Forced members count toward both seats and are kept.
 * 嘉豪阵营开局阵容：一名黑警，第二个名额空缺时从启用的内应、狮身豪、狙击手中等概率抽取一名同伴。
 * 强制指定的成员会保留，并占对应的名额。
 */
public final class JiahaoThirdFactionLineupRules {
    public static final int MAX_MEMBERS = 2;

    private JiahaoThirdFactionLineupRules() {
    }

    /**
     * Roles to deal, Corrupt Cop first. The random index is requested only for an empty partner seat with
     * multiple eligible candidates.
     * 按发放顺序返回职业，黑警在前。只有同伴席位空缺且有多个候选职业时才取随机下标。
     */
    public static List<Seat> seats(
            int corruptCopsPresent,
            int partnersPresent,
            boolean corruptCopAvailable,
            boolean insiderEnabled,
            boolean sphinxHaoEnabled,
            boolean sniperEnabled,
            IntUnaryOperator randomIndex,
            int remainingSlots
    ) {
        int room = Math.min(remainingSlots, MAX_MEMBERS - corruptCopsPresent - partnersPresent);
        if (room <= 0) {
            return List.of();
        }
        List<Seat> seats = new ArrayList<>(room);
        if (corruptCopsPresent == 0) {
            if (!corruptCopAvailable) {
                return List.of();
            }
            seats.add(Seat.CORRUPT_COP);
        }
        if (partnersPresent == 0 && seats.size() < room) {
            List<Seat> partners = new ArrayList<>(3);
            if (insiderEnabled) partners.add(Seat.INSIDER);
            if (sphinxHaoEnabled) partners.add(Seat.SPHINX_HAO);
            if (sniperEnabled) partners.add(Seat.SNIPER);
            if (!partners.isEmpty()) {
                int index = partners.size() == 1 ? 0 : randomIndex.applyAsInt(partners.size());
                seats.add(partners.get(index));
            }
        }
        return List.copyOf(seats);
    }

    public enum Seat {
        CORRUPT_COP,
        INSIDER,
        SPHINX_HAO,
        SNIPER
    }
}

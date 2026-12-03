package dev.caecorthus.sparkdlc.skill.api;

import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/** Shared check for selecting an individual player with a role skill. Ordinary hits and area effects use their own actions.
 * 主动选择单个玩家为职业技能目标时使用的通用检查。普通攻击和范围效果沿用各自的行为 ID。 */
public final class DirectSkillTargeting {
    private static final List<BiPredicate<PlayerEntity, PlayerEntity>> RULES = new ArrayList<>();

    private DirectSkillTargeting() {}

    public static void register(BiPredicate<PlayerEntity, PlayerEntity> rule) {
        RULES.add(rule);
    }

    public static boolean allows(PlayerEntity caster, PlayerEntity target) {
        if (caster == target) return true;
        return RULES.stream().allMatch(rule -> rule.test(caster, target));
    }

    public static boolean allows(ServerPlayerEntity caster, UUID targetId) {
        if (targetId == null) return true;
        PlayerEntity target = caster.getWorld().getPlayerByUuid(targetId);
        return target == null || allows(caster, target);
    }

    public static boolean canAffect(PlayerEntity caster, PlayerEntity target, Identifier action, GameWorldComponent game) {
        return allows(caster, target) && SparkFactionApi.canAffectPlayer(caster, target, action, game);
    }
}

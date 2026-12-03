package dev.caecorthus.sparkdlc.tablet;

import dev.doctor4t.wathe.cca.GameWorldComponent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Fixed aliases for channel members whose identity the viewer may not see. By default such a member is "???": left
 * out of the member list, sender-less in chat, nameless in the sabotage log. A role that wants its hidden members to
 * read as a role name instead (the Commander in the killer channel) registers an alias here during start-up; the
 * tablet then sends the alias's translation key in place of the name and never the member's UUID or account name.
 * Registration runs in common start-up on both sides, so the client knows every alias key and can tell an alias from
 * a real name ({@link #isAliasKey}).
 * 查看者无权得知身份的频道成员的固定别名。默认情况下这类成员显示为「???」：不出现在成员列表中，聊天行不带发送者，破坏日志中
 * 没有名字。希望其隐藏成员改为显示职业名的职业（杀手频道中的指挥官）在启动时于此注册别名；平板随后以别名的翻译键代替名字
 * 下发，绝不下发该成员的 UUID 或账号名。注册在双端的公共启动阶段执行，因此客户端知道所有别名键，能区分别名与真实名字
 * （{@link #isAliasKey}）。
 */
public final class TabletAnonymousAliases {
    /** Whether a hidden {@code member} of {@code channel} reads as this alias. / 频道中被隐藏的成员是否显示为此别名。 */
    @FunctionalInterface
    public interface Matcher {
        boolean matches(GameWorldComponent game, TabletChannel channel, UUID member);
    }

    private record Alias(String translationKey, Matcher matcher) {
    }

    private static final List<Alias> ALIASES = new CopyOnWriteArrayList<>();

    private TabletAnonymousAliases() {
    }

    /** Registers an alias; the first registered alias that matches wins. / 注册别名；先注册且匹配的别名优先。 */
    public static void register(String translationKey, Matcher matcher) {
        ALIASES.add(new Alias(Objects.requireNonNull(translationKey), Objects.requireNonNull(matcher)));
    }

    /**
     * The alias key a viewer sees for the hidden {@code member} of {@code channel}, or null for "???".
     * 查看者看到的频道中被隐藏成员的别名键；为 null 时显示「???」。
     */
    public static @Nullable String aliasFor(GameWorldComponent game, @Nullable TabletChannel channel,
                                            @Nullable UUID member) {
        if (channel == null || member == null) {
            return null;
        }
        for (Alias alias : ALIASES) {
            if (alias.matcher().matches(game, channel, member)) {
                return alias.translationKey();
            }
        }
        return null;
    }

    /** Whether {@code text} is a registered alias key rather than a player name. / 该文本是否为已注册的别名键而非玩家名。 */
    public static boolean isAliasKey(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        for (Alias alias : ALIASES) {
            if (alias.translationKey().equals(text)) {
                return true;
            }
        }
        return false;
    }
}

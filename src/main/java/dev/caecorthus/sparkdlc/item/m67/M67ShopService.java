package dev.caecorthus.sparkdlc.item.m67;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.caecorthus.sparkdlc.role.civilian.coroner.CoronerRules;
import dev.caecorthus.sparkdlc.role.civilian.coroner.CoronerService;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.util.ShopEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

public final class M67ShopService {
    public static final String ENTRY_ID = "sparkdlc_m67";

    /** Players whose shop never gets the M67 even beside a grenade row; see {@link #registerExclusion}.
     *  即使商店里有手雷条目也永不追加 M67 的玩家；见 {@link #registerExclusion}。 */
    private static final CopyOnWriteArrayList<Predicate<PlayerEntity>> EXCLUSIONS = new CopyOnWriteArrayList<>();

    private M67ShopService() {
    }

    /**
     * Registers a shop that keeps Wathe's grenade but never sells the M67 (a role whose kit unlocks the grenade alone).
     * The M67 is appended after every {@code BuildShopEntries} listener, so a role shop cannot remove it there; it
     * registers here instead. Asked on both sides, because purchases resolve by index; it must answer the same on
     * client and server. Registering the same instance twice has no extra effect; {@code exclusion} must not be null.
     * 登记一个保留 Wathe 手雷但永不出售 M67 的商店（套件只解锁手雷的职业）。M67 在所有 {@code BuildShopEntries} 监听器之后追加，
     * 职业商店无法在那里移除它，因此改为在此登记。两端都会询问它，因为购买按下标解析，客户端与服务端的回答必须一致。重复登记同一
     * 实例没有额外效果；{@code exclusion} 不可为空。
     */
    public static void registerExclusion(Predicate<PlayerEntity> exclusion) {
        EXCLUSIONS.addIfAbsent(Objects.requireNonNull(exclusion));
    }

    /** The completed shop is the permission boundary; never rebuild/query the shop here.
     *  最终商店列表是权限边界；此处绝不重建或再次查询商店。 */
    public static List<ShopEntry> appendToFinalEntries(PlayerEntity player, List<ShopEntry> entries) {
        for (Predicate<PlayerEntity> exclusion : EXCLUSIONS) {
            if (exclusion.test(player)) return entries;
        }
        boolean hasGrenade = false;
        for (ShopEntry entry : entries) {
            if (ENTRY_ID.equals(entry.id()) || entry.stack().isOf(SparkDlcItems.m67())) {
                return entries;
            }
            hasGrenade |= entry.stack().isOf(WatheItems.GRENADE);
        }
        if (!hasGrenade) {
            return entries;
        }

        // Builder has no name/description API; display components must not enter the purchased stack.
        // Builder 无名称/描述接口；展示组件不应进入实际购买的物品堆。
        ItemStack display = SparkDlcItems.m67().getDefaultStack();
        display.set(DataComponentTypes.ITEM_NAME, Text.translatable("shop.sparkdlc.m67"));
        display.set(DataComponentTypes.LORE, new LoreComponent(List.of(
                Text.translatable("shop.sparkdlc.m67.description")
                        .styled(style -> style.withColor(0x808080).withItalic(false)))));
        // Match M67 cooldown eligibility; stale disguises on other roles do not qualify.
        // 与 M67 冷却资格一致；其他职业残留的伪装不享受优惠。
        int price = CoronerRules.isBomber(GameWorldComponent.KEY.get(player.getWorld()).getRole(player))
                || (CoronerService.isActualCoroner(player) && CoronerService.hasBomberDisguise(player))
                ? 10 : 25;
        ShopEntry m67 = new ShopEntry.Builder(ENTRY_ID, display, price, ShopEntry.Type.WEAPON)
                .actualStack(SparkDlcItems.m67().getDefaultStack())
                .build();
        List<ShopEntry> result = new ArrayList<>(entries);
        result.add(SparkTraitsApi.discountShopEntryForCharisma(player, m67));
        return result;
    }
}

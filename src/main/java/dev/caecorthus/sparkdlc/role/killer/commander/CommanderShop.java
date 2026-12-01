package dev.caecorthus.sparkdlc.role.killer.commander;

import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import dev.doctor4t.wathe.api.event.BuildShopEntries;
import dev.doctor4t.wathe.cca.PlayerPsychoComponent;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.util.ShopEntry;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Set;

public final class CommanderShop {
    public static final int PSYCHO_WEAPON_COOLDOWN = 5 * 20;
    private static final Set<String> NORMAL_ENTRIES = Set.of("knife", "lockpick", "revolver", "body_bag");
    private static final Set<String> LAST_KILLER_ENTRIES = Set.of("grenade", "psycho_mode");

    private CommanderShop() {}

    static void register() {
        BuildShopEntries.EVENT.register((player, context) -> {
            if (!CommanderRole.isCommander(player)) return;
            boolean unlocked = CommanderRole.lastKillerUnlocked(player);
            var entries = context.getEntries();
            var unlockedEntries = unlocked ? entries.stream()
                    .filter(entry -> LAST_KILLER_ENTRIES.contains(entry.id())).toList() : java.util.List.<ShopEntry>of();
            entries.removeIf(entry -> !NORMAL_ENTRIES.contains(entry.id()));
            entries.replaceAll(entry -> switch (entry.id()) {
                case "revolver" -> withPrice(entry, 200);
                case "body_bag" -> withPrice(entry, 50);
                default -> entry;
            });
            if (entries.stream().noneMatch(entry -> "body_bag".equals(entry.id()))) {
                context.addEntry(new ShopEntry.Builder("body_bag", WatheItems.BODY_BAG.getDefaultStack(),
                        50, ShopEntry.Type.TOOL).build());
            }
            // Keep existing purchase indices stable when the last-killer entries appear.
            // 解锁最后杀手的商品时，保留原有商品购买索引。
            entries.addAll(unlockedEntries);
        });
    }

    private static ShopEntry withPrice(ShopEntry entry, int price) {
        return new ShopEntry.Builder(entry.id(), entry.displayStack(), price, entry.type())
                .actualStack(entry.getActualStack()).stock(entry.maxStock()).cooldown(entry.cooldownTicks())
                .initialCooldown(entry.initialCooldownTicks()).onBuy(entry::onBuy).build();
    }

    // Preserve exact locks and use Wathe's stock psycho timer and armour.
    // 精确写入的锁定时长保持原值；疯魔计时和护盾沿用 Wathe。
    public static int weaponCooldown(ServerPlayerEntity player, Item item, int ticks) {
        if (player == null || !CommanderRole.lastKillerUnlocked(player)
                || !CommanderRole.isCommander(player) || !CommanderRole.active(player) || ticks <= 0) return ticks;
        if (PlayerPsychoComponent.KEY.get(player).getPsychoTicks() > 0
                && (item == WatheItems.REVOLVER || item == WatheItems.KNIFE)) return PSYCHO_WEAPON_COOLDOWN;
        return item == WatheItems.REVOLVER ? ticks * 7 / 10 : ticks;
    }

    public static boolean mayStartPsycho(ServerPlayerEntity player) {
        return CommanderRole.lastKillerUnlocked(player) && CommanderRole.active(player)
                && PlayerPsychoComponent.KEY.get(player).getPsychoTicks() <= 0;
    }

    public static void capPsychoCooldowns(ServerPlayerEntity player) {
        for (Item item : new Item[] {WatheItems.REVOLVER, WatheItems.KNIFE}) {
            if (ExactItemCooldowns.remainingTicks(player, item) > PSYCHO_WEAPON_COOLDOWN) {
                ExactItemCooldowns.setPastModifiers(player, item, PSYCHO_WEAPON_COOLDOWN);
            }
        }
    }
}

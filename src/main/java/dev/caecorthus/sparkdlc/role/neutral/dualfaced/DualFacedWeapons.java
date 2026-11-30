package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.SparkDlcDataComponents;
import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.event.ShouldPunishGunShooter;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheDataComponentTypes;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.index.WatheSounds;
import dev.doctor4t.wathe.item.RevolverItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.IntConsumer;

/** The issued stacks keep Wathe's presentation and input path. / 发放的刀枪沿用 Wathe 的外观和操作。 */
public final class DualFacedWeapons {
    private enum Weapon {
        UNDECIDED("undecided", WatheItems.KNIFE, 3),
        REVENGE("revenge", WatheItems.KNIFE, 3),
        OATH_GUN("oath_gun", WatheItems.REVOLVER, 20),
        OATH_BLADE("oath_blade", WatheItems.KNIFE, 3),
        DANCER_GUN("dancer_gun", WatheItems.DERRINGER, 15),
        DANCER_BLADE("dancer_blade", WatheItems.KNIFE, 3);

        final String id;
        final Item item;
        final int range;

        Weapon(String id, Item item, int range) {
            this.id = id;
            this.item = item;
            this.range = range;
        }

        ItemStack stack() {
            ItemStack stack = item.getDefaultStack();
            stack.set(SparkDlcDataComponents.DUAL_FACED_WEAPON, id);
            return stack;
        }

        boolean matches(ItemStack stack) {
            return stack.isOf(item) && id.equals(stack.get(SparkDlcDataComponents.DUAL_FACED_WEAPON));
        }
    }

    private static final class Attack {
        final ServerPlayerEntity actor;
        final ItemStack stack;
        final Weapon weapon;
        final int targetId;
        boolean accepted;

        Attack(ServerPlayerEntity actor, ItemStack stack, Weapon weapon, int targetId) {
            this.actor = actor;
            this.stack = stack;
            this.weapon = weapon;
            this.targetId = targetId;
        }
    }

    private static final ThreadLocal<Attack> CURRENT = new ThreadLocal<>();

    private DualFacedWeapons() {}

    public static ItemStack undecidedKnife() { return Weapon.UNDECIDED.stack(); }
    public static ItemStack revengeKnife() { return Weapon.REVENGE.stack(); }
    public static ItemStack oathGun() { return Weapon.OATH_GUN.stack(); }
    public static ItemStack oathBlade() { return Weapon.OATH_BLADE.stack(); }
    public static ItemStack dancerGun() { return Weapon.DANCER_GUN.stack(); }
    public static ItemStack dancerBlade() { return Weapon.DANCER_BLADE.stack(); }

    public static boolean isMarked(ItemStack stack) {
        return stack.contains(SparkDlcDataComponents.DUAL_FACED_WEAPON);
    }

    /** Both vanilla use gates know which stack is being raised. Ordinary knives keep their own timer. /
     * 双端使用入口知道正在举起的物品堆；普通刀的原有计时保持独立。 */
    public static boolean readyDancerBlade(@Nullable PlayerEntity user, ItemStack stack) {
        return user != null && Weapon.DANCER_BLADE.matches(stack)
                && DualFacedRoles.is(GameWorldComponent.KEY.get(user.getWorld()).getRole(user), DualFacedRoles.DANCER);
    }

    public static boolean ignoresStabCooldown(ItemCooldownManager manager, Item item) {
        if (item != WatheItems.KNIFE) return false;
        Attack attack = CURRENT.get();
        return attack != null && attack.weapon == Weapon.DANCER_BLADE && attack.actor.getItemCooldownManager() == manager;
    }

    /** Range used by Wathe's client crosshair and by the server's validation. / 客户端准星与服务端共同使用的射程。 */
    public static double gunRange(ItemStack stack, double normal) {
        if (Weapon.OATH_GUN.matches(stack)) return Weapon.OATH_GUN.range;
        if (Weapon.DANCER_GUN.matches(stack)) return Weapon.DANCER_GUN.range;
        return normal;
    }

    public static void register() {
        ShouldPunishGunShooter.EVENT.register((actor, victim) -> {
            Attack attack = CURRENT.get();
            return attack != null && attack.actor == actor && attack.weapon == Weapon.OATH_GUN
                    ? ShouldPunishGunShooter.PunishResult.cancel() : null;
        });
    }

    /** Only an issued weapon gets a scoped attack. Invalid gun targets still consume a shot. /
     * 仅职业道具进入专用攻击作用域。枪未瞄准有效目标仍会消耗弹药和冷却。 */
    public static void receive(ServerPlayerEntity actor, int claimedId, boolean knife, IntConsumer nativeReceiver) {
        ItemStack held = actor.getMainHandStack();
        if (knife && !held.isOf(WatheItems.KNIFE)) held = actor.getOffHandStack();
        if (!isMarked(held)) {
            nativeReceiver.accept(claimedId);
            return;
        }
        Weapon weapon = null;
        for (Weapon candidate : Weapon.values()) {
            if (candidate.matches(held)) {
                weapon = candidate;
                break;
            }
        }
        if (weapon == null || (weapon.item == WatheItems.KNIFE) != knife
                || actor.isSpectator() || !GameFunctions.isPlayerPlayingAndAlive(actor)
                || weapon != Weapon.DANCER_BLADE && actor.getItemCooldownManager().isCoolingDown(weapon.item)) return;
        Role role = GameWorldComponent.KEY.get(actor.getWorld()).getRole(actor);
        boolean authorized = switch (weapon) {
            case UNDECIDED -> DualFacedRoles.is(role, DualFacedRoles.INITIAL);
            case REVENGE -> DualFacedRoles.is(role, DualFacedRoles.AVENGER);
            case OATH_GUN, OATH_BLADE -> DualFacedRoles.is(role, DualFacedRoles.GUN) || DualFacedRoles.is(role, DualFacedRoles.BLADE);
            case DANCER_GUN, DANCER_BLADE -> DualFacedRoles.is(role, DualFacedRoles.DANCER);
        };
        if (!authorized) return;

        int targetId = validatedTarget(actor, weapon, claimedId);
        if (knife && targetId < 0) return;
        Attack prior = CURRENT.get();
        Attack attack = new Attack(actor, held, weapon, targetId);
        CURRENT.set(attack);
        try {
            nativeReceiver.accept(targetId);
            if (attack.accepted) finishCooldown(attack);
        } finally {
            if (prior == null) CURRENT.remove();
            else CURRENT.set(prior);
        }
    }

    private static int validatedTarget(ServerPlayerEntity actor, Weapon weapon, int claimedId) {
        if (!(actor.getServerWorld().getEntityById(claimedId) instanceof ServerPlayerEntity target)
                || target == actor || target.isSpectator() || !GameFunctions.isPlayerPlayingAndAlive(target)) return -1;
        var ray = ProjectileUtil.getCollision(actor,
                entity -> entity instanceof PlayerEntity player && GameFunctions.isPlayerAliveAndSurvival(player),
                weapon.range);
        if (RevolverItem.resolveTargetFromHitResult(actor.getWorld(), ray) != claimedId) return -1;
        if (weapon == Weapon.UNDECIDED && (!target.getUuid().equals(DualFacedService.partner(actor))
                || !DualFacedRoles.is(GameWorldComponent.KEY.get(actor.getWorld()).getRole(target), DualFacedRoles.INITIAL))) return -1;
        if (weapon == Weapon.REVENGE && !target.getUuid().equals(DualFacedService.revengeTarget(actor))) return -1;
        return claimedId;
    }

    /** Called at native item-use recording, after validation and before shields or actual death. /
     * 原生使用记录入口位于校验之后、护盾和死亡之前，未击杀的命中在此仍有效。 */
    public static void accepted(ServerPlayerEntity actor) {
        Attack attack = CURRENT.get();
        if (attack == null || attack.actor != actor || attack.accepted) return;
        attack.accepted = true;
        if (attack.targetId < 0) return;
        switch (attack.weapon) {
            case DANCER_GUN -> {
                attack.stack.set(WatheDataComponentTypes.USED, false);
                actor.playSoundToPlayer(WatheSounds.ITEM_DERRINGER_RELOAD, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case OATH_GUN -> refreshCounterpart(actor, Weapon.OATH_BLADE);
            case OATH_BLADE -> refreshCounterpart(actor, Weapon.OATH_GUN);
            default -> {}
        }
    }

    private static void refreshCounterpart(ServerPlayerEntity actor, Weapon other) {
        refreshIfCarried(actor, other);
        UUID partnerId = DualFacedService.partner(actor);
        if (partnerId != null && actor.getServerWorld().getPlayerByUuid(partnerId) instanceof ServerPlayerEntity partner) {
            refreshIfCarried(partner, other);
        }
    }

    private static void refreshIfCarried(ServerPlayerEntity player, Weapon weapon) {
        if (player.getInventory().contains(weapon::matches)) player.getItemCooldownManager().remove(weapon.item);
    }

    private static void finishCooldown(Attack attack) {
        if ((attack.weapon == Weapon.OATH_GUN || attack.weapon == Weapon.OATH_BLADE)
                && attack.actor.getInventory().contains(attack.weapon::matches)) {
            ExactItemCooldowns.setPastModifiers(attack.actor, attack.weapon.item, 200);
        }
    }

    public static boolean dancerAttack(@Nullable ServerPlayerEntity actor, ServerPlayerEntity victim, Identifier reason) {
        Attack attack = CURRENT.get();
        return attack != null && attack.actor == actor && actor != victim && attack.targetId == victim.getId()
                && ((attack.weapon == Weapon.DANCER_GUN && GameConstants.DeathReasons.GUN.equals(reason))
                || (attack.weapon == Weapon.DANCER_BLADE && GameConstants.DeathReasons.KNIFE.equals(reason)));
    }
}

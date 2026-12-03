package dev.caecorthus.sparkdlc.role.civilian.xiake;

import dev.caecorthus.sparkdlc.role.FeigningVictims;
import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.cooldown.api.CooldownKind;
import dev.caecorthus.sparkdlc.cooldown.api.ForcedCooldowns;
import dev.caecorthus.sparkdlc.faction.api.FactionIds;
import dev.caecorthus.sparkdlc.faction.api.FactionRoleDefinition;
import dev.caecorthus.sparkdlc.faction.api.PoliceRoles;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.role.civilian.usec.UsecRifleFireService;
import dev.caecorthus.sparkdlc.trait.api.SparkTraitsApi;
import dev.caecorthus.sparkdlc.trait.api.TraitIds;
import dev.caecorthus.sparkdlc.util.ChargedMeleeFeedback;
import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import dev.caecorthus.sparkdlc.util.ServerDisconnectCleanup;
import dev.caecorthus.sparkdlc.util.ChargedMeleeKnockback;
import dev.doctor4t.wathe.api.Faction;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.KillPlayer;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameConstants;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.index.WatheItems;
import dev.doctor4t.wathe.index.WatheSounds;
import dev.doctor4t.wathe.record.GameRecordManager;
import dev.doctor4t.wathe.util.ShootMuzzleS2CPayload;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class XiaKe {
    public static final Identifier ID = SparkDLC.id("xia_ke");
    public static final Identifier BLADE = SparkDLC.id("blade_of_justice");
    public static final Identifier GUN = SparkDLC.id("gun_of_benevolence");
    public static final Identifier EXECUTION = SparkDLC.id("xia_ke_execution");
    private static final Map<UUID, Strike> STRIKES = new HashMap<>();
    private static Role role;

    private XiaKe() {}

    public static void registerRole() {
        role = SparkFactionApi.registerRole(FactionRoleDefinition.builder(ID, FactionIds.CIVILIAN)
                .color(0x398D79).nativeWatheFaction(Faction.CIVILIAN)
                .moodType(WatheRoles.VETERAN.getMoodType()).maxSprintTime(WatheRoles.VETERAN.getMaxSprintTime())
                .appearanceCondition(context -> false).build());
        PoliceRoles.register(ID);
    }

    public static boolean isRole(@Nullable Role current) {
        return current != null && ID.equals(current.identifier());
    }

    /** Replace at most one veteran seat. A lone seat is a coin flip; subsequent seats stay veteran. /
     * 仅替换一个老兵警位；只有一个名额时二选一，后续名额仍归老兵。 */
    public static Role chooseVeteranSeat(ServerWorld world, GameWorldComponent game, int players, int policeSeats) {
        if (players < 18 || !game.isRoleEnabled(role) || !game.getAllWithRole(role).isEmpty()) return WatheRoles.VETERAN;
        return policeSeats >= 6 || world.getRandom().nextBoolean() ? role : WatheRoles.VETERAN;
    }

    public static void registerGameplay() {
        SparkTraitsApi.registerTerminalDeathReasonAllowingLastEscape(EXECUTION);
        FeigningVictims.registerFeignPiercingReason(EXECUTION);
        XiaKeInquest.register();
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) -> {
            if (world instanceof ServerWorld server) {
                for (ServerPlayerEntity player : server.getPlayers()) {
                    if (isRole(game.getRole(player))) grantLoadout(player);
                }
            }
        });
        GameEvents.ON_FINISH_FINALIZE.register((world, game) ->
                world.getPlayers().forEach(player -> STRIKES.remove(player.getUuid())));
        ResetPlayer.EVENT.register(player -> STRIKES.remove(player.getUuid()));
        ServerDisconnectCleanup.register((player, server) -> STRIKES.remove(player.getUuid()));
        KillPlayer.AFTER.register((victim, killer, reason) -> {
            STRIKES.remove(victim.getUuid());
            GameWorldComponent game = GameWorldComponent.KEY.get(victim.getWorld());
            if (isRole(game.getRole(victim)) && game.isPlayerDead(victim.getUuid())
                    && !SparkTraitsApi.isLastStandDeathIntercepted(victim)) {
                victim.dropItem(WatheItems.REVOLVER.getDefaultStack(), true, false);
            }
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            ItemStack sword = player.getMainHandStack();
            GameWorldComponent game = GameWorldComponent.KEY.get(world);
            if (hand != Hand.MAIN_HAND || !(entity instanceof PlayerEntity)
                    || !sword.isOf(SparkDlcItems.bladeOfJustice()) || !game.isRunning()) return ActionResult.PASS;
            // The swing itself reads no role (items are never role-bound); strike's canAct keeps the server rules.
            // 挥击本身不读取职业（物品永不绑定职业）；服务端规则仍由 strike 的 canAct 判定。
            if (GameFunctions.isPlayerPlayingAndAlive(player)
                    && !player.getItemCooldownManager().isCoolingDown(sword.getItem())) {
                boolean charged = player.getAttackCooldownProgress(0.5F) >= 1.0F;
                player.resetLastAttackedTicks();
                if (charged && player instanceof ServerPlayerEntity attacker && entity instanceof ServerPlayerEntity target) {
                    strike(attacker, target, sword);
                }
            }
            return ActionResult.SUCCESS;
        });
    }

    static void grantLoadout(ServerPlayerEntity player) {
        player.getInventory().offerOrDrop(SparkDlcItems.bladeOfJustice().getDefaultStack());
        player.getInventory().offerOrDrop(SparkDlcItems.gunOfBenevolence().getDefaultStack());
        ExactItemCooldowns.setPastModifiers(player, SparkDlcItems.gunOfBenevolence(), 1200);
    }

    static boolean canAct(ServerPlayerEntity player, GameWorldComponent game) {
        return game.getGameStatus() == GameWorldComponent.GameStatus.ACTIVE && isRole(game.getRole(player))
                && GameFunctions.isPlayerPlayingAndAlive(player) && GameFunctions.isPlayerAliveAndSurvival(player)
                && !SparkTraitsApi.isLastStandPending(player);
    }

    static void strike(ServerPlayerEntity attacker, ServerPlayerEntity target, ItemStack sword) {
        GameWorldComponent game = GameWorldComponent.KEY.get(attacker.getWorld());
        if (!canAct(attacker, game) || attacker == target || !GameFunctions.isPlayerPlayingAndAlive(target)
                || !GameFunctions.isPlayerAliveAndSurvival(target)
                || !attacker.canInteractWithEntityIn(target.getBoundingBox(), 0)
                || !attacker.canSee(target)
                || attacker.getItemCooldownManager().isCoolingDown(sword.getItem())
                || !SparkFactionApi.canAffectPlayer(attacker, target, BLADE, game)
                || SparkTraitsApi.blocksWeaponAction(attacker, sword)) return;
        long now = attacker.getWorld().getTime();
        Strike previous = STRIKES.remove(attacker.getUuid());
        if (SparkTraitsApi.shouldCancelMeleeAttack(attacker, target, sword)) return;
        ChargedMeleeFeedback.play(attacker, target, true);
        GameRecordManager.recordItemUse(attacker, BLADE, target, null);
        ChargedMeleeKnockback.apply(attacker, target);
        if (previous == null || !previous.target().equals(target.getUuid()) || now > previous.until()) {
            STRIKES.put(attacker.getUuid(), new Strike(target.getUuid(), now + 100));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0));
            ForcedCooldowns.raiseAll(target, CooldownKind.ITEM, 40);
            return;
        }
        boolean innocent = FactionIds.CIVILIAN.equals(SparkFactionApi.resolveEffectiveFaction(target, game));
        boolean impostor = SparkTraitsApi.hasActiveTrait(attacker, TraitIds.IMPOSTOR);
        GameFunctions.killPlayer(target, true, attacker, BLADE);
        if (game.isPlayerDead(target.getUuid()) && !SparkTraitsApi.isLastStandDeathIntercepted(target)) {
            ExactItemCooldowns.setPastModifiers(attacker, sword.getItem(), 600);
            if (innocent && !impostor && GameFunctions.isPlayerPlayingAndAlive(attacker)) {
                GameFunctions.killPlayer(attacker, true, null, GameConstants.DeathReasons.SHOT_INNOCENT);
            }
        }
    }

    /**
     * 仁之枪: a non-lethal 30-block shot through at most three blocks, fired by this item's own use. It is deliberately
     * not in {@code wathe:guns}: Wathe's {@code wathe:gunshoot} receiver kills with any tagged item, and the tag's other
     * consumers would treat it as a real gun. The client gives it the gun pose itself ({@code XiaKeGunArmPoseMixin},
     * {@code XiaKeGunEquipMixin}).
     * 仁之枪：由本物品自身的使用发射、射程 30 格、至多穿透三格方块的非致命射击。刻意不放入 {@code wathe:guns}：Wathe 的
     * {@code wathe:gunshoot} 接收器会用任何带标签的物品直接击杀，标签的其他使用方也会把它当作真枪。持枪姿势由客户端自行提供
     * （{@code XiaKeGunArmPoseMixin}、{@code XiaKeGunEquipMixin}）。
     */
    public static final class BenevolenceGunItem extends Item {
        public BenevolenceGunItem(Settings settings) {
            super(settings);
        }

        @Override
        public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
            ItemStack stack = user.getStackInHand(hand);
            if (hand != Hand.MAIN_HAND) return TypedActionResult.pass(stack);
            if (user instanceof ServerPlayerEntity player && !fire(player, stack)) return TypedActionResult.fail(stack);
            return TypedActionResult.consume(stack);
        }
    }

    static boolean fire(ServerPlayerEntity shooter, ItemStack stack) {
        ServerWorld world = shooter.getServerWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        if (!canAct(shooter, game) || shooter.getItemCooldownManager().isCoolingDown(stack.getItem())
                || SparkTraitsApi.blocksWeaponAction(shooter, stack)) return false;
        int cooldown = SparkTraitsApi.hasActiveTrait(shooter, TraitIds.FAST_RELOAD) ? 140 : 200;
        ExactItemCooldowns.setPastModifiers(shooter, stack.getItem(), cooldown);
        world.playSound(null, shooter.getX(), shooter.getEyeY(), shooter.getZ(), WatheSounds.ITEM_REVOLVER_SHOOT,
                SoundCategory.PLAYERS, 5F, 1F);
        var muzzle = new ShootMuzzleS2CPayload(shooter.getUuidAsString());
        for (ServerPlayerEntity tracking : PlayerLookup.tracking(shooter)) {
            if (ServerPlayNetworking.canSend(tracking, ShootMuzzleS2CPayload.ID)) {
                ServerPlayNetworking.send(tracking, muzzle);
            }
        }
        if (ServerPlayNetworking.canSend(shooter, ShootMuzzleS2CPayload.ID)) {
            ServerPlayNetworking.send(shooter, muzzle);
        }
        if (ServerPlayNetworking.canSend(shooter, XiaKePackets.GunFired.ID)) {
            ServerPlayNetworking.send(shooter, new XiaKePackets.GunFired());
        }
        ServerPlayerEntity target = UsecRifleFireService.findPlayerAlongStraightShot(shooter, 30.0, 3);
        if (target != null && SparkFactionApi.canAffectPlayer(shooter, target, GUN, game)) {
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 100, 0));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 2));
            ForcedCooldowns.raiseAll(target, CooldownKind.ITEM, 100);
        }
        GameRecordManager.recordItemUse(shooter, GUN, target, null);
        return true;
    }

    private record Strike(UUID target, long until) {}
}

package dev.caecorthus.sparkdlc.mixin.role.civilian.judge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.caecorthus.sparkdlc.role.civilian.judge.PoliceSlotAssignmentService;
import dev.caecorthus.sparkdlc.role.civilian.xiake.XiaKe;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.ScoreboardRoleSelectorComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Preserve host slot/debt selection and force-role bypass; only replace random Vigilante variants.
 * 保留宿主警位／轮换选人与硬锁例外，只替换随机义警变体。 */
@Mixin(ScoreboardRoleSelectorComponent.class)
public abstract class PoliceSlotAssignmentMixin {
    @WrapOperation(method = "assignVigilantes", at = @At(value = "INVOKE",
            target = "Ldev/doctor4t/wathe/cca/GameWorldComponent;getRole(Lnet/minecraft/entity/player/PlayerEntity;)Ldev/doctor4t/wathe/api/Role;"))
    private Role sparkdlc$countForcedPoliceVariants(GameWorldComponent game, PlayerEntity player, Operation<Role> original) {
        Role role = original.call(game, player);
        // A forced Xia Ke holds a veteran seat, so Wathe counts it as one and adds no extra police seat.
        // 被强制指定的侠客占用一个老兵警位，因此 Wathe 将其计为老兵，不会额外增加警位。
        if (XiaKe.isRole(role)) return WatheRoles.VETERAN;
        return PoliceSlotAssignmentService.isVariant(role) ? WatheRoles.VIGILANTE : role;
    }

    @WrapOperation(method = "assignVigilantes", at = @At(value = "INVOKE",
            target = "Ldev/doctor4t/wathe/cca/GameWorldComponent;addRole(Lnet/minecraft/entity/player/PlayerEntity;Ldev/doctor4t/wathe/api/Role;)V"))
    private void sparkdlc$choosePoliceVariant(GameWorldComponent game, PlayerEntity player, Role role,
                                               Operation<Void> original,
                                               @Local(argsOnly = true) ServerWorld world,
                                               @Local(argsOnly = true) List<ServerPlayerEntity> players,
                                               @Local(argsOnly = true) int policeSeats) {
        Role selected = role;
        if (role == WatheRoles.VIGILANTE) {
            ScoreboardRoleSelectorComponent selector = (ScoreboardRoleSelectorComponent) (Object) this;
            selected = PoliceSlotAssignmentService.choose(selector.createSelectionContext(world, game, players));
        } else if (role == WatheRoles.VETERAN) {
            // A random veteran seat may become the round's one Xia Ke (XiaKe.chooseVeteranSeat).
            // 随机老兵警位可能改为本局唯一的侠客（XiaKe.chooseVeteranSeat）。
            selected = XiaKe.chooseVeteranSeat(world, game, players.size(), policeSeats);
        }
        original.call(game, player, selected);
    }

    @WrapOperation(method = "assignCivilians", at = @At(value = "INVOKE",
            target = "Ldev/doctor4t/wathe/cca/GameWorldComponent;isRoleEnabled(Ldev/doctor4t/wathe/api/Role;)Z"))
    private boolean sparkdlc$excludePoliceVariantsFromCivilianPool(GameWorldComponent game, Role role,
                                                                    Operation<Boolean> original) {
        return !PoliceSlotAssignmentService.isVariant(role) && original.call(game, role);
    }
}

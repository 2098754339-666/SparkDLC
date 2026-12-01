package dev.caecorthus.sparkdlc.trait.assignment;

import com.mojang.authlib.GameProfile;
import dev.caecorthus.sparkdlc.role.killer.natsume.NatsumeRules;
import dev.caecorthus.sparkdlc.trait.component.TraitWorldComponent;
import dev.caecorthus.sparkdlc.trait.killer.KillerTraits;
import dev.doctor4t.wathe.api.Role;
import dev.doctor4t.wathe.api.WatheRoles;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The role → trait hook ({@code SparkTraitsApi.registerRoleRequiredTrait}) as 夏目安安 uses it for Close Quarters: it
 * replaces a random trait when the slots are full, never removes an admin-locked trait (skips instead), skips when
 * the trait is disabled, and leaves other roles alone. The world's roles and trait switches are restored afterwards.
 * “职业 → 天赋”钩子（{@code SparkTraitsApi.registerRoleRequiredTrait}），以夏目安安的狭路相逢为例：槽位满时替换随机天赋，
 * 绝不移除管理员锁定的天赋（改为跳过），天赋被禁用时跳过，且不影响其他职业。结束后恢复世界的身份与天赋开关。
 */
public final class RoleRequiredTraitsGameTest implements FabricGameTest {
    private static final Identifier CQ = KillerTraits.CLOSE_QUARTERS;
    private static final List<Identifier> THREE = List.of(
            KillerTraits.BLOODTHIRSTY, KillerTraits.THE_SHOWMAN, KillerTraits.PLUNDERER);

    @GameTest(templateName = EMPTY_STRUCTURE)
    public void natsumeCloseQuartersRespectsLocksAndSwitch(TestContext test) {
        ServerWorld world = test.getWorld();
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        TraitWorldComponent traits = TraitWorldComponent.KEY.get(world);
        NbtCompound savedGame = new NbtCompound();
        game.writeToNbt(savedGame, world.getRegistryManager());
        boolean wasEnabled = traits.isTraitEnabled(CQ);
        try {
            Role natsume = WatheRoles.getRole(NatsumeRules.ROLE_ID);
            var fullRandom = new TraitAssignmentService.PlayerPlan(player(world, game, natsume), List.of(), THREE);
            var fullLocked = new TraitAssignmentService.PlayerPlan(player(world, game, natsume), THREE, List.of());
            var incompatibleLock = new TraitAssignmentService.PlayerPlan(
                    player(world, game, natsume), List.of(KillerTraits.SEASONED), List.of());
            var civilian = new TraitAssignmentService.PlayerPlan(
                    player(world, game, WatheRoles.CIVILIAN), List.of(), List.of());
            List<TraitAssignmentService.PlayerPlan> plans =
                    new ArrayList<>(List.of(fullRandom, fullLocked, incompatibleLock, civilian));

            traits.setTraitEnabled(CQ, true);
            TraitAssignmentService.forceRoleRequiredTraits(game, traits, plans);
            test.assertTrue(fullRandom.traits().contains(CQ), "full random slots: Close Quarters replaces one");
            test.assertEquals(3, fullRandom.traits().size(), "full random slots: still three traits");
            test.assertEquals(THREE, fullLocked.lockedTraits(), "locked traits are never removed");
            test.assertFalse(fullLocked.traits().contains(CQ), "no room beside locked traits: skipped");
            test.assertEquals(List.of(KillerTraits.SEASONED), incompatibleLock.traits(),
                    "a locked incompatible trait: skipped");
            test.assertTrue(civilian.traits().isEmpty(), "other roles are untouched");

            var disabled = new TraitAssignmentService.PlayerPlan(player(world, game, natsume), List.of(), List.of());
            traits.setTraitEnabled(CQ, false);
            TraitAssignmentService.forceRoleRequiredTraits(game, traits, List.of(disabled));
            test.assertTrue(disabled.traits().isEmpty(), "a disabled trait is not forced");
            test.complete();
        } finally {
            traits.setTraitEnabled(CQ, wasEnabled);
            game.readFromNbt(savedGame, world.getRegistryManager());
        }
    }

    private static FakePlayer player(ServerWorld world, GameWorldComponent game, Role role) {
        FakePlayer player = FakePlayer.get(world, new GameProfile(UUID.randomUUID(), "required-trait"));
        game.addRole(player, role);
        return player;
    }
}

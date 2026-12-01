package dev.caecorthus.sparkdlc.role.killer.natsume;

import com.mojang.authlib.GameProfile;
import dev.doctor4t.wathe.cca.PlayerMoodComponent;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;

import java.util.UUID;

/**
 * 夏目安安's saved purple task: written as Wathe's {@code PlayerMoodComponent.Task} constant name, read back from a name
 * or from the int ordinal earlier builds of the PR #21 rework wrote, and an unknown or out-of-range value reads as none.
 * A detached component instance is used, so nothing is synced and no live player state changes.
 * 夏目安安保存的紫色任务：写入 Wathe {@code PlayerMoodComponent.Task} 的常量名，可从常量名或 PR #21 重做早期版本写入的整数序号
 * 读回，未知或越界的值视为没有。使用独立的组件实例，因此不会同步，也不改变任何在线玩家状态。
 */
public final class NatsumeSavedDataGameTest implements FabricGameTest {
    @GameTest(templateName = EMPTY_STRUCTURE)
    public void purpleTaskSavesByName(TestContext test) {
        ServerWorld world = test.getWorld();
        FakePlayer player = FakePlayer.get(world, new GameProfile(UUID.randomUUID(), "natsume-saved-data"));
        var lookup = world.getRegistryManager();

        NbtCompound byName = new NbtCompound();
        byName.putString(NatsumeComponent.PURPLE_TASK, PlayerMoodComponent.Task.EAT.name());
        byName.putLong("PurpleUntil", 400L);
        NatsumeComponent component = new NatsumeComponent(player);
        component.readFromNbt(byName, lookup);
        test.assertEquals(PlayerMoodComponent.Task.EAT, component.purpleType(), "a saved name reads back");

        NbtCompound written = new NbtCompound();
        component.writeToNbt(written, lookup);
        test.assertTrue(written.contains(NatsumeComponent.PURPLE_TASK, NbtElement.STRING_TYPE),
                "the purple task is written as a string");
        test.assertEquals("EAT", written.getString(NatsumeComponent.PURPLE_TASK), "the purple task is written by name");

        NbtCompound byOrdinal = new NbtCompound();
        byOrdinal.putInt(NatsumeComponent.PURPLE_TASK, PlayerMoodComponent.Task.DRINK.ordinal());
        component.readFromNbt(byOrdinal, lookup);
        test.assertEquals(PlayerMoodComponent.Task.DRINK, component.purpleType(), "an int ordinal still reads");

        NbtCompound unknownName = new NbtCompound();
        unknownName.putString(NatsumeComponent.PURPLE_TASK, "NOT_A_TASK");
        component.readFromNbt(unknownName, lookup);
        test.assertTrue(component.purpleType() == null, "an unknown name reads as none");

        NbtCompound badOrdinal = new NbtCompound();
        badOrdinal.putInt(NatsumeComponent.PURPLE_TASK, PlayerMoodComponent.Task.values().length);
        component.readFromNbt(badOrdinal, lookup);
        test.assertTrue(component.purpleType() == null, "an out-of-range ordinal reads as none");

        component.readFromNbt(new NbtCompound(), lookup);
        test.assertTrue(component.purpleType() == null, "no key reads as none");
        NbtCompound empty = new NbtCompound();
        component.writeToNbt(empty, lookup);
        test.assertFalse(empty.contains(NatsumeComponent.PURPLE_TASK), "no purple task writes no key");
        test.complete();
    }
}

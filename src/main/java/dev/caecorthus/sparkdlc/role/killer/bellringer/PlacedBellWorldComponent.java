package dev.caecorthus.sparkdlc.role.killer.bellringer;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.Component;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The placed bells standing in one world, one per placer (the Bell Ringer who set it down). Saved with the world
 * (owner + position only, never synced), so a bell left standing by a crash or an unclean unload is still known on
 * the next server start and round start, where {@link PlacedBell} removes it if the block there is still a bell.
 * 本世界中放置的钟，每位放置者（放下它的敲钟人）各一口。随世界保存（只存放置者与位置，不同步给客户端），
 * 因此崩溃或非正常卸载后残留的钟，在下次启动服务器与下次开局时仍可知晓，由 {@link PlacedBell} 在该处方块仍是钟时移除。
 */
public final class PlacedBellWorldComponent implements Component {
    public static final ComponentKey<PlacedBellWorldComponent> KEY = ComponentRegistry.getOrCreate(
            SparkDLC.id("placed_bells"), PlacedBellWorldComponent.class
    );

    /** {@code nextPulse} is world time and is not saved: a reloaded bell is only ever cleaned up. / {@code nextPulse} 为世界时间且不保存：重新载入的钟只会被清理。 */
    record Bell(BlockPos pos, long nextPulse) {
    }

    private final Map<UUID, Bell> bells = new LinkedHashMap<>();

    public PlacedBellWorldComponent(World world) {
    }

    Map<UUID, Bell> bells() {
        return bells;
    }

    @Override
    public void readFromNbt(@NotNull NbtCompound tag, RegistryWrapper.WrapperLookup registryLookup) {
        bells.clear();
        NbtList list = tag.getList("bells", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            if (entry.containsUuid("owner")) {
                bells.put(entry.getUuid("owner"), new Bell(BlockPos.fromLong(entry.getLong("pos")), 0));
            }
        }
    }

    @Override
    public void writeToNbt(@NotNull NbtCompound tag, RegistryWrapper.WrapperLookup registryLookup) {
        NbtList list = new NbtList();
        bells.forEach((owner, bell) -> {
            NbtCompound entry = new NbtCompound();
            entry.putUuid("owner", owner);
            entry.putLong("pos", bell.pos().asLong());
            list.add(entry);
        });
        tag.put("bells", list);
    }
}

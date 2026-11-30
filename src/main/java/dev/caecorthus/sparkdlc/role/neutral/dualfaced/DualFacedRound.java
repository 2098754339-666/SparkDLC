package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.cca.api.v3.component.Component;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;

import java.util.UUID;

/** Server-only state of the single drawn pair. / 一局一对，复仇对象和共同击杀数据仅由服务端保存。 */
public final class DualFacedRound implements Component {
    public static final ComponentKey<DualFacedRound> KEY =
            ComponentRegistry.getOrCreate(SparkDLC.id("dual_faced_round"), DualFacedRound.class);

    enum Phase { UNBOUND, OATH, CURTAIN, HARVEST }

    int entrants;
    int kills;
    Phase phase = Phase.UNBOUND;
    UUID gun, blade, avenger, revengeTarget, dancer;
    boolean gunShield, bladeShield;
    long entranceTime = -1;

    public DualFacedRound(World world) {}

    void reset(int size) {
        entrants = size;
        kills = 0;
        phase = Phase.UNBOUND;
        gun = blade = avenger = revengeTarget = dancer = null;
        gunShield = bladeShield = false;
        entranceTime = -1;
    }

    boolean isBound(@Nullable UUID id) {
        return id != null && (id.equals(gun) || id.equals(blade));
    }

    static Phase nextPhase(int entrants, int kills, boolean civiliansAlive, boolean killersAlive) {
        if (kills >= entrants / 6 + 1) return Phase.CURTAIN;
        return civiliansAlive && killersAlive ? Phase.OATH : Phase.HARVEST;
    }

    boolean consumeShield(UUID id) {
        if (phase != Phase.CURTAIN) return false;
        if (id.equals(gun) && gunShield) {
            gunShield = false;
            return true;
        }
        if (id.equals(blade) && bladeShield) {
            bladeShield = false;
            return true;
        }
        return false;
    }

    @Override
    public void writeToNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        tag.putInt("Entrants", entrants);
        tag.putInt("Kills", kills);
        tag.putString("Phase", phase.name());
        put(tag, "Gun", gun);
        put(tag, "Blade", blade);
        put(tag, "Avenger", avenger);
        put(tag, "Target", revengeTarget);
        put(tag, "Dancer", dancer);
        tag.putBoolean("GunShield", gunShield);
        tag.putBoolean("BladeShield", bladeShield);
        tag.putLong("EntranceTime", entranceTime);
    }

    @Override
    public void readFromNbt(NbtCompound tag, RegistryWrapper.WrapperLookup registries) {
        reset(tag.getInt("Entrants"));
        kills = tag.getInt("Kills");
        for (Phase value : Phase.values()) {
            if (value.name().equals(tag.getString("Phase"))) phase = value;
        }
        gun = uuid(tag, "Gun");
        blade = uuid(tag, "Blade");
        avenger = uuid(tag, "Avenger");
        revengeTarget = uuid(tag, "Target");
        dancer = uuid(tag, "Dancer");
        gunShield = tag.getBoolean("GunShield");
        bladeShield = tag.getBoolean("BladeShield");
        if (tag.contains("EntranceTime")) entranceTime = tag.getLong("EntranceTime");
    }

    private static void put(NbtCompound tag, String key, @Nullable UUID id) {
        if (id != null) tag.putUuid(key, id);
    }

    private static @Nullable UUID uuid(NbtCompound tag, String key) {
        return tag.containsUuid(key) ? tag.getUuid(key) : null;
    }
}

package dev.caecorthus.sparkdlc.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.cca.api.v3.component.Component;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-only round state. Forced roles can draw more than one pair: only one oath (and so one curtain or harvest)
 * runs at a time, while every avenger keeps its own target and every Lone Dancer is tracked.
 * 仅服务端保存的本局状态。强制分配可能产生多组搭档：同一时间只进行一组影誓（因而只有一个谢幕或收割），
 * 而每名复仇者各自记录复仇对象，所有独舞者都被追踪。 */
public final class DualFacedRound implements Component {
    public static final ComponentKey<DualFacedRound> KEY =
            ComponentRegistry.getOrCreate(SparkDLC.id("dual_faced_round"), DualFacedRound.class);

    enum Phase { UNBOUND, OATH, CURTAIN, HARVEST }

    int entrants;
    int kills;
    Phase phase = Phase.UNBOUND;
    UUID gun, blade;
    /** Avenger to revenge target. / 复仇者 → 复仇对象。 */
    final Map<UUID, UUID> avengers = new LinkedHashMap<>();
    final Set<UUID> dancers = new LinkedHashSet<>();
    /** Linked deaths owed by players who were offline when they fell due; never saved, applied on rejoin.
     * 应死时离线的玩家所欠的连带死亡；不写入存档，重新加入时执行。 */
    final Map<UUID, Identifier> pendingDeaths = new HashMap<>();
    boolean gunShield, bladeShield;
    long entranceTime = -1;

    public DualFacedRound(World world) {}

    void reset(int size) {
        entrants = size;
        endOath();
        avengers.clear();
        dancers.clear();
        pendingDeaths.clear();
        entranceTime = -1;
    }

    /** Ends the sworn pair only; avengers, dancers and owed deaths are other pairs' state.
     * 只结束影誓搭档；复仇者、独舞者与待执行的死亡属于其他状态。 */
    void endOath() {
        kills = 0;
        phase = Phase.UNBOUND;
        gun = blade = null;
        gunShield = bladeShield = false;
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
        NbtList hunts = new NbtList();
        avengers.forEach((avenger, target) -> {
            NbtCompound hunt = new NbtCompound();
            hunt.putUuid("Avenger", avenger);
            hunt.putUuid("Target", target);
            hunts.add(hunt);
        });
        if (!hunts.isEmpty()) tag.put("Avengers", hunts);
        NbtList dancing = new NbtList();
        for (UUID dancer : dancers) dancing.add(NbtHelper.fromUuid(dancer));
        if (!dancing.isEmpty()) tag.put("Dancers", dancing);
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
        for (NbtElement element : tag.getList("Avengers", NbtElement.COMPOUND_TYPE)) {
            NbtCompound hunt = (NbtCompound) element;
            UUID avenger = uuid(hunt, "Avenger");
            UUID target = uuid(hunt, "Target");
            if (avenger != null && target != null) avengers.put(avenger, target);
        }
        for (NbtElement element : tag.getList("Dancers", NbtElement.INT_ARRAY_TYPE)) {
            dancers.add(NbtHelper.toUuid(element));
        }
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

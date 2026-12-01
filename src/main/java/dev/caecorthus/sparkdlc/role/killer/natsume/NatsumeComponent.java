package dev.caecorthus.sparkdlc.role.killer.natsume;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;

import java.util.UUID;

/** Owns the special tasks, charges, hypnosis deadline, and item lock.
 * 保存特殊任务、催眠次数、任务期限及物品锁。 */
public final class NatsumeComponent implements AutoSyncedComponent {
    public static final ComponentKey<NatsumeComponent> KEY = ComponentRegistry.getOrCreate(
            SparkDLC.id("natsume_anan_player"),
            NatsumeComponent.class
    );
    static final String COOLDOWN_READY_TICK = "CooldownReadyTick";

    private final PlayerEntity player;
    /** Server only. / 仅服务端。 */
    long purpleUntil;
    long lockUntil;
    long maniaUntil;
    long corpseTicks;
    long aloneTicks;
    @Nullable UUID watchedCorpse;
    @Nullable dev.doctor4t.wathe.cca.PlayerMoodComponent.Task purpleType;
    int taskMask;
    int knifeHits;
    int completedRemainder;
    private int charges;
    private boolean locked;
    private boolean manic;
    private long cooldownReadyTick;
    /** Shown seconds, synced to the owner. / 显示秒数，同步给本人。 */
    private int hypnosisSeconds;
    private int cooldownSeconds;
    /**
     * World tick of the last "blocked" action-bar notice on this side; transient (never synced or saved).
     * 本端上一次"被封锁"动作栏提示的世界刻；仅为临时值（不同步、不存档）。
     */
    private long lastBlockedNoticeTick = -1L;
    /**
     * Server: world tick of the last answered menu request; transient (never synced or saved).
     * 服务端：上一次已应答的菜单请求所在的世界刻；仅为临时值（不同步、不存档）。
     */
    private long lastMenuRequestTick = -1L;

    public NatsumeComponent(PlayerEntity player) {
        this.player = player;
    }

    /**
     * Stable: whether this player is hypnotised right now (both sides; the client sees only its own).
     * 稳定接口：该玩家此刻是否被催眠（两端可用；客户端只能看到自己的）。
     */
    public boolean isHypnotised() {
        return locked;
    }

    long lastBlockedNoticeTick() {
        return lastBlockedNoticeTick;
    }

    void markBlockedNotice(long tick) {
        lastBlockedNoticeTick = tick;
    }

    long lastMenuRequestTick() {
        return lastMenuRequestTick;
    }

    void markMenuRequest(long tick) {
        lastMenuRequestTick = tick;
    }

    /** Whether the failed task is locking item interactions. / 任务失败后是否处于物品冷却。 */
    public boolean isLocked() {
        return locked;
    }

    /** Stable: whole hypnosis seconds left, 0 when not hypnotised. / 稳定接口：剩余催眠整秒，未被催眠为 0。 */
    public int getHypnosisSeconds() {
        return hypnosisSeconds;
    }

    /** Stable: whole cooldown seconds left for 夏目安安's HUD, 0 when ready. / 稳定接口：夏目安安 HUD 的剩余冷却整秒，就绪为 0。 */
    public int getCooldownSeconds() {
        return cooldownSeconds;
    }

    public @Nullable dev.doctor4t.wathe.cca.PlayerMoodComponent.Task purpleType() { return purpleType; }
    public int charges() { return charges; }
    public int taskMask() { return taskMask; }
    public int knifeHits() { return knifeHits; }
    public boolean isManic() { return manic; }

    void setLock(long until) {
        lockUntil = until;
        locked = until != 0;
        sync();
    }

    void setMania(long until) {
        maniaUntil = until;
        manic = until != 0;
        sync();
    }

    void spendCharge() {
        charges--;
        sync();
    }

    void completeTask(int bit) {
        if ((taskMask & bit) != 0) return;
        taskMask |= bit;
        completedRemainder++;
        if (completedRemainder == 2) {
            charges = Math.min(2, charges + 1);
            completedRemainder = 0;
        }
        if (taskMask == 15) resetSpecialTasks();
        sync();
    }

    int resetSpecialTasks() {
        int unfinished = 4 - Integer.bitCount(taskMask);
        taskMask = 0;
        knifeHits = 0;
        corpseTicks = 0;
        watchedCorpse = null;
        aloneTicks = 0;
        return unfinished;
    }

    void refreshHypnosisSeconds(long now) {
        int next = NatsumeRules.secondsLeft(purpleUntil, now);
        if (next != hypnosisSeconds) {
            hypnosisSeconds = next;
            sync();
        }
    }

    /** The absolute world tick at which hypnosis is ready again. / 催眠再次就绪的绝对世界刻。 */
    public long cooldownReadyTick() {
        return cooldownReadyTick;
    }

    /** Ticks until hypnosis is ready at world time {@code now}; 0 when ready. / 在世界时间 now 时距就绪的刻数，就绪为 0。 */
    public int cooldownRemainingTicks(long now) {
        return (int) Math.clamp(cooldownReadyTick - now, 0L, Integer.MAX_VALUE);
    }

    /**
     * Server only: moves the ready tick (also the forced-cooldown store's writer) and syncs the shown second when it
     * changes. / 仅服务端：设置就绪刻（也是强制冷却存储的写入口），显示秒数变化时同步。
     */
    public void setCooldownReadyTick(long tick) {
        cooldownReadyTick = Math.max(0L, tick);
        refreshCooldownSeconds(player.getWorld().getTime());
    }

    /** Server only: recomputes the shown cooldown second, syncing a change. / 仅服务端：重新计算显示的冷却秒数，有变化时同步。 */
    void refreshCooldownSeconds(long now) {
        int next = NatsumeRules.secondsLeft(cooldownReadyTick, now);
        if (next != cooldownSeconds) {
            cooldownSeconds = next;
            sync();
        }
    }

    /** Server only: clears the hypnosis and the cooldown. / 仅服务端：清除催眠与冷却。 */
    void clear() {
        cooldownReadyTick = 0;
        cooldownSeconds = 0;
        hypnosisSeconds = 0;
        purpleUntil = 0;
        purpleType = null;
        lockUntil = 0;
        locked = false;
        maniaUntil = 0;
        manic = false;
        taskMask = 0;
        knifeHits = 0;
        completedRemainder = 0;
        charges = 0;
        corpseTicks = 0;
        aloneTicks = 0;
        watchedCorpse = null;
        sync();
    }

    void sync() {
        if (player instanceof ServerPlayerEntity) KEY.sync(player);
    }

    @Override
    public boolean shouldSyncWith(ServerPlayerEntity recipient) {
        return recipient == player;
    }

    @Override
    public void writeSyncPacket(RegistryByteBuf buf, ServerPlayerEntity recipient) {
        buf.writeVarInt(cooldownSeconds);
        buf.writeVarInt(hypnosisSeconds);
        buf.writeVarInt(purpleType == null ? 0 : purpleType.ordinal() + 1);
        buf.writeVarInt(charges);
        buf.writeVarInt(taskMask);
        buf.writeVarInt(knifeHits);
        buf.writeBoolean(locked);
        buf.writeBoolean(manic);
    }

    @Override
    public void applySyncPacket(RegistryByteBuf buf) {
        cooldownSeconds = Math.max(0, buf.readVarInt());
        hypnosisSeconds = Math.max(0, buf.readVarInt());
        int type = buf.readVarInt() - 1;
        var types = dev.doctor4t.wathe.cca.PlayerMoodComponent.Task.values();
        purpleType = type >= 0 && type < types.length ? types[type] : null;
        charges = buf.readVarInt();
        taskMask = buf.readVarInt();
        knifeHits = buf.readVarInt();
        locked = buf.readBoolean();
        manic = buf.readBoolean();
    }

    @Override
    public void readFromNbt(@NotNull NbtCompound tag, RegistryWrapper.WrapperLookup lookup) {
        // A relog never resumes a hypnosis; the cooldown survives it, like Noa's painting.
        // 重新登录绝不恢复催眠；冷却会保留，与诺亚作画相同。
        purpleUntil = tag.getLong("PurpleUntil");
        int task = tag.contains("PurpleTask") ? tag.getInt("PurpleTask") : -1;
        var types = dev.doctor4t.wathe.cca.PlayerMoodComponent.Task.values();
        purpleType = task >= 0 && task < types.length ? types[task] : null;
        lockUntil = tag.getLong("ItemLockUntil");
        locked = lockUntil > 0;
        maniaUntil = tag.getLong("ManiaUntil");
        manic = maniaUntil > 0;
        taskMask = tag.getInt("SpecialTasks") & 15;
        knifeHits = Math.clamp(tag.getInt("KnifeHits"), 0, 10);
        charges = Math.clamp(tag.getInt("HypnosisCharges"), 0, 2);
        completedRemainder = Math.clamp(tag.getInt("TaskRemainder"), 0, 1);
        hypnosisSeconds = 0;
        cooldownReadyTick = Math.max(0L, tag.getLong(COOLDOWN_READY_TICK));
        cooldownSeconds = 0;
    }

    @Override
    public void writeToNbt(@NotNull NbtCompound tag, RegistryWrapper.WrapperLookup lookup) {
        if (purpleType != null) tag.putInt("PurpleTask", purpleType.ordinal());
        if (purpleUntil > 0) tag.putLong("PurpleUntil", purpleUntil);
        if (lockUntil > 0) tag.putLong("ItemLockUntil", lockUntil);
        if (maniaUntil > 0) tag.putLong("ManiaUntil", maniaUntil);
        tag.putInt("SpecialTasks", taskMask);
        tag.putInt("KnifeHits", knifeHits);
        tag.putInt("HypnosisCharges", charges);
        tag.putInt("TaskRemainder", completedRemainder);
        if (cooldownReadyTick > 0L) {
            tag.putLong(COOLDOWN_READY_TICK, cooldownReadyTick);
        }
    }
}

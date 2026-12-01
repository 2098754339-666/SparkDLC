package dev.caecorthus.sparkdlc.role.killer.blackraven.disguise;

import dev.caecorthus.sparkdlc.role.killer.blackraven.BlackRavenMatch;
import dev.caecorthus.sparkdlc.faction.api.FactionIds;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import org.jetbrains.annotations.NotNull;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;
import org.ladysnake.cca.api.v3.component.tick.ClientTickingComponent;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/**
 * Owner-private, match-bound disguise state ({@code sparkdlc:black_raven_disguise}, NEVER_COPY).
 * Only the owner receives the disguise details; observers receive the outline veto bit.
 * 仅拥有者可见、绑定对局的伪装状态（sparkdlc:black_raven_disguise，NEVER_COPY）。
 * 只有拥有者接收伪装详情；观察者仅收到是否屏蔽描边的标记。
 */
public final class BlackRavenDisguiseComponent
        implements AutoSyncedComponent, ServerTickingComponent, ClientTickingComponent {
    public static final ComponentKey<BlackRavenDisguiseComponent> KEY = ComponentRegistry.getOrCreate(
            BlackRavenDisguiseRules.DISGUISE_ID,
            BlackRavenDisguiseComponent.class
    );

    private final PlayerEntity player;
    private final BlackRavenDisguiseState state = new BlackRavenDisguiseState();
    private BlackRavenDisguiseSyncCodec.View clientView = BlackRavenDisguiseSyncCodec.View.EMPTY;
    private boolean hidesSkillOutline;

    public BlackRavenDisguiseComponent(PlayerEntity player) {
        this.player = player;
    }

    public PlayerEntity player() {
        return player;
    }

    /** Server-authoritative state. / 服务端权威状态。 */
    public BlackRavenDisguiseState state() {
        return state;
    }

    /** Owner client: last synced view with locally decremented countdowns. / 拥有者客户端：最近同步视图。 */
    public BlackRavenDisguiseSyncCodec.View clientView() {
        return clientView;
    }

    public void sync() {
        if (!player.getWorld().isClient) {
            KEY.sync(player);
        }
    }

    public boolean hidesSkillOutline() {
        return hidesSkillOutline;
    }

    @Override
    public void serverTick() {
        if (player instanceof ServerPlayerEntity serverPlayer) {
            BlackRavenDisguiseService.tick(serverPlayer, this);
        }
    }

    /** Owner countdowns tick down locally between syncs (Bell Ringer precedent). / 两次同步之间在本地递减倒计时。 */
    @Override
    public void clientTick() {
        BlackRavenDisguiseSyncCodec.View view = clientView;
        if (view.unlockRemaining() > 0 || view.cooldownRemaining() > 0) {
            clientView = new BlackRavenDisguiseSyncCodec.View(
                    view.bound(),
                    view.acting(),
                    Math.max(0, view.unlockRemaining() - 1),
                    Math.max(0, view.cooldownRemaining() - 1),
                    view.pool(),
                    view.ravenBalance()
            );
        }
    }

    @Override
    public void writeSyncPacket(RegistryByteBuf buf, ServerPlayerEntity recipient) {
        BlackRavenDisguiseSyncCodec.View view = state.toView(BlackRavenMatch.currentId(), player.getWorld().getTime());
        var acting = view.bound() ? BlackRavenActingRole.resolveRole(view.acting()) : null;
        buf.writeBoolean(acting != null && FactionIds.CIVILIAN.equals(SparkFactionApi.resolveBaseFaction(acting)));
        buf.writeBoolean(recipient == player);
        if (recipient == player) {
            BlackRavenDisguiseSyncCodec.write(buf, view);
        }
    }

    /**
     * Only an owner packet can update the local acting overlay entry.
     * 只有发给拥有者的数据包能更新本地扮演覆盖层。
     */
    @Override
    public void applySyncPacket(RegistryByteBuf buf) {
        hidesSkillOutline = buf.readBoolean();
        if (!buf.readBoolean()) {
            return;
        }
        BlackRavenDisguiseSyncCodec.View view = BlackRavenDisguiseSyncCodec.read(buf);
        clientView = view;
        BlackRavenActingRole.updateClient(
                player.getUuid(),
                BlackRavenActingRole.resolveRole(view.bound() ? view.acting() : null)
        );
    }

    @Override
    public void writeToNbt(@NotNull NbtCompound tag, RegistryWrapper.WrapperLookup registryLookup) {
        state.writeNbt(tag, registryLookup);
    }

    @Override
    public void readFromNbt(@NotNull NbtCompound tag, RegistryWrapper.WrapperLookup registryLookup) {
        state.readNbt(tag, registryLookup);
    }
}

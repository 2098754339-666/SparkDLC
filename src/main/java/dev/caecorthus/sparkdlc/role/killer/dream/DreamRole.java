package dev.caecorthus.sparkdlc.role.killer.dream;

import com.mojang.authlib.properties.PropertyMap;
import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.caecorthus.sparkdlc.util.ChargedMeleeKnockback;
import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import dev.doctor4t.wathe.api.event.BuildShopEntries;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.api.event.RoleAssigned;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.util.ShopEntry;
import dev.caecorthus.sparkdlc.util.ServerDisconnectCleanup;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 巨幕 Dream, a killer: the Dream bow and poison arrows, the Dream axe (two hits on one victim within 30 s kill; three
 * axe kills within 60 s put it on a 60 s cooldown; every accepted swing knocks the victim back like a vanilla melee
 * hit), the Dream pearl, brewed potions and the shop mask (45 s in which the axe sets no cooldown of its own and kills
 * in one hit, a masked bow kill starts a 2 s bow cooldown, a poison arrow per three masked kills, mask music for the
 * world; its start clears the bow and axe cooldowns once the opening cooldown is over, while a cooldown still running
 * holds them, masked or not). Every Dream starts the round with the bow and axe on a 45 s opening cooldown, set on the
 * player at round start and set again when he rejoins, since vanilla keeps no item cooldown across a relog. Per-player
 * state is server-only, keyed by UUID and kept for the round: a round end, a reset or a new role drops it, while a
 * disconnect only takes the mask off (before vanilla saves the leaver), so a Dream who comes back alive in the same
 * round (a reconnect grace such as the Vendetta's) keeps the axe kill window, brewed strength and the rest of the
 * opening cooldown.
 * 巨幕，杀手：巨幕之弓与毒箭、巨幕之斧（30 秒内对同一目标两次命中即击杀；60 秒内三次斧杀后斧进入 60 秒冷却；每次被受理的
 * 挥砍都像原版近战命中一样击退目标）、巨幕珍珠、调制药水与商店面具（45 秒内斧自身不再进入冷却且一击必杀，戴面具用弓击杀后
 * 弓冷却 2 秒，戴面具每击杀三人得一支毒箭，并向全世界播放面具音乐；开局冷却结束后，戴上面具会清除弓与斧的冷却，而仍在进行的
 * 冷却无论是否戴面具都会生效）。每名巨幕开局时弓与斧有 45 秒开局冷却，在回合开始时设在该玩家身上，重新加入时再次设置，因为
 * 原版不会在重新登录后保留物品冷却。逐玩家状态只在服务端，按 UUID 保存并在本回合内保留：回合结束、重置或新职业会丢弃它，断线
 * 只会摘下面具（在原版保存离开者之前），因此在同一回合内存活回来的巨幕（例如复仇者的重连宽限）保留斧杀窗口、药水力量与剩余的
 * 开局冷却。
 */
public final class DreamRole {
    public static final Identifier ID = SparkDLC.id("dream");
    public static final Identifier AXE_DEATH = SparkDLC.id("dream_axe");
    public static final Identifier ARROW_DEATH = SparkDLC.id("poison_arrow");
    public static final Identifier BREW = SparkDLC.id("dream_brew");
    public static final int BREW_COST = 50;
    private static final int MASKED_BOW_KILL_COOLDOWN_TICKS = 2 * 20;
    private static final String MASK_MARKER = "sparkdlc:dream_mask";
    private static final int OPENING_WEAPON_COOLDOWN_TICKS = 45 * 20;
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Set<ServerWorld> PLAYING_MASK_MUSIC = new HashSet<>();

    private static final class State {
        long openingWeaponsUntil;
        final Map<UUID, Long> axeHits = new HashMap<>();
        final ArrayDeque<Long> axeKills = new ArrayDeque<>();
        long maskUntil;
        long strengthUntil;
        int maskKills;
        ItemStack replacedHead = ItemStack.EMPTY;
    }

    private DreamRole() {}

    public static void register() {
        AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (hand == net.minecraft.util.Hand.MAIN_HAND && player.getMainHandStack().isOf(SparkDlcItems.dreamAxe())
                    && target instanceof PlayerEntity victim) {
                DreamAxeItem.attack(player, victim);
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });
        RoleAssigned.EVENT.register((player, role) -> {
            if (player instanceof ServerPlayerEntity serverPlayer) {
                reset(serverPlayer);
                if (role != null && ID.equals(role.identifier())) {
                    STATES.put(player.getUuid(), new State());
                    player.giveItemStack(SparkDlcItems.dreamBow().getDefaultStack());
                }
            }
        });
        GameEvents.ON_FINISH_INITIALIZE.register((world, game) -> {
            if (world instanceof ServerWorld server) {
                for (ServerPlayerEntity player : server.getPlayers()) {
                    if (!isDream(player)) continue;
                    State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
                    state.openingWeaponsUntil = server.getTime() + OPENING_WEAPON_COOLDOWN_TICKS;
                    applyOpeningWeaponCooldowns(player, state);
                }
            }
        });
        ResetPlayer.EVENT.register(DreamRole::reset);
        // Vanilla does not save item cooldowns, so a Dream who rejoins gets the rest of his opening cooldown back.
        // 原版不保存物品冷却，因此重新加入的巨幕会补回剩余的开局冷却。
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.player;
            State state = STATES.get(player.getUuid());
            if (state != null && isDream(player)) applyOpeningWeaponCooldowns(player, state);
        });
        // Only the mask ends, before vanilla saves the leaver, so the mask head never comes back on the next login; the
        // rest of the state stays for the round. / 只结束面具，且在原版保存离开者之前，使面具头颅不会在下次登录时回来；
        // 其余状态在本回合内保留。
        ServerDisconnectCleanup.register((player, server) -> {
            State state = STATES.get(player.getUuid());
            if (state != null) endMask(player, state);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            PLAYING_MASK_MUSIC.clear();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                sendMaskMusic(handler.player, hasActiveMask(handler.player.getServerWorld())));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            syncMaskMusic(origin);
            sendMaskMusic(player, hasActiveMask(destination));
        });
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            if (world instanceof ServerWorld server) {
                server.getPlayers().forEach(DreamRole::reset);
                // A Dream who left during the round and never came back. / 回合中离开且未再回来的巨幕。
                STATES.keySet().removeIf(id -> server.getServer().getPlayerManager().getPlayer(id) == null);
            }
        });
        BuildShopEntries.EVENT.register((player, context) -> {
            if (!isDream(player)) return;
            context.getEntries().removeIf(entry -> !entry.id().equals("lockpick"));
            context.addEntry(new ShopEntry.Builder("sparkdlc:dream_axe", SparkDlcItems.dreamAxe().getDefaultStack(),
                    100, ShopEntry.Type.WEAPON).build());
            context.addEntry(new ShopEntry.Builder("sparkdlc:dream_pearl", SparkDlcItems.dreamPearl().getDefaultStack(),
                    50, ShopEntry.Type.TOOL).stock(1).build());
            context.addEntry(new ShopEntry.Builder("sparkdlc:dream_mask", createMask(), 350, ShopEntry.Type.TOOL)
                    .cooldown(6000).onBuy(playerBuyer -> playerBuyer instanceof ServerPlayerEntity buyer
                            && startMask(buyer)).build());
            context.addEntry(new ShopEntry.Builder("sparkdlc:poison_arrow", SparkDlcItems.poisonArrow().getDefaultStack(),
                    75, ShopEntry.Type.WEAPON).build());
        });
        ServerTickEvents.END_WORLD_TICK.register(world -> {
            for (ServerPlayerEntity player : world.getPlayers()) {
                State state = STATES.get(player.getUuid());
                if (state != null && (!isActive(player)
                        || state.maskUntil != 0 && world.getTime() >= state.maskUntil)) {
                    endMask(player, state);
                }
            }
            syncMaskMusic(world);
        });
    }

    public static boolean isDream(PlayerEntity player) {
        var role = GameWorldComponent.KEY.get(player.getWorld()).getRole(player);
        return role != null && ID.equals(role.identifier());
    }

    static boolean isActive(PlayerEntity player) {
        return GameWorldComponent.KEY.get(player.getWorld()).getGameStatus() == GameWorldComponent.GameStatus.ACTIVE
                && isDream(player) && GameFunctions.isPlayerPlayingAndAlive(player);
    }

    public static boolean masked(PlayerEntity player) {
        if (player.getWorld().isClient) return isMask(player.getEquippedStack(EquipmentSlot.HEAD));
        State state = STATES.get(player.getUuid());
        return state != null && state.maskUntil > player.getWorld().getTime();
    }

    public static boolean strengthActive(ServerPlayerEntity player) {
        State state = STATES.get(player.getUuid());
        return isActive(player) && state != null && state.strengthUntil > player.getWorld().getTime();
    }

    static void grantStrength(ServerPlayerEntity player) {
        STATES.computeIfAbsent(player.getUuid(), ignored -> new State()).strengthUntil = player.getWorld().getTime() + 600;
    }

    private static void applyOpeningWeaponCooldowns(ServerPlayerEntity player, State state) {
        int remaining = (int) Math.clamp(state.openingWeaponsUntil - player.getWorld().getTime(),
                0L, OPENING_WEAPON_COOLDOWN_TICKS);
        if (remaining == 0) return;
        ExactItemCooldowns.setPastModifiers(player, SparkDlcItems.dreamAxe(), remaining);
        ExactItemCooldowns.setPastModifiers(player, SparkDlcItems.dreamBow(), remaining);
    }

    private static ItemStack createMask() {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.of("Dream"), Optional.empty(), new PropertyMap()));
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, head, tag -> tag.putBoolean(MASK_MARKER, true));
        head.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.sparkdlc.dream_mask"));
        return head;
    }

    public static boolean isMask(ItemStack stack) {
        return stack.isOf(Items.PLAYER_HEAD)
                && stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt().getBoolean(MASK_MARKER);
    }

    private static boolean startMask(ServerPlayerEntity player) {
        if (!isActive(player) || masked(player)) return false;
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
        state.replacedHead = player.getEquippedStack(EquipmentSlot.HEAD).copy();
        state.maskUntil = player.getWorld().getTime() + 900;
        ItemStack head = createMask();
        player.equipStack(EquipmentSlot.HEAD, head);
        ProfileComponent profile = head.get(DataComponentTypes.PROFILE);
        if (profile != null) profile.getFuture().thenAccept(resolved -> player.getServer().execute(() -> {
            ItemStack equipped = player.getEquippedStack(EquipmentSlot.HEAD);
            if (masked(player) && isMask(equipped)) {
                ItemStack updated = equipped.copy();
                updated.set(DataComponentTypes.PROFILE, resolved);
                player.equipStack(EquipmentSlot.HEAD, updated);
            }
        }));
        state.maskKills = 0;
        state.axeHits.clear();
        state.axeKills.clear();
        if (player.getWorld().getTime() >= state.openingWeaponsUntil) {
            player.getItemCooldownManager().remove(SparkDlcItems.dreamAxe());
            player.getItemCooldownManager().remove(SparkDlcItems.dreamBow());
        }
        player.getItemCooldownManager().remove(SparkDlcItems.dreamPearl());
        syncMaskMusic(player.getServerWorld());
        return true;
    }

    private static void endMask(ServerPlayerEntity player, State state) {
        if (state.maskUntil == 0) return;
        state.maskUntil = 0;
        ItemStack head = player.getEquippedStack(EquipmentSlot.HEAD);
        if (isMask(head)) {
            player.equipStack(EquipmentSlot.HEAD, state.replacedHead);
        } else if (!state.replacedHead.isEmpty()) {
            player.getInventory().offerOrDrop(state.replacedHead);
        }
        for (int slot = 0; slot < player.getInventory().size(); slot++) {
            if (isMask(player.getInventory().getStack(slot))) player.getInventory().removeStack(slot);
        }
        state.replacedHead = ItemStack.EMPTY;
        syncMaskMusic(player.getServerWorld());
    }

    private static boolean hasActiveMask(ServerWorld world) {
        return world.getPlayers().stream().anyMatch(player -> masked(player) && isActive(player));
    }

    /** Play one track until the final mask in this world ends. / 每个世界只播放一条曲目，直到最后一个面具结束。 */
    private static void syncMaskMusic(ServerWorld world) {
        boolean playing = hasActiveMask(world);
        boolean changed = playing ? PLAYING_MASK_MUSIC.add(world) : PLAYING_MASK_MUSIC.remove(world);
        if (changed) {
            for (ServerPlayerEntity listener : world.getPlayers()) sendMaskMusic(listener, playing);
        }
    }

    private static void sendMaskMusic(ServerPlayerEntity recipient, boolean playing) {
        if (recipient.networkHandler != null && ServerPlayNetworking.canSend(recipient, DreamMaskMusicS2CPacket.ID)) {
            ServerPlayNetworking.send(recipient, new DreamMaskMusicS2CPacket(playing));
        }
    }

    private static void reset(ServerPlayerEntity player) {
        State state = STATES.remove(player.getUuid());
        if (state != null) endMask(player, state);
    }

    public static void arrowHit(ServerPlayerEntity shooter, ServerPlayerEntity victim) {
        if (!isActive(shooter) || !GameFunctions.isPlayerPlayingAndAlive(victim) || shooter == victim) return;
        if (shooter.getItemCooldownManager().isCoolingDown(SparkDlcItems.dreamBow())) return;
        if (!masked(shooter)) shooter.getItemCooldownManager().set(SparkDlcItems.dreamBow(), 15 * 20);
        kill(shooter, victim, ARROW_DEATH);
    }

    static boolean axeHit(ServerPlayerEntity shooter, ServerPlayerEntity victim) {
        if (!isActive(shooter) || shooter == victim || !GameFunctions.isPlayerPlayingAndAlive(victim)
                || !canDamage(shooter, victim, AXE_DEATH)) return false;
        State state = STATES.computeIfAbsent(shooter.getUuid(), ignored -> new State());
        if (shooter.getItemCooldownManager().isCoolingDown(SparkDlcItems.dreamAxe())) return false;
        ChargedMeleeKnockback.apply(shooter, victim);
        long now = shooter.getWorld().getTime();
        Long first = state.axeHits.remove(victim.getUuid());
        if (!masked(shooter) && (first == null || now - first > 600)) {
            state.axeHits.put(victim.getUuid(), now);
        } else {
            kill(shooter, victim, AXE_DEATH);
        }
        return true;
    }

    private static boolean canDamage(ServerPlayerEntity shooter, ServerPlayerEntity victim, Identifier action) {
        return SparkFactionApi.canAffectPlayer(shooter, victim, action, GameWorldComponent.KEY.get(shooter.getWorld()));
    }

    private static void kill(ServerPlayerEntity shooter, ServerPlayerEntity victim, Identifier reason) {
        if (canDamage(shooter, victim, reason)) GameFunctions.killPlayer(victim, true, shooter, reason);
    }

    public static void confirmedKill(ServerPlayerEntity shooter, Identifier reason) {
        State state = STATES.get(shooter.getUuid());
        if (state == null || !isDream(shooter)) return;
        if (masked(shooter)) {
            if (ARROW_DEATH.equals(reason)) {
                shooter.getItemCooldownManager().set(SparkDlcItems.dreamBow(), MASKED_BOW_KILL_COOLDOWN_TICKS);
            }
            if (++state.maskKills == 3) {
                state.maskKills = 0;
                shooter.getInventory().offerOrDrop(SparkDlcItems.poisonArrow().getDefaultStack());
            }
        } else if (AXE_DEATH.equals(reason)) {
            long now = shooter.getWorld().getTime();
            while (!state.axeKills.isEmpty() && now - state.axeKills.getFirst() > 1200) state.axeKills.removeFirst();
            state.axeKills.addLast(now);
            if (state.axeKills.size() == 3) {
                state.axeKills.clear();
                shooter.getItemCooldownManager().set(SparkDlcItems.dreamAxe(), 1200);
            }
        }
    }

    public static boolean brew(ServerPlayerEntity player) {
        if (!isActive(player)) return false;
        PlayerShopComponent shop = PlayerShopComponent.KEY.get(player);
        if (shop.getBalance() < BREW_COST) return false;
        Item[] potions = { SparkDlcItems.dreamSpeedPotion(), SparkDlcItems.dreamStrengthPotion(),
                SparkDlcItems.dreamInvisibilityPotion(), SparkDlcItems.dreamHastePotion() };
        if (!ShopEntry.insertStackInFreeSlot(player, potions[player.getRandom().nextInt(potions.length)].getDefaultStack())) {
            return false;
        }
        shop.addToBalance(-BREW_COST);
        return true;
    }
}

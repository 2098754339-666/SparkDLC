package dev.caecorthus.sparkdlc.role.killer.dream;

import com.mojang.authlib.properties.PropertyMap;
import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.SparkDlcSounds;
import dev.caecorthus.sparkdlc.faction.api.SparkFactionApi;
import dev.doctor4t.wathe.api.event.BuildShopEntries;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.api.event.ResetPlayer;
import dev.doctor4t.wathe.api.event.RoleAssigned;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import dev.doctor4t.wathe.util.ShopEntry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class DreamRole {
    public static final Identifier ID = SparkDLC.id("dream");
    public static final Identifier AXE_DEATH = SparkDLC.id("dream_axe");
    public static final Identifier ARROW_DEATH = SparkDLC.id("poison_arrow");
    public static final Identifier BREW = SparkDLC.id("dream_brew");
    private static final String MASK_MARKER = "sparkdlc:dream_mask";
    private static final Map<UUID, State> STATES = new HashMap<>();

    private static final class State {
        final Map<UUID, Long> axeHits = new HashMap<>();
        final ArrayDeque<Long> axeKills = new ArrayDeque<>();
        long maskUntil;
        long strengthUntil;
        int maskKills;
        ItemStack replacedHead = ItemStack.EMPTY;
    }

    private DreamRole() {}

    public static void register() {
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (player.getStackInHand(hand).isOf(SparkDlcItems.dreamAxe()) && target instanceof PlayerEntity) {
                DreamAxeItem.attack(player, target);
                return net.minecraft.util.ActionResult.SUCCESS;
            }
            return net.minecraft.util.ActionResult.PASS;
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
        ResetPlayer.EVENT.register(DreamRole::reset);
        dev.caecorthus.sparkdlc.util.ServerDisconnectCleanup.register((player, server) -> reset(player));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            if (world instanceof ServerWorld server) server.getPlayers().forEach(DreamRole::reset);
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

    private static ItemStack createMask() {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponentTypes.PROFILE, new ProfileComponent(Optional.of("Dream"), Optional.empty(), new PropertyMap()));
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, head, tag -> tag.putBoolean(MASK_MARKER, true));
        head.set(DataComponentTypes.CUSTOM_NAME, net.minecraft.text.Text.translatable("item.sparkdlc.dream_mask"));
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
        player.getItemCooldownManager().remove(SparkDlcItems.dreamAxe());
        player.getItemCooldownManager().remove(SparkDlcItems.dreamBow());
        player.getItemCooldownManager().remove(SparkDlcItems.dreamPearl());
        for (ServerPlayerEntity recipient : player.getServerWorld().getPlayers()) {
            recipient.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket(
                    net.minecraft.registry.Registries.SOUND_EVENT.getEntry(SparkDlcSounds.DREAM_MASK_MUSIC),
                    SoundCategory.MUSIC, recipient, 1.0F, 1.0F, player.getServerWorld().random.nextLong()));
        }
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
        for (ServerPlayerEntity recipient : player.getServerWorld().getPlayers()) {
            recipient.networkHandler.sendPacket(new StopSoundS2CPacket(SparkDlcSounds.DREAM_MASK_MUSIC_ID,
                    SoundCategory.MUSIC));
        }
    }

    private static void reset(ServerPlayerEntity player) {
        State state = STATES.remove(player.getUuid());
        if (state != null) endMask(player, state);
    }

    public static void arrowHit(ServerPlayerEntity shooter, ServerPlayerEntity victim) {
        if (!isActive(shooter) || !GameFunctions.isPlayerPlayingAndAlive(victim) || shooter == victim) return;
        if (!masked(shooter)) {
            if (shooter.getItemCooldownManager().isCoolingDown(SparkDlcItems.dreamBow())) return;
            shooter.getItemCooldownManager().set(SparkDlcItems.dreamBow(), 300);
        }
        kill(shooter, victim, ARROW_DEATH);
    }

    static boolean axeHit(ServerPlayerEntity shooter, ServerPlayerEntity victim) {
        if (!isActive(shooter) || shooter == victim || !GameFunctions.isPlayerPlayingAndAlive(victim)
                || !canDamage(shooter, victim, AXE_DEATH)) return false;
        State state = STATES.computeIfAbsent(shooter.getUuid(), ignored -> new State());
        if (!masked(shooter) && shooter.getItemCooldownManager().isCoolingDown(SparkDlcItems.dreamAxe())) return false;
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
        if (shop.getBalance() < 50) return false;
        Item[] potions = { SparkDlcItems.dreamSpeedPotion(), SparkDlcItems.dreamStrengthPotion(),
                SparkDlcItems.dreamInvisibilityPotion(), SparkDlcItems.dreamHastePotion() };
        if (!ShopEntry.insertStackInFreeSlot(player, potions[player.getRandom().nextInt(potions.length)].getDefaultStack())) {
            return false;
        }
        shop.addToBalance(-50);
        return true;
    }
}

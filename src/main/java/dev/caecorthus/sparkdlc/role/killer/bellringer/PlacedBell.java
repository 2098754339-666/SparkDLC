package dev.caecorthus.sparkdlc.role.killer.bellringer;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.doctor4t.wathe.api.event.GameEvents;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.PlayerShopComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;

public final class PlacedBell {
    private record Bell(BlockPos pos, UUID owner, long nextPulse) {}
    private static final double RANGE = 15;
    private static final Map<ServerWorld, Bell> BELLS = new WeakHashMap<>();

    private PlacedBell() {}

    static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(world instanceof ServerWorld server) || !(player instanceof ServerPlayerEntity actor)) {
                return ActionResult.PASS;
            }
            Bell bell = BELLS.get(server);
            if (bell != null && hit.getBlockPos().equals(bell.pos())
                    && world.getBlockState(bell.pos()).isOf(Blocks.BELL)) {
                ring(actor, server, bell.pos());
                return ActionResult.SUCCESS;
            }
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(SparkDlcItems.placedBell())) return ActionResult.PASS;
            GameWorldComponent game = GameWorldComponent.KEY.get(world);
            if (!GameFunctions.isPlayerPlayingAndAlive(actor) || !BellRingerRules.isBellRinger(game.getRole(actor))) {
                return ActionResult.FAIL;
            }
            BlockPos pos = hit.getBlockPos().offset(hit.getSide());
            if (!world.getBlockState(pos).isAir() || !world.getBlockState(pos.down()).isSolidBlock(world, pos.down())) {
                return ActionResult.FAIL;
            }
            if (!server.setBlockState(pos, Blocks.BELL.getDefaultState())) return ActionResult.FAIL;
            remove(server);
            BELLS.put(server, new Bell(pos.toImmutable(), actor.getUuid(), world.getTime() + 200));
            stack.decrement(1);
            return ActionResult.SUCCESS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, side) -> {
            if (world.isClient && GameFunctions.isPlayerPlayingAndAlive(player)
                    && world.getBlockState(pos).isOf(Blocks.BELL)) {
                return ActionResult.SUCCESS;
            }
            if (world instanceof ServerWorld server && GameFunctions.isPlayerPlayingAndAlive(player)
                    && destroy(server, pos)) return ActionResult.SUCCESS;
            return ActionResult.PASS;
        });
        ServerTickEvents.END_WORLD_TICK.register(PlacedBell::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server ->
                server.getWorlds().forEach(PlacedBell::remove));
        GameEvents.ON_FINISH_FINALIZE.register((world, game) -> {
            if (world instanceof ServerWorld server) remove(server);
        });
    }

    /** The shared weapon trace reached this block without an earlier entity hit.
     * 共享武器射线击中了此方块，且途中没有先击中实体。 */
    public static void gunHit(ServerWorld world, BlockPos pos) {
        destroy(world, pos);
    }

    private static void tick(ServerWorld world) {
        Bell bell = BELLS.get(world);
        if (bell == null) return;
        if (!world.getBlockState(bell.pos()).isOf(Blocks.BELL)) {
            BELLS.remove(world);
            return;
        }
        long now = world.getTime();
        if (now < bell.nextPulse()) return;
        BELLS.put(world, new Bell(bell.pos(), bell.owner(), now + 200));
        ServerPlayerEntity owner = world.getPlayerByUuid(bell.owner()) instanceof ServerPlayerEntity player ? player : null;
        BellRingerBuffs.drain(world, Vec3d.ofCenter(bell.pos()), RANGE, 0.10F, owner, true);
    }

    private static void ring(ServerPlayerEntity actor, ServerWorld world, BlockPos pos) {
        if (!GameFunctions.isPlayerPlayingAndAlive(actor)) return;
        PlayerShopComponent wallet = PlayerShopComponent.KEY.get(actor);
        if (wallet.getBalance() < 75) return;
        wallet.addToBalance(-75);
        if (world.getBlockEntity(pos) instanceof net.minecraft.block.entity.BellBlockEntity bell) {
            bell.activate(actor.getHorizontalFacing());
            world.playSound(null, pos, net.minecraft.sound.SoundEvents.BLOCK_BELL_USE,
                    net.minecraft.sound.SoundCategory.BLOCKS, 2.0F, 1.0F);
        }
        GameWorldComponent game = GameWorldComponent.KEY.get(world);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (GameFunctions.isPlayerPlayingAndAlive(player) && !BellRingerBuffs.killerFaction(player, game)
                    && player.getPos().squaredDistanceTo(Vec3d.ofCenter(pos)) <= RANGE * RANGE) {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 200, 1), actor);
            }
        }
    }

    private static boolean destroy(ServerWorld world, BlockPos pos) {
        Bell bell = BELLS.get(world);
        if (bell == null || !bell.pos().equals(pos) || !world.getBlockState(pos).isOf(Blocks.BELL)) return false;
        remove(world);
        return true;
    }

    private static void remove(ServerWorld world) {
        Bell bell = BELLS.remove(world);
        if (bell != null && world.getBlockState(bell.pos()).isOf(Blocks.BELL)) {
            world.removeBlock(bell.pos(), false);
        }
    }
}

package dev.caecorthus.sparkdlc.item.roundbow;

import dev.caecorthus.sparkdlc.SparkDlcItems;
import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveCombat;
import dev.caecorthus.sparkdlc.role.killer.dream.DreamRole;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.function.Predicate;

public final class RoundBowItem extends BowItem {
    private final boolean detective;

    public RoundBowItem(Settings settings, boolean detective) {
        super(settings);
        this.detective = detective;
    }

    @Override
    public Predicate<ItemStack> getProjectiles() {
        return stack -> stack.isOf(SparkDlcItems.poisonArrow());
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        if (!allowed(player) || coolingDown(player)) return TypedActionResult.fail(player.getStackInHand(hand));
        return super.use(world, player, hand);
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (user instanceof PlayerEntity player && allowed(player) && !coolingDown(player)
                && !player.getProjectileType(stack).isEmpty()) {
            super.onStoppedUsing(stack, world, user, remainingUseTicks);
        }
    }

    @Override
    protected void shoot(LivingEntity user, ProjectileEntity projectile, int index, float speed,
                         float divergence, float yaw, LivingEntity target) {
        super.shoot(user, projectile, index, speed, divergence, yaw, target);
        if (projectile instanceof PersistentProjectileEntity arrow) {
            arrow.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
        }
        if (detective && user instanceof ServerPlayerEntity player) DetectiveCombat.fired(player);
    }

    private boolean allowed(PlayerEntity player) {
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getWorld());
        return GameFunctions.isPlayerPlayingAndAlive(player)
                && (detective ? DetectiveCombat.isDetective(player) : DreamRole.isDream(player));
    }

    private boolean coolingDown(PlayerEntity player) {
        return player.getItemCooldownManager().isCoolingDown(this)
                && (detective || !DreamRole.masked(player));
    }
}

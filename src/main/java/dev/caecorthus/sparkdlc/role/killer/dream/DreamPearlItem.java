package dev.caecorthus.sparkdlc.role.killer.dream;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public final class DreamPearlItem extends Item {
    public DreamPearlItem() { super(new Settings().maxCount(1)); }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (!DreamRole.isActive(player) || player.getItemCooldownManager().isCoolingDown(this)) {
            return TypedActionResult.fail(stack);
        }
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_ENDER_PEARL_THROW,
                SoundCategory.PLAYERS, 0.5F, 1.0F);
        if (!world.isClient) {
            EnderPearlEntity pearl = new EnderPearlEntity(world, player);
            pearl.setItem(stack);
            pearl.setVelocity(player, player.getPitch(), player.getYaw(), 0, 1.5F, 1.0F);
            world.spawnEntity(pearl);
            player.getItemCooldownManager().set(this, DreamRole.masked(player) ? 20 : 600);
        }
        return TypedActionResult.success(stack, world.isClient);
    }
}

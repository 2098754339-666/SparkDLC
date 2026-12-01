package dev.caecorthus.sparkdlc.role.killer.dream;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ToolMaterials;
import net.minecraft.item.AxeItem;
import net.minecraft.server.network.ServerPlayerEntity;

public final class DreamAxeItem extends AxeItem {
    public DreamAxeItem() {
        super(ToolMaterials.IRON, new Item.Settings().maxCount(1)
                .attributeModifiers(AxeItem.createAttributeModifiers(ToolMaterials.IRON, 5, -3.0F)));
    }

    static void attack(PlayerEntity user, net.minecraft.entity.Entity target) {
        if (user instanceof ServerPlayerEntity player && target instanceof ServerPlayerEntity victim
                && player.getAttackCooldownProgress(0.5F) >= 1.0F
                && DreamRole.axeHit(player, victim)) {
            player.resetLastAttackedTicks();
        }
    }
}

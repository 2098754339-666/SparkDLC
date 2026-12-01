package dev.caecorthus.sparkdlc.mixin.trait;

import dev.caecorthus.sparkdlc.mixin.cooldown.ServerItemCooldownManagerAccessor;
import dev.caecorthus.sparkdlc.trait.civilian.depression.DepressionFakeKillCooldowns;
import dev.caecorthus.sparkdlc.trait.killer.combat.ForcedMeleeCooldownService;
import dev.caecorthus.sparkdlc.trait.killer.combat.ItemCooldownModifiers;
import dev.caecorthus.sparkdlc.trait.killer.combat.ItemCooldownWaivers;
import dev.caecorthus.sparkdlc.util.ExactItemCooldowns;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerItemCooldownManager;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Operates below HEAD cooldown modifiers, including NoellesRoles' Stimulation reduction. */
@Mixin(ItemCooldownManager.class)
public abstract class ExactItemCooldownMixin {
    @ModifyArgs(method = "set", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ItemCooldownManager$Entry;<init>(II)V"))
    private void sparkdlc$exactEntryDuration(Args args, Item item, int duration) {
        ItemCooldownManager manager = (ItemCooldownManager) (Object) this;
        ServerPlayerEntity owner = manager instanceof ServerItemCooldownManager
                ? ((ServerItemCooldownManagerAccessor) manager).sparkdlc$getPlayer() : null;
        int start = args.get(0);
        int end = args.get(1);
        if (ItemCooldownWaivers.waives(owner, item)) {
            // A registered waiver (SparkTraitsApi.registerItemCooldownWaiver) zeroes every write, exact ones too.
            // 已登记的豁免（SparkTraitsApi.registerItemCooldownWaiver）把每次写入（含精确写入）都清零。
            args.set(1, start);
        } else {
            int ticks = end - start;
            if (!ExactItemCooldowns.isExactWrite(manager, item)) {
                // Registered modifiers (SparkTraitsApi.registerItemCooldownModifier) see ordinary writes only, before the
                // forced melee floor. / 已登记的修正（SparkTraitsApi.registerItemCooldownModifier）只处理普通写入，
                // 位于强制近战下限之前。
                ticks = ItemCooldownModifiers.apply(owner, item, ticks);
            }
            args.set(1, start + ForcedMeleeCooldownService.durationForWrite(manager, item, ticks, owner));
        }
    }

    @ModifyArg(method = "set", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ItemCooldownManager;onCooldownUpdate(Lnet/minecraft/item/Item;I)V"), index = 1)
    private int sparkdlc$syncExactDuration(Item item, int duration) {
        return ExactItemCooldowns.remainingTicks((ItemCooldownManager) (Object) this, item);
    }

    /** Lets a pending Depression fake kill see which weapon cooldown the attack wrote afterwards.
     *  让待处理的抑郁假死得知攻击随后写入了哪件武器的冷却。 */
    @Inject(method = "set", at = @At("TAIL"))
    private void sparkdlc$recordFakeKillWeaponWrite(Item item, int duration, CallbackInfo ci) {
        if ((Object) this instanceof ServerItemCooldownManager manager
                && !ExactItemCooldowns.isExactWrite(manager, item)) {
            DepressionFakeKillCooldowns.recordWrite(((ServerItemCooldownManagerAccessor) manager).sparkdlc$getPlayer(), item);
        }
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void sparkdlc$preserveForcedFloor(Item item, CallbackInfo ci) {
        if ((Object) this instanceof ServerItemCooldownManager manager) {
            ServerPlayerEntity owner = ((ServerItemCooldownManagerAccessor) manager).sparkdlc$getPlayer();
            if (ItemCooldownWaivers.waives(owner, item)) return;
            int floor = ForcedMeleeCooldownService.remainingTicks(owner, item);
            if (floor > 0) {
                ExactItemCooldowns.setPastModifiers(owner, item,
                        Math.max(floor, ExactItemCooldowns.remainingTicks(manager, item)));
                ci.cancel();
            }
        }
    }
}

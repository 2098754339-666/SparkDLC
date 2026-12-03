package dev.caecorthus.sparkdlc.mixin.role.killer.bellringer;

import dev.caecorthus.sparkdlc.role.killer.bellringer.BellRingerBuffs;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bell Ringer's earned layer absorbs at Wathe's ordinary psycho armour step.
 * 敲钟人获得的护盾在 Wathe 的常规疯魔护甲结算点拦截。 */
@Mixin(value = GameFunctions.class, remap = false)
public abstract class GameFunctionsBellRingerShieldMixin {
    @Inject(
            method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/doctor4t/wathe/cca/PlayerPsychoComponent;getPsychoTicks()I",
                    ordinal = 0
            ),
            cancellable = true,
            require = 1,
            allow = 1
    )
    private static void sparkdlc$absorbWithBellRingerShield(
            ServerPlayerEntity victim,
            boolean spawnBody,
            @Nullable ServerPlayerEntity killer,
            Identifier deathReason,
            boolean force,
            CallbackInfo ci
    ) {
        if (!force && BellRingerBuffs.absorbShield(victim, killer, deathReason, force)) {
            ci.cancel();
        }
    }
}

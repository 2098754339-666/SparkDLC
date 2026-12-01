package dev.caecorthus.sparkdlc.mixin.role.neutral.dualfaced;

import dev.caecorthus.sparkdlc.role.neutral.dualfaced.DualFacedService;
import dev.doctor4t.wathe.game.GameFunctions;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Same non-forced, non-piercing gate as Wathe's psycho armour. / 与疯魔护盾共用非强制、非穿透入口。 */
@Mixin(value = GameFunctions.class, remap = false)
public abstract class GameFunctionsCurtainShieldMixin {
    @Inject(method = "killPlayer(Lnet/minecraft/server/network/ServerPlayerEntity;ZLnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/util/Identifier;Z)V",
            at = @At(value = "INVOKE", target = "Ldev/doctor4t/wathe/cca/PlayerPsychoComponent;getPsychoTicks()I", ordinal = 0),
            cancellable = true, require = 1, allow = 1)
    private static void sparkdlc$absorbCurtainHit(ServerPlayerEntity victim, boolean spawnBody,
            @Nullable ServerPlayerEntity killer, Identifier reason, boolean force, CallbackInfo ci) {
        if (!force && DualFacedService.absorbCurtainHit(victim, killer, reason)) ci.cancel();
    }
}

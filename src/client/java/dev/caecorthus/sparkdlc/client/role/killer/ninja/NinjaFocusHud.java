package dev.caecorthus.sparkdlc.client.role.killer.ninja;

import dev.caecorthus.sparkdlc.client.skill.SecondaryAbilityController;
import dev.caecorthus.sparkdlc.net.version.SparkDlcServerConnection;
import dev.caecorthus.sparkdlc.role.killer.ninja.NinjaRules;
import dev.caecorthus.sparkdlc.role.killer.ninja.NinjaSecondSkill;
import dev.caecorthus.sparkdlc.util.TickTime;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.client.WatheClient;
import dev.doctor4t.wathe.game.GameFunctions;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class NinjaFocusHud {
    private static NinjaSecondSkill.Status status = new NinjaSecondSkill.Status(0, 0);

    private NinjaFocusHud() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(NinjaSecondSkill.Status.ID, (packet, context) -> status = packet);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> status = new NinjaSecondSkill.Status(0, 0));
        HudRenderCallback.EVENT.register((context, ticks) -> draw(context));
    }

    private static void draw(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        var player = client.player;
        if (!SparkDlcServerConnection.isConfirmedServer() || player == null || player.isSpectator()
                || client.currentScreen != null || client.options.hudHidden || status.readyAt() == 0
                || WatheClient.trainComponent == null || !WatheClient.trainComponent.hasHud()
                || !GameFunctions.isPlayerPlayingAndAlive(player)) return;
        GameWorldComponent game = GameWorldComponent.KEY.get(player.getWorld());
        if (game.getGameStatus() != GameWorldComponent.GameStatus.ACTIVE || !NinjaRules.isNinja(game.getRole(player))) return;
        long now = player.getWorld().getTime();
        Text key = SecondaryAbilityController.secondaryKeyText();
        Text line;
        if (now < status.heldUntil()) {
            line = Text.translatable("hud.sparkdlc.ninja.focus.holding", TickTime.ceilSeconds(status.heldUntil() - now));
        } else if (now < status.readyAt()) {
            line = Text.translatable("hud.sparkdlc.ninja.focus.cooldown", key, TickTime.ceilSeconds(status.readyAt() - now));
        } else {
            line = Text.translatable("hud.sparkdlc.ninja.focus.ready", key);
        }
        var renderer = client.textRenderer;
        context.drawTextWithShadow(renderer, line, Math.max(2, context.getScaledWindowWidth() - renderer.getWidth(line) - 8),
                context.getScaledWindowHeight() - 32, NinjaRules.COLOR);
    }
}

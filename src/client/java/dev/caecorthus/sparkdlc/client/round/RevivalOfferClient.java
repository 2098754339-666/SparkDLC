package dev.caecorthus.sparkdlc.client.round;

import dev.caecorthus.sparkdlc.round.revive.RevivalOfferPackets.Offer;
import dev.caecorthus.sparkdlc.round.revive.RevivalOfferPackets.Reply;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class RevivalOfferClient {
    private RevivalOfferClient() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Offer.ID, (offer, context) -> {
            MinecraftClient client = context.client();
            if (offer.open()) {
                Screen previous = client.currentScreen;
                client.setScreen(new RevivalScreen(client, previous, offer.token()));
            } else if (client.currentScreen instanceof RevivalScreen screen && screen.token.equals(offer.token())) {
                client.setScreen(screen.previous);
            }
        });
    }

    private static final class RevivalScreen extends ConfirmScreen {
        private final UUID token;
        private final Screen previous;

        private RevivalScreen(MinecraftClient client, Screen previous, UUID token) {
            super(accepted -> {
                if (ClientPlayNetworking.canSend(Reply.ID)) ClientPlayNetworking.send(new Reply(token, accepted));
                client.setScreen(previous);
            }, Text.translatable("message.sparkdlc.revive_offer.whisper"),
                    Text.translatable("message.sparkdlc.revive_offer.question"),
                    Text.translatable("message.sparkdlc.revive_offer.accept"),
                    Text.translatable("message.sparkdlc.revive_offer.decline"));
            this.token = token;
            this.previous = previous;
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}

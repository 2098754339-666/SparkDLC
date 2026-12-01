package dev.caecorthus.sparkdlc.client.role.civilian.detective;

import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveCombat;
import dev.caecorthus.sparkdlc.role.civilian.detective.DetectiveDeductionPackets;
import dev.doctor4t.wathe.api.event.GetInstinctHighlight;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class DetectiveDeductionClient {
    private static Set<UUID> marks = Set.of();

    private DetectiveDeductionClient() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(DetectiveDeductionPackets.Menu.ID, (packet, ctx) ->
                ctx.client().setScreen(new DeductionScreen(packet)));
        ClientPlayNetworking.registerGlobalReceiver(DetectiveDeductionPackets.Marks.ID, (packet, ctx) ->
                marks = Set.copyOf(packet.targets()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> marks = Set.of());
        GetInstinctHighlight.EVENT.register(target -> {
            var viewer = MinecraftClient.getInstance().player;
            return viewer != null && DetectiveCombat.isDetective(viewer) && marks.contains(target.getUuid())
                    && viewer.canSee(target)
                    ? GetInstinctHighlight.HighlightResult.always(0xE45B86,
                        GetInstinctHighlight.HighlightResult.PRIORITY_DEFAULT + 10) : null;
        });
    }

    private static final class DeductionScreen extends Screen {
        private final UUID token;
        private final List<Candidate> candidates;
        private int page;
        private Candidate selected;

        private record Candidate(UUID id, String name) {}

        private DeductionScreen(DetectiveDeductionPackets.Menu packet) {
            super(Text.translatable("screen.sparkdlc.detective.deduction"));
            token = packet.token();
            candidates = packet.names().getKeys().stream()
                    .map(key -> new Candidate(UUID.fromString(key), packet.names().getString(key)))
                    .sorted(Comparator.comparing(Candidate::name, String.CASE_INSENSITIVE_ORDER)).toList();
        }

        @Override
        protected void init() {
            int rows = Math.max(1, (height - 85) / 23);
            int maxPage = Math.max(0, (candidates.size() - 1) / rows);
            page = Math.clamp(page, 0, maxPage);
            int x = (width - 180) / 2;
            for (int index = page * rows; index < Math.min((page + 1) * rows, candidates.size()); index++) {
                Candidate candidate = candidates.get(index);
                addDrawableChild(ButtonWidget.builder(Text.literal((candidate.equals(selected) ? "✓ " : "") + candidate.name()), button -> {
                    selected = candidate;
                    clearAndInit();
                }).dimensions(x, 30 + index % rows * 23, 180, 20).build());
            }
            addDrawableChild(ButtonWidget.builder(Text.literal("<"), button -> { page--; clearAndInit(); })
                    .dimensions(x, height - 48, 30, 20).build()).active = page > 0;
            addDrawableChild(ButtonWidget.builder(Text.literal(">"), button -> { page++; clearAndInit(); })
                    .dimensions(x + 150, height - 48, 30, 20).build()).active = page < maxPage;
            addDrawableChild(ButtonWidget.builder(Text.translatable("screen.sparkdlc.detective.confirm"), button -> {
                if (selected != null) {
                    ClientPlayNetworking.send(new DetectiveDeductionPackets.Submit(token, selected.id()));
                    close();
                }
            }).dimensions(x, height - 24, 180, 20).build()).active = selected != null;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFF);
        }

        @Override public boolean shouldPause() { return false; }
    }
}

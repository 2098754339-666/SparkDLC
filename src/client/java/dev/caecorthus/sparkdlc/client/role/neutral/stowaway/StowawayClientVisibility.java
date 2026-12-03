package dev.caecorthus.sparkdlc.client.role.neutral.stowaway;

import dev.caecorthus.sparkdlc.role.neutral.stowaway.StowawayPlayerComponent;
import dev.caecorthus.sparkdlc.role.neutral.stowaway.StowawaySkills;
import dev.doctor4t.wathe.api.event.GetInstinctHighlight.HighlightResult;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.jetbrains.annotations.Nullable;

/** Preserves the baseline wall hide and gives camouflage precedence over instinct outlines.
 * 保留原有隔墙隐藏，变色时拦截本能描边。 */
public final class StowawayClientVisibility {
    private static final int EXPOSED_COLOR = 0xFF9C9C;
    private static final int CAMOUFLAGE_PRIORITY = 10_000;

    private StowawayClientVisibility() {}

    static @Nullable HighlightResult highlight(@Nullable PlayerEntity viewer, Entity entity) {
        if (viewer == null || viewer == entity || !(entity instanceof PlayerEntity target)
                || !StowawaySkills.livingParticipant(viewer) || !StowawaySkills.active(target)) return null;
        var state = StowawayPlayerComponent.KEY.get(target);
        boolean hasSight = viewer.canSee(target);
        if (state.exposed() && hasSight) return HighlightResult.always(EXPOSED_COLOR, CAMOUFLAGE_PRIORITY);
        if (state.camouflage() != null) return new HighlightResult(-1, false, CAMOUFLAGE_PRIORITY);
        return hasSight ? null : HighlightResult.skip();
    }
}

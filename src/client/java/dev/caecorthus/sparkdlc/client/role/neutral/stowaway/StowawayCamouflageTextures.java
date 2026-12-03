package dev.caecorthus.sparkdlc.client.role.neutral.stowaway;

import dev.caecorthus.sparkdlc.SparkDLC;
import dev.caecorthus.sparkdlc.client.mixin.role.neutral.stowaway.StowawaySpriteImageAccessor;
import dev.caecorthus.sparkdlc.net.version.SparkDlcServerConnection;
import dev.caecorthus.sparkdlc.role.neutral.stowaway.StowawayPlayerComponent;
import dev.caecorthus.sparkdlc.role.neutral.stowaway.StowawaySkills;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

public final class StowawayCamouflageTextures {
    private record SkinKey(Identifier sprite, boolean slim) {}
    private static final Map<SkinKey, Identifier> SKINS = new HashMap<>();

    private StowawayCamouflageTextures() {}

    static void register() {
        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() { return SparkDLC.id("stowaway_camouflage_textures"); }

            @Override
            public void reload(ResourceManager resources) {
                var textures = MinecraftClient.getInstance().getTextureManager();
                SKINS.values().forEach(textures::destroyTexture);
                SKINS.clear();
            }
        });
    }

    public static boolean disguised(AbstractClientPlayerEntity player) {
        return SparkDlcServerConnection.isConfirmedServer() && StowawaySkills.isCamouflaged(player);
    }

    public static Identifier texture(AbstractClientPlayerEntity player, Identifier original) {
        if (!disguised(player)) return original;
        var camouflage = StowawayPlayerComponent.KEY.get(player).camouflage();
        if (camouflage == null) return original;
        var model = MinecraftClient.getInstance().getBlockRenderManager().getModel(camouflage.block());
        var quads = model.getQuads(camouflage.block(), camouflage.face(), Random.create(0));
        Sprite sprite = quads.isEmpty()
                ? model.getQuads(camouflage.block(), null, Random.create(0)).stream()
                        .filter(quad -> quad.getFace() == camouflage.face())
                        .map(BakedQuad::getSprite).findFirst().orElseGet(model::getParticleSprite)
                : quads.getFirst().getSprite();
        boolean slim = player.getSkinTextures().model() == SkinTextures.Model.SLIM;
        var contents = sprite.getContents();
        return SKINS.computeIfAbsent(new SkinKey(contents.getId(), slim), key -> createSkin(contents, slim));
    }

    private static Identifier createSkin(SpriteContents sprite, boolean slim) {
        NativeImage image = ((StowawaySpriteImageAccessor) sprite).sparkdlc$getImage();
        int frameWidth = sprite.getWidth();
        int frameHeight = sprite.getHeight();
        var skin = new NativeImage(64, 64, true);
        paintBox(skin, image, frameWidth, frameHeight, 0, 0, 8, 8, 8);
        paintBox(skin, image, frameWidth, frameHeight, 16, 16, 8, 12, 4);
        paintBox(skin, image, frameWidth, frameHeight, 0, 16, 4, 12, 4);
        paintBox(skin, image, frameWidth, frameHeight, 16, 48, 4, 12, 4);
        paintBox(skin, image, frameWidth, frameHeight, 40, 16, slim ? 3 : 4, 12, 4);
        paintBox(skin, image, frameWidth, frameHeight, 32, 48, slim ? 3 : 4, 12, 4);
        return MinecraftClient.getInstance().getTextureManager()
                .registerDynamicTexture("sparkdlc_stowaway", new NativeImageBackedTexture(skin));
    }

    /** The six rectangles of a Minecraft skin cuboid receive the full selected block face.
     * Minecraft 皮肤立方体的六个贴图矩形各自映射被选中的完整方块面。 */
    private static void paintBox(NativeImage skin, NativeImage image, int frameWidth, int frameHeight,
                                 int x, int y, int width, int height, int depth) {
        paintFace(skin, image, frameWidth, frameHeight, x + depth, y, width, depth);
        paintFace(skin, image, frameWidth, frameHeight, x + depth + width, y, width, depth);
        paintFace(skin, image, frameWidth, frameHeight, x, y + depth, depth, height);
        paintFace(skin, image, frameWidth, frameHeight, x + depth, y + depth, width, height);
        paintFace(skin, image, frameWidth, frameHeight, x + depth + width, y + depth, depth, height);
        paintFace(skin, image, frameWidth, frameHeight, x + 2 * depth + width, y + depth, width, height);
    }

    private static void paintFace(NativeImage skin, NativeImage image, int frameWidth, int frameHeight,
                                  int x, int y, int width, int height) {
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                int color = image.getColor((2 * column + 1) * frameWidth / (2 * width),
                        (2 * row + 1) * frameHeight / (2 * height));
                skin.setColor(x + column, y + row, overWhite(color));
            }
        }
    }

    static int overWhite(int color) {
        int alpha = color >>> 24;
        int result = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            int channel = (color >>> shift) & 0xFF;
            result |= ((channel * alpha + 255 * (255 - alpha) + 127) / 255) << shift;
        }
        return result;
    }
}

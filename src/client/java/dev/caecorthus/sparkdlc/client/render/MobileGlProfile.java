package dev.caecorthus.sparkdlc.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.caecorthus.sparkdlc.SparkDLC;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.util.List;
import java.util.Locale;

/**
 * Whether this game runs where drawing beyond the plain GUI path cannot be trusted: an Android launcher, or a GL
 * translation layer over OpenGL ES. There a pass can draw nothing without one exception or GL error (Sodium asks for
 * a no-error GL context; a texture can be silently incomplete), so error checks cannot catch it and a feature has to
 * choose its simple drawing up front. Two features ask: the BEAR smoke setting's {@code AUTO} picks the billboards
 * over the GPU ray march (2026-11-24, a phone player saw through smoke), and the round-start role card writes the role
 * name at normal size instead of matrix-scaled (2026-11-27, a phone drew every line of the card but the 2x name).
 * Decided once, on the render thread, from the process environment and the {@code GL_RENDERER} / {@code GL_VERSION}
 * strings.
 * 判断本游戏是否运行在「普通 GUI 绘制之外的画法不可信」的环境：安卓启动器，或 OpenGL ES 上的 GL 转译层。在那里一次绘制
 * 可能一个异常、一个 GL 错误都不产生就什么也不画（Sodium 会申请无错误 GL 上下文；纹理可能静默地不完整），错误检查抓不到，
 * 功能只能事先选用简单画法。有两处使用：BEAR 烟雾设置的 {@code AUTO} 改用公告板而不是 GPU 光线步进（2026-11-24，一位手机
 * 玩家能看穿烟雾）；开局身份卡用正常字号而不是矩阵放大来写职业名（2026-11-27，一台手机画出了卡片上的每一行，唯独没有 2 倍
 * 的名字）。在渲染线程上依据进程环境以及 {@code GL_RENDERER} / {@code GL_VERSION} 字符串判定一次。
 */
public final class MobileGlProfile {
    /**
     * Lower-case markers of GLES translation layers and mobile GPUs in {@code GL_RENDERER} / {@code GL_VERSION}.
     * {@code GL_RENDERER} / {@code GL_VERSION} 中 GLES 转译层与移动 GPU 的小写标记。
     */
    static final List<String> MOBILE_GL_MARKERS = List.of("opengl es", "gl4es", "mobileglues", "zink", "virgl",
            "angle", "krypton", "ltw", "adreno", "mali", "powervr", "xclipse", "maleoon", "immortalis");

    private static Boolean translated;

    private MobileGlProfile() {
    }

    /**
     * Render thread: true on Android or a GLES-backed GL. Cached after the first call.
     * 渲染线程：安卓或基于 GLES 的 GL 时为 true。首次调用后缓存。
     */
    public static boolean mobileGl() {
        Boolean known = translated;
        if (known != null) {
            return known;
        }
        RenderSystem.assertOnRenderThread();
        String renderer = GL11.glGetString(GL11.GL_RENDERER);
        String version = GL11.glGetString(GL11.GL_VERSION);
        boolean android = android();
        boolean mobile = android || matches(renderer) || matches(version);
        translated = mobile;
        SparkDLC.LOGGER.info("GL device profile: android={}, renderer='{}', version='{}' -> {} "
                        + "(BEAR smoke 'auto' and the role card's name size follow this)",
                android, renderer, version, mobile ? "mobile / GLES, simple drawing" : "desktop GL");
        return mobile;
    }

    /** Whether {@code glString} names a GLES translation layer or a mobile GPU. / 是否指向 GLES 转译层或移动 GPU。 */
    static boolean matches(String glString) {
        if (glString == null) {
            return false;
        }
        String lower = glString.toLowerCase(Locale.ROOT);
        for (String marker : MOBILE_GL_MARKERS) {
            if (lower.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Android launchers run the JVM inside the app process, which inherits {@code ANDROID_ROOT} from zygote.
     * 安卓启动器在应用进程内运行 JVM，该进程从 zygote 继承 {@code ANDROID_ROOT}。
     */
    private static boolean android() {
        try {
            return System.getenv("ANDROID_ROOT") != null || new File("/system/build.prop").isFile();
        } catch (SecurityException exception) {
            return false;
        }
    }
}

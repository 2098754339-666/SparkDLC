package dev.caecorthus.sparkdlc.client.role.civilian.bear.smoke;

import org.lwjgl.opengl.GL11;

/**
 * GL error probe of the BEAR smoke passes (render thread only). Mobile Java Edition launchers run Minecraft on a GL
 * translation layer over OpenGL ES, which usually rejects what the device lacks (3D textures, float render targets,
 * a GLSL feature) with a GL error instead of an exception. The smoke and the outline mask then came out silently
 * empty, so such a player saw straight through smoke, instinct included. {@link #drain()} before a pass and
 * {@link #check(String)} after it turn that error into the pass's own exception path, which fails closed (the
 * billboard smoke, a cleared outline rectangle).
 * BEAR 烟雾各渲染步骤的 GL 错误探针（仅渲染线程）。手机版 Java 启动器通过 OpenGL ES 上的 GL 转译层运行 Minecraft，
 * 设备缺少的功能（3D 纹理、浮点渲染目标、某个 GLSL 特性）通常只产生 GL 错误而不抛异常。烟雾与描边遮罩于是静默地什么都
 * 没画，这样的玩家能直接看穿烟雾，本能也不受影响。步骤前 {@link #drain()}、步骤后 {@link #check(String)} 把这种错误转进
 * 该步骤自己的异常路径，从而失败即遮挡（公告板烟雾、清空描边矩形）。
 */
public final class SmokeGlErrors {
    /** A context with a lost device can report errors forever; stop after this many. / 设备丢失的上下文可能无限报错，读到此数即停。 */
    private static final int MAX_DRAIN = 32;

    private SmokeGlErrors() {
    }

    /**
     * Discards the errors other code left pending, so a later {@link #check} only sees the smoke's own.
     * 丢弃其他代码遗留的错误，使之后的 {@link #check} 只看到烟雾自己的错误。
     */
    public static void drain() {
        for (int i = 0; i < MAX_DRAIN && GL11.glGetError() != GL11.GL_NO_ERROR; i++) {
            // keep reading / 继续读取
        }
    }

    /**
     * The first error raised since {@link #drain()} (the rest are discarded), or {@code GL_NO_ERROR}.
     * 自 {@link #drain()} 以来的第一个错误（其余丢弃），没有时为 {@code GL_NO_ERROR}。
     */
    public static int take() {
        int error = GL11.glGetError();
        if (error != GL11.GL_NO_ERROR) {
            drain();
        }
        return error;
    }

    /**
     * Throws when a GL error was raised since {@link #drain()}; {@code stage} names the pass in the message.
     * 自 {@link #drain()} 以来产生过 GL 错误时抛出异常；{@code stage} 写进消息，指明是哪一步。
     */
    public static void check(String stage) {
        int error = take();
        if (error != GL11.GL_NO_ERROR) {
            throw new IllegalStateException("GL error 0x" + Integer.toHexString(error) + " in BEAR smoke " + stage);
        }
    }
}

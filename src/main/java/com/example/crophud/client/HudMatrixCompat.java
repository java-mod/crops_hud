package com.example.crophud.client;

import com.example.crophud.CropHudMod;
import net.minecraft.client.gui.DrawContext;

import java.lang.reflect.Method;

/**
 * Pushes a translate+scale transform onto {@link DrawContext}'s matrix stack so the HUD card
 * can be rendered at a user-adjustable size, then pops it back off.
 *
 * <p>{@code DrawContext#getMatrices()}'s return type itself changed across the 1.21.4–1.21.11
 * range this mod targets: {@code net.minecraft.client.util.math.MatrixStack} (with
 * {@code push()}/{@code pop()}/{@code scale(float,float,float)}/{@code translate(float,float,float)})
 * pre-1.21.7, replaced by JOML's {@code org.joml.Matrix3x2fStack} (with
 * {@code pushMatrix()}/{@code popMatrix()}/{@code scale(float,float)}/{@code translate(float,float)})
 * from 1.21.7 onward — the same version boundary as {@link HudBackgroundTexture}'s drawTexture
 * split. Calling {@code ctx.getMatrices()} itself is an ordinary compile-time method call (its
 * result is just widened to {@code Object} here since the two versions disagree on the static
 * return type); only the push/pop/scale/translate calls on the result need reflection.</p>
 *
 * <p>{@code MatrixStack} is a {@code net.minecraft.*} class, so its method names need
 * {@link MinecraftReflect}. {@code Matrix3x2fStack} is JOML (an external, unobfuscated
 * library), so its real method names can be looked up directly.</p>
 */
final class HudMatrixCompat {
    private static boolean compatResolved = false;
    private static boolean modern;
    private static Method pushMethod;
    private static Method popMethod;
    private static Method scaleMethod;
    private static Method translateMethod;

    private HudMatrixCompat() {
    }

    /**
     * Pushes translate(x, y) then scale(scale, scale) onto {@code ctx}'s matrix stack.
     * Returns {@code true} if the transform was pushed (the caller MUST call {@link #pop} exactly
     * once), or {@code false} if unsupported on this Minecraft version (nothing was pushed, and
     * the caller should fall back to drawing unscaled).
     */
    static boolean push(DrawContext ctx, float x, float y, float scale) {
        Object matrices = ctx.getMatrices();
        if (!resolveCompat(matrices)) return false;
        boolean pushed = false;
        try {
            pushMethod.invoke(matrices);
            pushed = true;
            if (modern) {
                translateMethod.invoke(matrices, x, y);
                scaleMethod.invoke(matrices, scale, scale);
            } else {
                translateMethod.invoke(matrices, x, y, 0.0f);
                scaleMethod.invoke(matrices, scale, scale, 1.0f);
            }
            return true;
        } catch (Exception e) {
            CropHudMod.LOGGER.error("Failed to apply HUD scale transform", e);
            // 일부만 적용된 변환이 남지 않도록 push했다면 되돌린다.
            if (pushed) {
                try {
                    popMethod.invoke(matrices);
                } catch (Exception ignored) {
                }
            }
            return false;
        }
    }

    /** Pops the transform pushed by a successful {@link #push}. */
    static void pop(DrawContext ctx) {
        try {
            popMethod.invoke(ctx.getMatrices());
        } catch (Exception e) {
            CropHudMod.LOGGER.error("Failed to pop HUD scale transform", e);
        }
    }

    /**
     * 실제 getMatrices() 반환 객체의 타입으로 API를 고른다. JOML의 Matrix3x2fStack 클래스는
     * 1.21.4/1.21.5에도 들어 있어서 "클래스가 있나"만 보면 구버전을 신버전으로 잘못 판정해
     * 크기 변환이 조용히 실패했다.
     */
    private static boolean resolveCompat(Object matrices) {
        if (compatResolved) return pushMethod != null;
        compatResolved = true;

        try {
            Class<?> modernClass = Class.forName("org.joml.Matrix3x2fStack");
            if (modernClass.isInstance(matrices)) {
                resolveModern();
                modern = true;
                return true;
            }
        } catch (Exception ignored) {
            CropHudMod.LOGGER.info("Matrix3x2fStack-based HUD scaling unavailable; trying legacy MatrixStack API");
        }

        try {
            resolveLegacy();
            modern = false;
            return true;
        } catch (Exception e) {
            CropHudMod.LOGGER.warn("HUD scale adjustment is not supported on this Minecraft version", e);
            return false;
        }
    }

    /** 1.21.7+: {@code org.joml.Matrix3x2fStack} — unobfuscated, real names usable directly. */
    private static void resolveModern() throws Exception {
        Class<?> stackClass = Class.forName("org.joml.Matrix3x2fStack");
        pushMethod = stackClass.getMethod("pushMatrix");
        popMethod = stackClass.getMethod("popMatrix");
        scaleMethod = stackClass.getMethod("scale", float.class, float.class);
        translateMethod = stackClass.getMethod("translate", float.class, float.class);
    }

    /** Pre-1.21.7: {@code net.minecraft.client.util.math.MatrixStack} (intermediary {@code class_4587}). */
    private static void resolveLegacy() throws Exception {
        Class<?> stackClass = MinecraftReflect.resolveClass(
                "net.minecraft.client.util.math.MatrixStack", "net.minecraft.class_4587");
        String pushName = MinecraftReflect.mapMethodName("net.minecraft.class_4587", "method_22903", "()V");
        String popName = MinecraftReflect.mapMethodName("net.minecraft.class_4587", "method_22909", "()V");
        String scaleName = MinecraftReflect.mapMethodName("net.minecraft.class_4587", "method_22905", "(FFF)V");
        String translateName = MinecraftReflect.mapMethodName("net.minecraft.class_4587", "method_46416", "(FFF)V");

        pushMethod = stackClass.getMethod(pushName);
        popMethod = stackClass.getMethod(popName);
        scaleMethod = stackClass.getMethod(scaleName, float.class, float.class, float.class);
        translateMethod = stackClass.getMethod(translateName, float.class, float.class, float.class);
    }
}

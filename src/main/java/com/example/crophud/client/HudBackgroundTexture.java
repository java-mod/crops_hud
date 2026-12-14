package com.example.crophud.client;

import com.example.crophud.CropHudMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
//#if >=26.3
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
//#else
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
//#endif
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#if >=26.4
import net.minecraft.client.renderer.texture.TextureResources;
//#else
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
//#endif
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

/**
 * config/crophud/background.png 를 읽어 HUD 카드 배경으로 그린다.
 * 파일이 바뀌면(수정 시각 비교) 다시 읽는다.
 */
final class HudBackgroundTexture {
    private static final Identifier TEXTURE_ID = Identifier.fromNamespaceAndPath("crophud", "custom_background");
    private static final Path IMAGE_PATH = FabricLoader.getInstance().getConfigDir()
            .resolve(CropHudMod.MOD_ID).resolve("background.png");

    //#if >=26.4
    // 26.4부터는 텍스처 관리자에 올리지 않고 GPU 텍스처를 직접 들고 그린다.
    private static TextureResources loadedTexture;
    //#else
    private static DynamicTexture loadedTexture;
    //#endif
    private static int imageWidth;
    private static int imageHeight;
    private static FileTime loadedMtime;
    private static final long CHECK_INTERVAL_MS = 1000L;
    private static long lastCheckMs = Long.MIN_VALUE;
    private static boolean lastResult;

    private static volatile String lastError;

    private HudBackgroundTexture() {
    }

    static boolean isAvailable() {
        return ensureLoaded();
    }

    static String lastError() {
        return lastError;
    }

    static void draw(GuiGraphicsExtractor ctx, int x, int y, int width, int height) {
        if (!isAvailable()) return;
        try {
            //#if >=26.4
            ctx.blit(loadedTexture.textureView(), loadedTexture.sampler(), x, y, x + width, y + height, 0.0f, 1.0f, 0.0f, 1.0f);
            //#else
            ctx.blit(RenderPipelines.GUI_TEXTURED, TEXTURE_ID, x, y, 0.0f, 0.0f, width, height,
                    imageWidth, imageHeight, imageWidth, imageHeight, 0xFFFFFFFF);
            //#endif
            lastError = null;
        } catch (Exception e) {
            CropHudMod.LOGGER.error("Failed to draw custom HUD background image", e);
            lastError = "draw failed: " + describe(e);
        }
    }

    private static String describe(Throwable t) {
        Throwable cause = t.getCause() != null ? t.getCause() : t;
        String message = cause.getMessage();
        return cause.getClass().getSimpleName() + (message != null ? ": " + message : "");
    }

    /** 이미지를 새로 만든 직후 호출해 다음 프레임에 바로 다시 읽게 한다. */
    static void invalidate() {
        lastCheckMs = Long.MIN_VALUE;
    }

    /** 파일 상태 확인은 매 프레임이 아니라 일정 간격마다만 한다. */
    private static boolean ensureLoaded() {
        long now = net.minecraft.util.Util.getMillis();
        if (lastCheckMs != Long.MIN_VALUE && now - lastCheckMs < CHECK_INTERVAL_MS) {
            return lastResult;
        }
        lastCheckMs = now;
        lastResult = checkAndLoad();
        return lastResult;
    }

    private static boolean checkAndLoad() {
        if (!Files.exists(IMAGE_PATH)) {
            unload();
            loadedMtime = null;
            return false;
        }
        try {
            FileTime mtime = Files.getLastModifiedTime(IMAGE_PATH);
            if (mtime.equals(loadedMtime)) {
                return loadedTexture != null;
            }
            load(mtime);
            return loadedTexture != null;
        } catch (IOException e) {
            CropHudMod.LOGGER.error("Failed to read custom HUD background image at {}", IMAGE_PATH, e);
            lastError = "read failed: " + describe(e);
            return false;
        }
    }

    private static void load(FileTime mtime) {
        NativeImage image;
        try (InputStream in = Files.newInputStream(IMAGE_PATH)) {
            image = NativeImage.read(in);
        } catch (Exception e) {
            CropHudMod.LOGGER.error("Failed to decode custom HUD background image at {}", IMAGE_PATH, e);
            unload();
            loadedMtime = mtime;
            lastError = "decode failed: " + describe(e);
            return;
        }

        try {
            //#if >=26.4
            int width = image.getWidth();
            int height = image.getHeight();
            // 3배로 미리 키워 둔 이미지를 부드럽게 줄여 그리도록 선형 필터를 쓴다. GPU로 올린 뒤 원본 이미지는 닫는다.
            TextureResources texture = TextureResources.from2dImage(() -> "crophud custom background", image,
                    RenderSystem.getSamplerCache().getSampler(
                            AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                            FilterMode.LINEAR, FilterMode.LINEAR, false));
            image.close();

            unload();
            loadedTexture = texture;
            imageWidth = width;
            imageHeight = height;
            loadedMtime = mtime;
            lastError = null;
            //#else
            DynamicTexture texture = new DynamicTexture(() -> "crophud custom background", image) {
                {
                    // 3배로 미리 키워 둔 이미지를 부드럽게 줄여 그리도록 선형 필터를 쓴다.
                    this.sampler = RenderSystem.getSamplerCache().getSampler(
                            AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                            FilterMode.LINEAR, FilterMode.LINEAR, false);
                }
            };
            texture.upload();
            Minecraft.getInstance().getTextureManager().register(TEXTURE_ID, texture);

            unload();
            loadedTexture = texture;
            imageWidth = image.getWidth();
            imageHeight = image.getHeight();
            loadedMtime = mtime;
            lastError = null;
            //#endif
        } catch (Exception e) {
            CropHudMod.LOGGER.error("Failed to register custom HUD background image", e);
            image.close();
            loadedMtime = mtime;
            lastError = "register failed: " + describe(e);
        }
    }

    private static void unload() {
        if (loadedTexture != null) {
            loadedTexture.close();
        }
        loadedTexture = null;
    }
}

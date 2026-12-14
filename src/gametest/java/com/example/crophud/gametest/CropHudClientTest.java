package com.example.crophud.gametest;

import com.example.crophud.CropHudMod;
import com.example.crophud.client.ClientSessionState;
import com.example.crophud.client.HudEditScreen;
import com.example.crophud.hud.HudAnchor;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.math.BigDecimal;

/** 실제 클라이언트에서 HUD 카드와 편집 화면이 그려지는지 스크린샷으로 확인한다. */
@SuppressWarnings("UnstableApiUsage")
public final class CropHudClientTest implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(40);

            context.runOnClient(client -> ClientSessionState.update(
                    754_000L, 1234, new BigDecimal("98765"), HudAnchor.TOP_RIGHT, true,
                    "minecraft:carrot", 7, ""));
            context.waitTicks(2);
            context.takeScreenshot("hud-active");

            context.runOnClient(client -> CropHudMod.hudPositionStore().setHudScalePercent(150));
            context.waitTicks(2);
            context.takeScreenshot("hud-scaled");

            context.runOnClient(client -> {
                CropHudMod.hudPositionStore().setHudScalePercent(100);
                client.gui.setScreen(new HudEditScreen());
            });
            context.waitTicks(3);
            context.takeScreenshot("hud-editor");

            context.runOnClient(client -> client.gui.setScreen(null));
            context.waitTicks(2);

            // 사용자 배경 이미지(config/crophud/background.png). 26.4부터 텍스처를 올리는 방식이 달라 따로 확인한다.
            writeBackgroundImage();
            context.runOnClient(client -> {
                CropHudMod.hudPositionStore().setShowBackground(true);
                CropHudMod.hudPositionStore().setUseImageBackground(true);
            });
            context.waitTicks(40);
            context.takeScreenshot("hud-image-background");
            context.runOnClient(client -> CropHudMod.hudPositionStore().setUseImageBackground(false));
            context.waitTicks(2);
        }
    }

    /** 왼쪽은 빨강, 오른쪽은 파랑으로 바뀌는 반투명 그림을 배경 파일로 쓴다. */
    private static void writeBackgroundImage() {
        int w = 240;
        int h = 120;
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 255 * (w - x) / w;
                int b = 255 * x / w;
                image.setRGB(x, y, 0xC0000000 | (r << 16) | (y * 2 % 256) << 8 | b);
            }
        }
        try {
            java.nio.file.Path path = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir()
                    .resolve(CropHudMod.MOD_ID).resolve("background.png");
            java.nio.file.Files.createDirectories(path.getParent());
            javax.imageio.ImageIO.write(image, "png", path.toFile());
        } catch (java.io.IOException e) {
            throw new AssertionError("배경 그림을 쓰지 못했습니다", e);
        }
    }
}

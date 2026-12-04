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
        }
    }
}

package com.example.crophud.client;

import com.example.crophud.CropHudMod;
import com.example.crophud.command.ClientCommandAliasNormalizer;
import com.example.crophud.update.UpdateChecker;
import com.example.crophud.command.CropPriceCommand;
import com.example.crophud.command.HudCommand;
import com.example.crophud.hud.HudAnchor;
import com.example.crophud.hud.HudPositionStore;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class CropHudClientMod implements ClientModInitializer {

    private static final Identifier HUD_LAYER_ID = Identifier.fromNamespaceAndPath("crophud", "session_hud");
    private static final KeyMapping.Category EDITOR_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("crophud", "main"));

    // 레이아웃 상수 — HudEditScreen에서도 쓴다.
    static final int HUD_MARGIN  = 8;
    static final int CARD_HEIGHT = HudRenderer.CARD_HEIGHT;

    /** Keybinding that opens the HUD position editor. Unbound by default. */
    public static KeyMapping OPEN_EDITOR_KEY;

    @Override
    public void onInitializeClient() {
        CropHudMod.initializeClient();

        OPEN_EDITOR_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crophud.open_editor",
                InputConstants.UNKNOWN.getValue(), EDITOR_CATEGORY));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            CropPriceCommand.register(dispatcher);
            HudCommand.register(dispatcher);
        });

        ClientSendMessageEvents.MODIFY_COMMAND.register(ClientCommandAliasNormalizer::normalize);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            CropHudMod.tracker().reset();
            CropHudMod.hudPositionStore().flush();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> CropHudMod.hudPositionStore().flush());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> UpdateChecker.checkAsync(client));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CropHudMod.hudPositionStore().tick(System.currentTimeMillis());
            while (OPEN_EDITOR_KEY.consumeClick()) {
                if (client.player != null && !(client.gui.screen() instanceof HudEditScreen)) {
                    client.gui.setScreen(new HudEditScreen());
                }
            }
        });

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_LAYER_ID,
                //#if >=26.4
                context -> renderHud(context));
                //#else
                (context, tickCounter) -> renderHud(context));
                //#endif
    }

    private static void renderHud(GuiGraphicsExtractor drawContext) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        // 편집 화면이 열려 있으면 그쪽에서 미리보기를 그리므로 겹쳐 그리지 않는다.
        if (client.gui.screen() instanceof HudEditScreen) return;

        int cardWidth = HudRenderer.cardWidth(client);
        float scale = CropHudMod.hudPositionStore().getHudScale();
        int scaledWidth  = Math.round(cardWidth * scale);
        int scaledHeight = Math.round(CARD_HEIGHT * scale);
        int[] pos = resolvePosition(drawContext.guiWidth(), drawContext.guiHeight(), scaledWidth, scaledHeight);
        HudRenderer.drawScaled(drawContext, pos[0], pos[1], cardWidth, scale);
    }

    /** 현재 내용에 맞는 카드 폭. */
    static int computeCardWidth(Minecraft client) {
        return HudRenderer.cardWidth(client);
    }

    /** (x, y)에 카드를 scale배로 그린다. */
    static void renderHudCardScaled(GuiGraphicsExtractor ctx, int x, int y, int cardWidth, float scale) {
        HudRenderer.drawScaled(ctx, x, y, cardWidth, scale);
    }

    // -------------------------------------------------------------------------
    // Position resolution
    // -------------------------------------------------------------------------

    static int[] resolvePosition(int screenW, int screenH, int cardW, int cardH) {
        HudPositionStore store = CropHudMod.hudPositionStore();
        if (store.isCustom()) {
            int x = clamp(store.getCustomX(), 0, screenW - cardW);
            int y = clamp(store.getCustomY(), 0, screenH - cardH);
            return new int[]{x, y};
        }
        return new int[]{
                resolveAnchorX(store.getAnchor(), screenW, cardW),
                resolveAnchorY(store.getAnchor(), screenH, cardH)
        };
    }

    static int resolveAnchorX(HudAnchor anchor, int screenW, int cardW) {
        return switch (anchor) {
            case TOP_RIGHT, BOTTOM_RIGHT            -> screenW - cardW - HUD_MARGIN;
            case CENTER, CENTER_TOP, CENTER_BOTTOM  -> (screenW - cardW) / 2;
            default                                 -> HUD_MARGIN;
        };
    }

    static int resolveAnchorY(HudAnchor anchor, int screenH, int cardH) {
        return switch (anchor) {
            case BOTTOM_LEFT, BOTTOM_RIGHT, CENTER_BOTTOM -> screenH - cardH - HUD_MARGIN;
            case CENTER                                    -> (screenH - cardH) / 2;
            case CENTER_TOP                               -> HUD_MARGIN;
            default                                       -> HUD_MARGIN;
        };
    }

    static Item currentCrop() {
        // Locked crop takes priority — show it immediately even before any harvest occurs.
        String lockedId = ClientSessionState.lockedCropId();
        if (lockedId != null && !lockedId.isBlank()) {
            Identifier parsed = Identifier.tryParse(lockedId);
            if (parsed != null && BuiltInRegistries.ITEM.containsKey(parsed)) {
                return BuiltInRegistries.ITEM.getValue(parsed);
            }
        }
        String id = ClientSessionState.currentCropId();
        if (id == null || id.isBlank()) return null;
        Identifier parsed = Identifier.tryParse(id);
        if (parsed == null || !BuiltInRegistries.ITEM.containsKey(parsed)) return null;
        return BuiltInRegistries.ITEM.getValue(parsed);
    }

    static String formatDuration(long millis) {
        long total   = Math.max(0L, millis / 1000L);
        long hours   = total / 3600L;
        long minutes = (total % 3600L) / 60L;
        long seconds = total % 60L;
        return hours > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
                : String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    static String formatDecimal(BigDecimal value) {
        DecimalFormatSymbols sym = DecimalFormatSymbols.getInstance(Locale.ROOT);
        DecimalFormat fmt = new DecimalFormat("#,##0.##", sym);
        fmt.setMinimumFractionDigits(0);
        fmt.setMaximumFractionDigits(2);
        return fmt.format(value);
    }

    static String formatInteger(BigDecimal value) {
        DecimalFormatSymbols sym = DecimalFormatSymbols.getInstance(Locale.ROOT);
        DecimalFormat fmt = new DecimalFormat("#,##0", sym);
        fmt.setMaximumFractionDigits(0);
        fmt.setRoundingMode(java.math.RoundingMode.DOWN);
        return fmt.format(value);
    }

    static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}

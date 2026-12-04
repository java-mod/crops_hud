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

    // Layout constants — package-visible so HudEditScreen can use them.
    static final int HUD_MARGIN       = 8;
    static final int CARD_HEIGHT      = 76;   // 5 data rows × 10px + header 26px
    private static final int CARD_PADDING_X = 6;
    private static final int CARD_PADDING_Y = 5;
    private static final int ROW_GAP        = 10;
    private static final int HUD_LABEL_COLOR = 0xFFD9C3D6;

    /** Keybinding that opens the HUD position editor. Unbound by default. */
    public static KeyMapping OPEN_EDITOR_KEY;

    @Override
    public void onInitializeClient() {
        CropHudMod.initializeClient();

        OPEN_EDITOR_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.crophud.open_editor",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), EDITOR_CATEGORY));

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            CropPriceCommand.register(dispatcher);
            HudCommand.register(dispatcher);
        });

        ClientSendMessageEvents.MODIFY_COMMAND.register(ClientCommandAliasNormalizer::normalize);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CropHudMod.tracker().reset());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> UpdateChecker.checkAsync(client));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_EDITOR_KEY.consumeClick()) {
                if (client.player != null && !(client.gui.screen() instanceof HudEditScreen)) {
                    client.gui.setScreen(new HudEditScreen());
                }
            }
        });

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_LAYER_ID,
                (context, tickCounter) -> renderHud(context));
    }

    private static void renderHud(GuiGraphicsExtractor drawContext) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        // While the editor is open it renders its own live preview — skip the overlay.
        if (client.gui.screen() instanceof HudEditScreen) return;

        int cardWidth = computeCardWidth(client);
        float scale = CropHudMod.hudPositionStore().getHudScale();
        int scaledWidth  = Math.round(cardWidth * scale);
        int scaledHeight = Math.round(CARD_HEIGHT * scale);
        int[] pos = resolvePosition(drawContext.guiWidth(), drawContext.guiHeight(), scaledWidth, scaledHeight);
        renderHudCardScaled(drawContext, pos[0], pos[1], cardWidth, CARD_HEIGHT, scale);
    }

    /** (x, y)에 카드를 scale배로 그린다. cardWidth/cardHeight는 확대 전 논리 크기. */
    static void renderHudCardScaled(GuiGraphicsExtractor ctx, int x, int y, int cardWidth, int cardHeight, float scale) {
        if (scale == 1.0f) {
            renderHudCard(ctx, x, y, cardWidth, cardHeight);
            return;
        }
        ctx.pose().pushMatrix();
        ctx.pose().translate(x, y);
        ctx.pose().scale(scale, scale);
        renderHudCard(ctx, 0, 0, cardWidth, cardHeight);
        ctx.pose().popMatrix();
    }

    // -------------------------------------------------------------------------
    // Package-accessible helpers (used by HudEditScreen)
    // -------------------------------------------------------------------------

    /**
     * Returns the card width required to fit the current HUD content.
     */
    static int computeCardWidth(Minecraft client) {
        Component cropLabel    = Component.translatable("crophud.hud.crop_label");
        Component unitsLabel   = Component.translatable("crophud.hud.units_label");
        Component specialLabel = Component.translatable("crophud.hud.special_label");
        Component activeLabel  = Component.translatable("crophud.hud.active_label");
        Component valueLabel   = Component.translatable("crophud.hud.value_label");
        Component title        = Component.translatable("crophud.hud.title");
        Component statusText   = Component.translatable(ClientSessionState.active()
                ? "crophud.hud.status.active" : "crophud.hud.status.paused");

        Item cwCrop    = currentCrop();
        Component cropVal   = cwCrop != null
                ? new ItemStack(cwCrop).getHoverName()
                : Component.translatable("crophud.hud.crop_empty");
        Component unitsVal   = Component.literal(String.valueOf(ClientSessionState.harvestedUnits()));
        Component specialVal = Component.literal(String.valueOf(ClientSessionState.specialDrops()));
        Component activeVal  = Component.literal(formatDuration(ClientSessionState.activeMillis()));
        Component valueVal   = Component.literal(formatInteger(ClientSessionState.totalValue()));

        int labelW = Math.max(
                Math.max(client.font.width(cropLabel),
                         client.font.width(unitsLabel)),
                Math.max(client.font.width(specialLabel),
                        Math.max(client.font.width(activeLabel),
                                 client.font.width(valueLabel))));

        int titleW  = client.font.width(title);
        int statusW = client.font.width(statusText) + 10;
        int rowsW = Math.max(
                rowWidth(client, cropVal,    false, labelW),
                Math.max(rowWidth(client, unitsVal,   false, labelW),
                        Math.max(rowWidth(client, specialVal, false, labelW),
                                Math.max(rowWidth(client, activeVal, false, labelW),
                                         rowWidth(client, valueVal,  false, labelW)))));

        return Math.max(titleW + statusW + 12, rowsW) + (CARD_PADDING_X * 2);
    }

    /**
     * Draws the HUD card at the given (x, y).
     * Called by both the live renderer and the editor screen for its live preview.
     */
    static void renderHudCard(GuiGraphicsExtractor ctx, int x, int y, int cardWidth, int cardHeight) {
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;

        // --- Gather display values ---
        String time       = formatDuration(ClientSessionState.activeMillis());
        String value      = formatInteger(ClientSessionState.totalValue());
        int    specials   = ClientSessionState.specialDrops();
        Component statusText   = Component.translatable(ClientSessionState.active()
                ? "crophud.hud.status.active" : "crophud.hud.status.paused");

        Item crop     = currentCrop();
        Component cropVal  = crop != null
                ? new ItemStack(crop).getHoverName()
                : Component.translatable("crophud.hud.crop_empty");

        Component title        = Component.translatable("crophud.hud.title");
        Component cropLabel    = Component.translatable("crophud.hud.crop_label");
        Component unitsLabel   = Component.translatable("crophud.hud.units_label");
        Component unitsVal     = Component.literal(String.valueOf(ClientSessionState.harvestedUnits()));
        Component specialLabel = Component.translatable("crophud.hud.special_label");
        Component specialVal   = Component.literal(String.valueOf(specials));
        Component activeLabel  = Component.translatable("crophud.hud.active_label");
        Component activeVal    = Component.literal(time);
        Component valueLabel   = Component.translatable("crophud.hud.value_label");
        Component valueVal     = Component.literal(value);

        int labelW  = Math.max(
                Math.max(client.font.width(cropLabel),
                         client.font.width(unitsLabel)),
                Math.max(client.font.width(specialLabel),
                        Math.max(client.font.width(activeLabel),
                                 client.font.width(valueLabel))));
        int statusW = client.font.width(statusText) + 10;

        // --- Draw card background (skipped when user has disabled it) ---
        HudPositionStore store = CropHudMod.hudPositionStore();
        if (store.isShowBackground()) {
            if (store.isUseImageBackground() && HudBackgroundTexture.isAvailable()) {
                HudBackgroundTexture.draw(ctx, x, y, cardWidth, cardHeight);
            } else {
                int rgb        = store.getBackgroundColor() & 0xFFFFFF;
                int alpha      = Math.round(store.getBackgroundOpacity() / 100f * 255);
                int innerAlpha = Math.min(255, alpha + 23);
                int outerColor = (alpha << 24) | rgb;
                int innerColor = (innerAlpha << 24) | brighten(rgb, 10);
                ctx.fill(x,     y,     x + cardWidth, y + cardHeight, outerColor);
                ctx.fill(x + 2, y + 2, x + cardWidth - 2, y + cardHeight - 2, innerColor);
                ctx.fill(x,     y,     x + cardWidth, y + 3,          0xEFA9D7D0);
                ctx.fill(x + CARD_PADDING_X, y + 19,
                         x + cardWidth - CARD_PADDING_X, y + 20, 0x55FFEAF6);
            }
        }

        // --- Status badge ---
        int statusX  = x + cardWidth - CARD_PADDING_X - statusW;
        int statusY  = y + 5;
        int statusBg = ClientSessionState.active() ? 0xD86ABF9E : 0xD8E2B6A6;
        int statusFg = ClientSessionState.active() ? 0xFFF8FFFB : 0xFF5A3D35;
        ctx.fill(statusX, statusY, statusX + statusW, statusY + 9, statusBg);

        // --- Title & status text ---
        int textX  = x + CARD_PADDING_X;
        int titleY = y + CARD_PADDING_Y;
        ctx.text(client.font, title,      textX,       titleY,      0xFFFDF7FF, true);
        ctx.text(client.font, statusText, statusX + 4, statusY + 1, statusFg,   false);

        // --- Data rows ---
        int r = y + 23;
        // Row 0 — 작물
        drawRow(ctx, client, cropLabel,    cropVal,   null, textX, r,              HUD_LABEL_COLOR, 0xFFFDF7FF, labelW);
        // Row 1 — 수확량
        drawRow(ctx, client, unitsLabel,   unitsVal,  null, textX, r + ROW_GAP,    HUD_LABEL_COLOR, 0xFFE7F4FF, labelW);
        // Row 2 — 특수 드랍  (highlighted in amber when > 0)
        int specialColor = specials > 0 ? 0xFFFFD080 : 0xFFE7F4FF;
        drawRow(ctx, client, specialLabel, specialVal, null, textX, r + ROW_GAP * 2, HUD_LABEL_COLOR, specialColor, labelW);
        // Row 3 — 활성 시간
        drawRow(ctx, client, activeLabel,  activeVal,  null, textX, r + ROW_GAP * 3, HUD_LABEL_COLOR, 0xFFFFF1B8, labelW);
        // Row 4 — 예상 수익
        drawRow(ctx, client, valueLabel,   valueVal,   null, textX, r + ROW_GAP * 4, HUD_LABEL_COLOR, 0xFFB7FF9C, labelW);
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

    // -------------------------------------------------------------------------
    // Private drawing helpers
    // -------------------------------------------------------------------------

    private static int rowWidth(Minecraft client, Component value, boolean withIcon, int labelW) {
        return labelW + 14 + client.font.width(value) + (withIcon ? 18 : 0);
    }

    private static void drawRow(GuiGraphicsExtractor ctx, Minecraft client,
                                Component label, Component value, Item iconItem,
                                int x, int y, int labelColor, int valueColor, int labelW) {
        ctx.text(client.font, label, x, y, labelColor, false);
        int valueX = x + labelW + 14;
        if (iconItem != null) {
            ctx.item(new ItemStack(iconItem), valueX, y - 4);
            valueX += 18;
        }
        ctx.text(client.font, value, valueX, y, valueColor, false);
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

    /** Adds {@code amount} to each RGB channel of {@code rgb} (0xRRGGBB), clamped to 255. */
    private static int brighten(int rgb, int amount) {
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + amount);
        int g = Math.min(255, ((rgb >> 8)  & 0xFF) + amount);
        int b = Math.min(255, (rgb         & 0xFF) + amount);
        return (r << 16) | (g << 8) | b;
    }

    static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}

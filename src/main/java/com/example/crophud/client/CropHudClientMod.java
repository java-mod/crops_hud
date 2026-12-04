package com.example.crophud.client;

import com.example.crophud.CropHudMod;
import com.example.crophud.command.ClientCommandAliasNormalizer;
import com.example.crophud.update.UpdateChecker;
import com.example.crophud.command.CropPriceCommand;
import com.example.crophud.command.HudCommand;
import com.example.crophud.hud.HudAnchor;
import com.example.crophud.hud.HudPositionStore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.math.BigDecimal;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public class CropHudClientMod implements ClientModInitializer {

    private static final Identifier HUD_LAYER_ID = Identifier.of("crophud", "session_hud");

    // Layout constants — package-visible so HudEditScreen can use them.
    static final int HUD_MARGIN       = 8;
    static final int CARD_HEIGHT      = 76;   // 5 data rows × 10px + header 26px
    private static final int CARD_PADDING_X = 6;
    private static final int CARD_PADDING_Y = 5;
    private static final int ROW_GAP        = 10;
    private static final int HUD_LABEL_COLOR = 0xFFD9C3D6;

    /** Keybinding that opens the HUD position editor. Unbound by default. */
    public static KeyBinding OPEN_EDITOR_KEY;

    // -------------------------------------------------------------------------
    // Initialization
    // -------------------------------------------------------------------------

    @Override
    public void onInitializeClient() {
        CropHudMod.initializeClient();

        OPEN_EDITOR_KEY = KeyBindingHelper.registerKeyBinding(createOpenEditorKeyBinding());

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            CropPriceCommand.register(dispatcher);
            HudCommand.register(dispatcher);
        });

        ClientSendMessageEvents.MODIFY_COMMAND.register(ClientCommandAliasNormalizer::normalize);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> CropHudMod.tracker().reset());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> UpdateChecker.checkAsync(client));

        // Open the HUD editor when the keybinding is pressed.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_EDITOR_KEY.wasPressed()) {
                if (client.player != null && !(client.currentScreen instanceof HudEditScreen)) {
                    client.setScreen(new HudEditScreen());
                }
            }
        });

        registerHudRendererCompat();
    }

    private static void registerHudRendererCompat() {
        try {
            registerLegacyHudLayer();
            return;
        } catch (Exception ignored) {
            CropHudMod.LOGGER.info("Legacy HUD registration API not available; trying modern API");
        }

        try {
            registerModernHudLayer();
            return;
        } catch (Exception ignored) {
            CropHudMod.LOGGER.info("Modern HUD registration API not available; trying oldest API");
        }

        try {
            registerOldestHudLayer();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to register Crops HUD overlay for this Fabric API version", e);
        }
    }

    private static void registerOldestHudLayer() throws Exception {
        Class<?> callbackClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback");
        Object event = callbackClass.getField("EVENT").get(null);

        // Resolve register() on the public Event API class, not the impl subclass,
        // so Java module access checks do not block the reflective invoke.
        Class<?> eventBaseClass = Class.forName("net.fabricmc.fabric.api.event.Event");
        Method registerMethod = eventBaseClass.getMethod("register", Object.class);
        registerMethod.setAccessible(true);

        Object callback = Proxy.newProxyInstance(
                callbackClass.getClassLoader(),
                new Class[]{callbackClass},
                (proxy, method, args) -> {
                    if (isObjectMethod(method)) return handleObjectMethod(proxy, method, args);
                    renderHud((DrawContext) args[0]);
                    return null;
                }
        );

        registerMethod.invoke(event, callback);
    }

    private static KeyBinding createOpenEditorKeyBinding() {
        try {
            Class<?> categoryClass = findKeyBindingCategoryClass();
            Identifier categoryId = Identifier.of("crophud", "main");
            Object category;

            try {
                Method createMethod = categoryClass.getMethod("create", Identifier.class);
                category = createMethod.invoke(null, categoryId);
            } catch (ReflectiveOperationException ignored) {
                category = categoryClass.getConstructor(Identifier.class).newInstance(categoryId);
            }

            return KeyBinding.class
                    .getConstructor(String.class, InputUtil.Type.class, int.class, categoryClass)
                    .newInstance("key.crophud.open_editor", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category);
        } catch (ReflectiveOperationException ignored) {
            CropHudMod.LOGGER.info("Modern keybinding category API not available; using legacy category string");
        }

        try {
            return KeyBinding.class
                    .getConstructor(String.class, InputUtil.Type.class, int.class, String.class)
                    .newInstance("key.crophud.open_editor", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.crophud");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create editor keybinding for this Minecraft version", e);
        }
    }

    private static Class<?> findKeyBindingCategoryClass() throws ClassNotFoundException {
        for (Class<?> nestedClass : KeyBinding.class.getDeclaredClasses()) {
            boolean hasCreate      = false;
            boolean hasConstructor = false;
            try { nestedClass.getMethod("create", Identifier.class);   hasCreate      = true; } catch (Exception ignored) {}
            try { nestedClass.getConstructor(Identifier.class);        hasConstructor = true; } catch (Exception ignored) {}
            if (hasCreate || hasConstructor) return nestedClass;
        }
        throw new ClassNotFoundException("KeyBinding.Category");
    }

    private static void registerLegacyHudLayer() throws Exception {
        Class<?> callbackClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback");
        Class<?> identifiedLayerClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer");
        Object event = callbackClass.getField("EVENT").get(null);
        // Resolve register() on the public Event API class, not the impl subclass,
        // so Java module access checks do not block the reflective invoke.
        Class<?> eventBaseClass = Class.forName("net.fabricmc.fabric.api.event.Event");
        Method registerMethod = eventBaseClass.getMethod("register", Object.class);
        registerMethod.setAccessible(true);

        Object callback = Proxy.newProxyInstance(
                callbackClass.getClassLoader(),
                new Class[]{callbackClass},
                (proxy, method, args) -> {
                    if (isObjectMethod(method)) {
                        return handleObjectMethod(proxy, method, args);
                    }

                    Object layeredDrawer = args[0];
                    Method attachMethod = findMethod(layeredDrawer.getClass(), "attachLayerBefore", 3);
                    Object chatLayer = identifiedLayerClass.getField("CHAT").get(null);
                    Class<?> hudRendererType = attachMethod.getParameterTypes()[2];
                    Object hudRenderer = createHudRendererProxy(hudRendererType);
                    attachMethod.invoke(layeredDrawer, chatLayer, HUD_LAYER_ID, hudRenderer);
                    return null;
                }
        );

        registerMethod.invoke(event, callback);
    }

    private static void registerModernHudLayer() throws Exception {
        Class<?> registryClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry");
        Class<?> vanillaHudElementsClass = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements");
        Method attachMethod = findMethod(registryClass, "attachElementBefore", 3);
        Object chatLayer = vanillaHudElementsClass.getField("CHAT").get(null);
        Class<?> hudRendererType = attachMethod.getParameterTypes()[2];
        Object hudRenderer = createHudRendererProxy(hudRendererType);
        attachMethod.invoke(null, chatLayer, HUD_LAYER_ID, hudRenderer);
    }

    private static Object createHudRendererProxy(Class<?> hudRendererType) {
        InvocationHandler handler = (proxy, method, args) -> {
            if (isObjectMethod(method)) {
                return handleObjectMethod(proxy, method, args);
            }

            renderHud((DrawContext) args[0]);
            return null;
        };

        return Proxy.newProxyInstance(
                hudRendererType.getClassLoader(),
                new Class[]{hudRendererType},
                handler
        );
    }

    private static Method findMethod(Class<?> type, String name, int parameterCount) throws NoSuchMethodException {
        for (Method method : type.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
                return method;
            }
        }
        throw new NoSuchMethodException("Unable to find method " + name + " on " + type.getName());
    }

    private static boolean isObjectMethod(Method method) {
        return method.getDeclaringClass() == Object.class;
    }

    private static Object handleObjectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "toString" -> proxy.getClass().getName();
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> null;
        };
    }

    // -------------------------------------------------------------------------
    // HUD rendering entry point
    // -------------------------------------------------------------------------

    private static void renderHud(DrawContext drawContext) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;
        // While the editor is open it renders its own live preview — skip the overlay.
        if (client.currentScreen instanceof HudEditScreen) return;

        int cardWidth = computeCardWidth(client);
        float scale = CropHudMod.hudPositionStore().getHudScale();
        int scaledWidth  = Math.round(cardWidth * scale);
        int scaledHeight = Math.round(CARD_HEIGHT * scale);
        int[] pos = resolvePosition(drawContext.getScaledWindowWidth(),
                drawContext.getScaledWindowHeight(), scaledWidth, scaledHeight);
        renderHudCardScaled(drawContext, pos[0], pos[1], cardWidth, CARD_HEIGHT, scale);
    }

    /**
     * Draws the HUD card at (x, y) scaled by {@code scale} around its top-left corner — i.e.
     * (x, y) is where the scaled card's corner ends up, and {@code cardWidth}/{@code cardHeight}
     * are the unscaled logical content size. Falls back to an unscaled draw if this Minecraft
     * version's matrix-stack API isn't supported by {@link HudMatrixCompat} (see its doc).
     */
    static void renderHudCardScaled(DrawContext ctx, int x, int y, int cardWidth, int cardHeight, float scale) {
        if (scale == 1.0f) {
            renderHudCard(ctx, x, y, cardWidth, cardHeight);
            return;
        }
        if (!HudMatrixCompat.push(ctx, x, y, scale)) {
            renderHudCard(ctx, x, y, cardWidth, cardHeight);
            return;
        }
        renderHudCard(ctx, 0, 0, cardWidth, cardHeight);
        HudMatrixCompat.pop(ctx);
    }

    // -------------------------------------------------------------------------
    // Package-accessible helpers (used by HudEditScreen)
    // -------------------------------------------------------------------------

    /**
     * Returns the card width required to fit the current HUD content.
     */
    static int computeCardWidth(MinecraftClient client) {
        Text cropLabel    = Text.translatable("crophud.hud.crop_label");
        Text unitsLabel   = Text.translatable("crophud.hud.units_label");
        Text specialLabel = Text.translatable("crophud.hud.special_label");
        Text activeLabel  = Text.translatable("crophud.hud.active_label");
        Text valueLabel   = Text.translatable("crophud.hud.value_label");
        Text title        = Text.translatable("crophud.hud.title");
        Text statusText   = Text.translatable(ClientSessionState.active()
                ? "crophud.hud.status.active" : "crophud.hud.status.paused");

        Item cwCrop    = currentCrop();
        Text cropVal   = cwCrop != null
                ? new net.minecraft.item.ItemStack(cwCrop).getName()
                : Text.translatable("crophud.hud.crop_empty");
        Text unitsVal   = Text.literal(String.valueOf(ClientSessionState.harvestedUnits()));
        Text specialVal = Text.literal(String.valueOf(ClientSessionState.specialDrops()));
        Text activeVal  = Text.literal(formatDuration(ClientSessionState.activeMillis()));
        Text valueVal   = Text.literal(formatInteger(ClientSessionState.totalValue()));

        int labelW = Math.max(
                Math.max(client.textRenderer.getWidth(cropLabel),
                         client.textRenderer.getWidth(unitsLabel)),
                Math.max(client.textRenderer.getWidth(specialLabel),
                        Math.max(client.textRenderer.getWidth(activeLabel),
                                 client.textRenderer.getWidth(valueLabel))));

        int titleW  = client.textRenderer.getWidth(title);
        int statusW = client.textRenderer.getWidth(statusText) + 10;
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
    static void renderHudCard(DrawContext ctx, int x, int y, int cardWidth, int cardHeight) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;

        // --- Gather display values ---
        String time       = formatDuration(ClientSessionState.activeMillis());
        String value      = formatInteger(ClientSessionState.totalValue());
        int    specials   = ClientSessionState.specialDrops();
        Text statusText   = Text.translatable(ClientSessionState.active()
                ? "crophud.hud.status.active" : "crophud.hud.status.paused");

        Item crop     = currentCrop();
        Text cropVal  = crop != null
                ? new net.minecraft.item.ItemStack(crop).getName()
                : Text.translatable("crophud.hud.crop_empty");

        Text title        = Text.translatable("crophud.hud.title");
        Text cropLabel    = Text.translatable("crophud.hud.crop_label");
        Text unitsLabel   = Text.translatable("crophud.hud.units_label");
        Text unitsVal     = Text.literal(String.valueOf(ClientSessionState.harvestedUnits()));
        Text specialLabel = Text.translatable("crophud.hud.special_label");
        Text specialVal   = Text.literal(String.valueOf(specials));
        Text activeLabel  = Text.translatable("crophud.hud.active_label");
        Text activeVal    = Text.literal(time);
        Text valueLabel   = Text.translatable("crophud.hud.value_label");
        Text valueVal     = Text.literal(value);

        int labelW  = Math.max(
                Math.max(client.textRenderer.getWidth(cropLabel),
                         client.textRenderer.getWidth(unitsLabel)),
                Math.max(client.textRenderer.getWidth(specialLabel),
                        Math.max(client.textRenderer.getWidth(activeLabel),
                                 client.textRenderer.getWidth(valueLabel))));
        int statusW = client.textRenderer.getWidth(statusText) + 10;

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
        ctx.drawText(client.textRenderer, title,      textX,       titleY,      0xFFFDF7FF, true);
        ctx.drawText(client.textRenderer, statusText, statusX + 4, statusY + 1, statusFg,   false);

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

    private static int rowWidth(MinecraftClient client, Text value, boolean withIcon, int labelW) {
        return labelW + 14 + client.textRenderer.getWidth(value) + (withIcon ? 18 : 0);
    }

    private static void drawRow(DrawContext ctx, MinecraftClient client,
                                Text label, Text value, Item iconItem,
                                int x, int y, int labelColor, int valueColor, int labelW) {
        ctx.drawText(client.textRenderer, label, x, y, labelColor, false);
        int valueX = x + labelW + 14;
        if (iconItem != null) {
            ctx.drawItem(new ItemStack(iconItem), valueX, y - 4);
            valueX += 18;
        }
        ctx.drawText(client.textRenderer, value, valueX, y, valueColor, false);
    }

    static Item currentCrop() {
        // Locked crop takes priority — show it immediately even before any harvest occurs.
        String lockedId = ClientSessionState.lockedCropId();
        if (lockedId != null && !lockedId.isBlank()) {
            Identifier parsed = Identifier.tryParse(lockedId);
            if (parsed != null && Registries.ITEM.containsId(parsed)) {
                return Registries.ITEM.get(parsed);
            }
        }
        String id = ClientSessionState.currentCropId();
        if (id == null || id.isBlank()) return null;
        Identifier parsed = Identifier.tryParse(id);
        if (parsed == null || !Registries.ITEM.containsId(parsed)) return null;
        return Registries.ITEM.get(parsed);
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

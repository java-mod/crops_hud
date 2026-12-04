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
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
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
    static final int CARD_HEIGHT      = HudRenderer.CARD_HEIGHT;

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
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            CropHudMod.tracker().reset();
            CropHudMod.hudPositionStore().flush();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> CropHudMod.hudPositionStore().flush());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> UpdateChecker.checkAsync(client));

        // Open the HUD editor when the keybinding is pressed.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CropHudMod.hudPositionStore().tick(System.currentTimeMillis());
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
        renderHudCardScaled(drawContext, pos[0], pos[1], cardWidth, scale);
    }

    /**
     * Draws the HUD card at (x, y) scaled by {@code scale} around its top-left corner — i.e.
     * (x, y) is where the scaled card's corner ends up, and {@code cardWidth}/{@code cardHeight}
     * are the unscaled logical content size. Falls back to an unscaled draw if this Minecraft
     * version's matrix-stack API isn't supported by {@link HudMatrixCompat} (see its doc).
     */
    static void renderHudCardScaled(DrawContext ctx, int x, int y, int cardWidth, float scale) {
        HudRenderer.drawScaled(ctx, x, y, cardWidth, scale);
    }

    /** 현재 내용에 맞는 카드 폭. */
    static int computeCardWidth(MinecraftClient client) {
        return HudRenderer.cardWidth(client);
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

    static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}

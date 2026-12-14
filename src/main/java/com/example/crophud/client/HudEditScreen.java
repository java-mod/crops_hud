package com.example.crophud.client;

import com.example.crophud.CropHudMod;
import com.example.crophud.hud.HudAnchor;
import com.example.crophud.hud.HudPositionStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import javax.swing.SwingUtilities;
import java.awt.FileDialog;
import java.awt.Frame;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen HUD editor: drag-and-drop positioning plus a live background settings
 * panel (color, opacity, custom image), all in one screen.
 *
 * <p>Opening this screen (via the keybinding or {@code /hud edit}) overlays a translucent
 * backdrop on the running game world. The HUD card can be clicked and dragged anywhere on
 * screen; alignment guides snap it to screen edges and center lines. Closing the screen
 * (ESC / Enter) persists the position as a custom pixel offset in {@link HudPositionStore}.</p>
 *
 * <p>The background panel writes straight through to {@link HudPositionStore} on every
 * change — there is no separate "apply" step, so the live HUD card rendered here doubles
 * as the preview. Background images can be supplied by dropping a file onto this screen
 * ({@link #onFilesDropped}) or via the OS file picker; both are resized to cover the card's
 * aspect ratio by {@link HudBackgroundImageProcessor} before being written to
 * {@code config/crophud/background.png}.</p>
 */
public class HudEditScreen extends Screen {

    /** Pixel distance within which the card snaps to a guide line. */
    private static final int SNAP_THRESHOLD = 6;

    private static final int PANEL_WIDTH = 200;
    private static final int BUTTON_HEIGHT = 16;
    private static final int SWATCH_SIZE = 14;
    private static final int MIN_SIZE_PERCENT = 50;
    private static final int MAX_SIZE_PERCENT = 200;
    private static final int[] PRESET_COLORS = {
            0x262033, 0x1A1A1A, 0x203A2E, 0x2B2410, 0x1B2A3D, 0x3D1B2A, 0x333333, 0xFFFFFF,
    };

    private int cardX;
    private int cardY;
    private int cardWidth;
    private int cardHeight;
    /** cardWidth/cardHeight × the current HUD scale — the actual on-screen footprint, recomputed each frame. */
    private int scaledCardWidth;
    private int scaledCardHeight;

    /** Whether this is the very first {@link #init()} call (used to set position from store). */
    private boolean firstInit = true;

    private boolean dragging = false;
    private int dragOffsetX;
    private int dragOffsetY;

    // ── Background settings panel layout (computed once in init()) ─────────
    private int panelX;
    private int panelY;
    private int panelBottom;
    private int toggleImageY;
    private int chooseImageY;
    private int removeBgY;
    private int colorLabelY;
    private int swatchY;
    private int colorFieldY;
    private int opacityLabelY;
    private int opacityTrackY;
    private int sizeLabelY;
    private int sizeTrackY;
    private int resetPositionY;
    private int statusY;
    private int dropHintY;

    private EditBox colorField;
    private boolean draggingOpacity = false;
    private boolean draggingSize = false;
    private Component statusMessage = null;

    public HudEditScreen() {
        super(Component.translatable("crophud.hud_editor.title"));
    }

    // -------------------------------------------------------------------------
    // Screen lifecycle
    // -------------------------------------------------------------------------

    @Override
    protected void init() {
        cardHeight = CropHudClientMod.CARD_HEIGHT;
        cardWidth  = CropHudClientMod.computeCardWidth(minecraft);
        updateScaledCardSize();

        if (firstInit) {
            firstInit = false;
            HudPositionStore store = CropHudMod.hudPositionStore();
            if (store.isCustom()) {
                cardX = store.getCustomX();
                cardY = store.getCustomY();
            } else {
                // Seed the editor position from the current anchor preset.
                cardX = CropHudClientMod.resolveAnchorX(store.getAnchor(), width, scaledCardWidth);
                cardY = CropHudClientMod.resolveAnchorY(store.getAnchor(), height, scaledCardHeight);
            }
        }

        // Keep card on screen after any window resize.
        cardX = CropHudClientMod.clamp(cardX, 0, width  - scaledCardWidth);
        cardY = CropHudClientMod.clamp(cardY, 0, height - scaledCardHeight);

        initBackgroundPanel();
    }

    /** Recomputes scaledCardWidth/Height from the current logical card size and HUD scale setting. */
    private void updateScaledCardSize() {
        float scale = CropHudMod.hudPositionStore().getHudScale();
        scaledCardWidth  = Math.round(cardWidth * scale);
        scaledCardHeight = Math.round(cardHeight * scale);
    }

    private void initBackgroundPanel() {
        panelX = 8;
        panelY = 8;

        int y = panelY + 16;
        toggleImageY = y;                      y += BUTTON_HEIGHT + 4;
        chooseImageY = y;                      y += BUTTON_HEIGHT + 4;
        removeBgY = y;                         y += BUTTON_HEIGHT + 6;
        colorLabelY = y;                       y += 11;
        swatchY = y;                           y += SWATCH_SIZE + 3;
        colorFieldY = y;                       y += 18 + 5;
        opacityLabelY = y;                     y += 11;
        opacityTrackY = y;                     y += 8;
        sizeLabelY = y;                        y += 11;
        sizeTrackY = y;                        y += 8;
        resetPositionY = y + 2;                y = resetPositionY + BUTTON_HEIGHT + 2;
        statusY = y + 2;
        dropHintY = statusY + 10;
        panelBottom = dropHintY + 8;

        HudPositionStore store = CropHudMod.hudPositionStore();
        colorField = new EditBox(font, panelX + 6, colorFieldY, PANEL_WIDTH - 12, 18,
                Component.translatable("crophud.hud_bg_editor.color_label"));
        colorField.setMaxLength(7);
        colorField.setValue(toHex(store.getBackgroundColor()));
        colorField.setResponder(text -> {
            Integer rgb = parseHex(text);
            if (rgb != null) {
                CropHudMod.hudPositionStore().setBackgroundColor(rgb);
            }
        });
        addRenderableWidget(colorField);
    }

    @Override
    //#if >=26.4
    public void extractBackground(GuiGraphicsExtractor context) {
    //#else
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
    //#endif
        // Suppress the default opaque/blurred screen background so the game
        // world remains visible behind our translucent overlay.
    }

    @Override
    //#if >=26.4
    public void extractRenderState(GuiGraphicsExtractor ctx) {
        int mouseX = ctx.mouseX();
        int mouseY = ctx.mouseY();
    //#else
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
    //#endif
        updateScaledCardSize();

        // ── Background overlay ────────────────────────────────────────────────
        ctx.fill(0, 0, width, height, 0x7A000000);

        // ── Alignment guides (center cross + edge hints) ──────────────────────
        int cx = (width  - scaledCardWidth)  / 2;
        int cy = (height - scaledCardHeight) / 2;
        // Horizontal mid-line
        ctx.fill(0, height / 2, width, height / 2 + 1, 0x33FFFFFF);
        // Vertical mid-line
        ctx.fill(width / 2, 0, width / 2 + 1, height, 0x33FFFFFF);
        // Center-snap guide (card center aligned)
        ctx.fill(cx, 0, cx + scaledCardWidth, 1, 0x22A9D7D0);
        ctx.fill(0, cy, 1, cy + scaledCardHeight, 0x22A9D7D0);

        // ── Hover / drag highlight border ─────────────────────────────────────
        boolean hovered = isOverCard(mouseX, mouseY);
        if (hovered || dragging) {
            int borderColor = dragging ? 0xCCA9D7D0 : 0x66A9D7D0;
            ctx.fill(cardX - 2, cardY - 2, cardX + scaledCardWidth + 2, cardY + scaledCardHeight + 2, borderColor);
        }

        // ── Live HUD card preview ─────────────────────────────────────────────
        CropHudClientMod.renderHudCardScaled(ctx, cardX, cardY, cardWidth,
                CropHudMod.hudPositionStore().getHudScale());

        // ── Background settings panel ─────────────────────────────────────────
        renderBackgroundPanel(ctx, mouseX, mouseY);

        // ── Position readout (top-right, out of the panel's way) ───────────────
        Component posText = Component.literal(String.format("X: %d  Y: %d", cardX, cardY));
        ctx.text(font, posText, width - font.width(posText) - 4, 4, 0xFFAAAAAA, false);

        // ── Instruction bar (bottom) ──────────────────────────────────────────
        Component hint  = Component.translatable("crophud.hud_editor.hint");
        int hintW  = font.width(hint);
        ctx.fill(0, height - 24, width, height, 0xAA000000);
        ctx.text(font, hint, (width - hintW) / 2, height - 16, 0xFFE0D4F0, true);

        //#if >=26.4
        super.extractRenderState(ctx);
        //#else
        super.extractRenderState(ctx, mouseX, mouseY, delta);
        //#endif
    }

    private void renderBackgroundPanel(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
        HudPositionStore store = CropHudMod.hudPositionStore();

        ctx.fill(panelX - 6, panelY - 6, panelX + PANEL_WIDTH + 6, panelBottom, 0xEC17131F);
        ctx.fill(panelX - 6, panelY - 6, panelX + PANEL_WIDTH + 6, panelY - 4, 0xFF6ABF9E);
        ctx.fill(panelX - 6, panelY - 4, panelX - 5, panelBottom, 0x33FFFFFF);
        ctx.fill(panelX + PANEL_WIDTH + 5, panelY - 4, panelX + PANEL_WIDTH + 6, panelBottom, 0x33FFFFFF);
        ctx.fill(panelX - 6, panelBottom - 1, panelX + PANEL_WIDTH + 6, panelBottom, 0x33FFFFFF);
        ctx.text(font, Component.translatable("crophud.hud_bg_editor.title"),
                panelX + 2, panelY, 0xFFFDF7FF, true);

        drawButton(ctx, mouseX, mouseY, toggleImageY, Component.translatable(
                "crophud.hud_bg_editor.toggle_image", onOff(store.isUseImageBackground())));
        drawButton(ctx, mouseX, mouseY, chooseImageY, Component.translatable("crophud.hud_bg_editor.choose_image"));
        drawButton(ctx, mouseX, mouseY, removeBgY, Component.translatable(
                "crophud.hud_bg_editor.remove_background", onOff(!store.isShowBackground())));

        ctx.text(font, Component.translatable("crophud.hud_bg_editor.color_label"),
                panelX + 6, colorLabelY, 0xFFD9C3D6, false);
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            int sx = panelX + 6 + i * (SWATCH_SIZE + 4);
            ctx.fill(sx, swatchY, sx + SWATCH_SIZE, swatchY + SWATCH_SIZE, 0xFF000000 | PRESET_COLORS[i]);
            ctx.fill(sx, swatchY, sx + SWATCH_SIZE, swatchY + 1, 0x55FFFFFF);
            if ((store.getBackgroundColor() & 0xFFFFFF) == PRESET_COLORS[i]) {
                ctx.fill(sx - 1, swatchY - 1, sx + SWATCH_SIZE + 1, swatchY, 0xFFFDF7FF);
                ctx.fill(sx - 1, swatchY + SWATCH_SIZE, sx + SWATCH_SIZE + 1, swatchY + SWATCH_SIZE + 1, 0xFFFDF7FF);
                ctx.fill(sx - 1, swatchY, sx, swatchY + SWATCH_SIZE, 0xFFFDF7FF);
                ctx.fill(sx + SWATCH_SIZE, swatchY, sx + SWATCH_SIZE + 1, swatchY + SWATCH_SIZE, 0xFFFDF7FF);
            }
        }

        ctx.text(font, Component.translatable("crophud.hud_bg_editor.opacity_label",
                        store.getBackgroundOpacity()),
                panelX + 6, opacityLabelY, 0xFFD9C3D6, false);
        drawOpacitySlider(ctx, store.getBackgroundOpacity());

        ctx.text(font, Component.translatable("crophud.hud_bg_editor.size_label",
                        store.getHudScalePercent()),
                panelX + 6, sizeLabelY, 0xFFD9C3D6, false);
        drawSizeSlider(ctx, store.getHudScalePercent());

        drawButton(ctx, mouseX, mouseY, resetPositionY,
                Component.translatable("crophud.hud_bg_editor.reset_position"));

        if (statusMessage != null) {
            ctx.text(font, statusMessage, panelX + 6, statusY, 0xFFE0D4F0, false);
        } else {
            boolean imageReady = HudBackgroundTexture.isAvailable();
            String error = HudBackgroundTexture.lastError();
            if (error != null) {
                ctx.text(font, Component.translatable("crophud.hud_bg_editor.image_error", error),
                        panelX + 6, statusY, 0xFFFF8080, false);
            } else {
                ctx.text(font, Component.translatable("crophud.hud_bg_editor.image_status",
                                Component.translatable(imageReady
                                        ? "crophud.hud_bg_editor.image_status_present"
                                        : "crophud.hud_bg_editor.image_status_missing")),
                        panelX + 6, statusY, 0xFFAAAAAA, false);
            }
        }
        ctx.text(font, Component.translatable("crophud.hud_bg_editor.drop_hint"),
                panelX + 6, dropHintY, 0xFF888888, false);
    }

    private void drawButton(GuiGraphicsExtractor ctx, int mouseX, int mouseY, int y, Component label) {
        boolean hovered = isOver(mouseX, mouseY, panelX + 6, y, PANEL_WIDTH - 12, BUTTON_HEIGHT);
        int bx = panelX + 6;
        int bw = PANEL_WIDTH - 12;
        ctx.fill(bx, y, bx + bw, y + BUTTON_HEIGHT, hovered ? 0xFF44395C : 0xFF2A2438);
        ctx.fill(bx, y, bx + bw, y + 1, hovered ? 0x66FFFFFF : 0x33FFFFFF);
        ctx.fill(bx, y + BUTTON_HEIGHT - 1, bx + bw, y + BUTTON_HEIGHT, 0x33000000);
        int textW = font.width(label);
        ctx.text(font, label,
                panelX + 6 + (PANEL_WIDTH - 12 - textW) / 2, y + 4, 0xFFFDF7FF, false);
    }

    private void drawOpacitySlider(GuiGraphicsExtractor ctx, int opacity) {
        int trackX = panelX + 6;
        int trackW = PANEL_WIDTH - 12;
        ctx.fill(trackX, opacityTrackY, trackX + trackW, opacityTrackY + 4, 0x66FFFFFF);
        int filledW = Math.round(trackW * (opacity / 100f));
        ctx.fill(trackX, opacityTrackY, trackX + filledW, opacityTrackY + 4, 0xFFA9D7D0);
        int handleX = trackX + filledW;
        ctx.fill(handleX - 2, opacityTrackY - 4, handleX + 2, opacityTrackY + 8, 0xFFFDF7FF);
    }

    private void drawSizeSlider(GuiGraphicsExtractor ctx, int sizePercent) {
        int trackX = panelX + 6;
        int trackW = PANEL_WIDTH - 12;
        float fraction = (sizePercent - MIN_SIZE_PERCENT) / (float) (MAX_SIZE_PERCENT - MIN_SIZE_PERCENT);
        ctx.fill(trackX, sizeTrackY, trackX + trackW, sizeTrackY + 4, 0x66FFFFFF);
        int filledW = Math.round(trackW * fraction);
        ctx.fill(trackX, sizeTrackY, trackX + filledW, sizeTrackY + 4, 0xFFA9D7D0);
        int handleX = trackX + filledW;
        ctx.fill(handleX - 2, sizeTrackY - 4, handleX + 2, sizeTrackY + 8, 0xFFFDF7FF);
    }

    // -------------------------------------------------------------------------
    // Pointer handling — 카드 드래그와 배경 패널의 버튼·스와치·슬라이더를 처리한다.
    // 색상 입력칸(EditBox)은 super가 먼저 처리하도록 두고, 그 밖의 클릭만 직접 다룬다.
    // -------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 0) {
            handlePressStart((int) event.x(), (int) event.y());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (event.button() == 0) {
            int mouseX = (int) event.x();
            int mouseY = (int) event.y();
            if (draggingOpacity) {
                updateOpacityFromMouse(mouseX);
                return true;
            } else if (draggingSize) {
                updateSizeFromMouse(mouseX);
                return true;
            } else if (dragging) {
                int rawX = mouseX - dragOffsetX;
                int rawY = mouseY - dragOffsetY;
                cardX = snapX(CropHudClientMod.clamp(rawX, 0, width - scaledCardWidth));
                cardY = snapY(CropHudClientMod.clamp(rawY, 0, height - scaledCardHeight));
                return true;
            }
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            dragging = false;
            draggingOpacity = false;
            draggingSize = false;
        }
        return super.mouseReleased(event);
    }

    private void handlePressStart(int mouseX, int mouseY) {
        HudPositionStore store = CropHudMod.hudPositionStore();

        if (isOver(mouseX, mouseY, panelX + 6, removeBgY, PANEL_WIDTH - 12, BUTTON_HEIGHT)) {
            store.setShowBackground(!store.isShowBackground());
            return;
        }
        if (isOver(mouseX, mouseY, panelX + 6, toggleImageY, PANEL_WIDTH - 12, BUTTON_HEIGHT)) {
            store.setUseImageBackground(!store.isUseImageBackground());
            return;
        }
        if (isOver(mouseX, mouseY, panelX + 6, chooseImageY, PANEL_WIDTH - 12, BUTTON_HEIGHT)) {
            openFileChooser();
            return;
        }
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            int sx = panelX + 6 + i * (SWATCH_SIZE + 4);
            if (isOver(mouseX, mouseY, sx, swatchY, SWATCH_SIZE, SWATCH_SIZE)) {
                store.setBackgroundColor(PRESET_COLORS[i]);
                colorField.setValue(toHex(PRESET_COLORS[i]));
                return;
            }
        }
        if (isOver(mouseX, mouseY, panelX + 6, opacityTrackY - 4, PANEL_WIDTH - 12, 16)) {
            draggingOpacity = true;
            updateOpacityFromMouse(mouseX);
            return;
        }
        if (isOver(mouseX, mouseY, panelX + 6, sizeTrackY - 4, PANEL_WIDTH - 12, 16)) {
            draggingSize = true;
            updateSizeFromMouse(mouseX);
            return;
        }
        if (isOver(mouseX, mouseY, panelX + 6, resetPositionY, PANEL_WIDTH - 12, BUTTON_HEIGHT)) {
            CropHudMod.tracker().setHudAnchor(HudAnchor.TOP_RIGHT);
            cardX = CropHudClientMod.resolveAnchorX(HudAnchor.TOP_RIGHT, width, scaledCardWidth);
            cardY = CropHudClientMod.resolveAnchorY(HudAnchor.TOP_RIGHT, height, scaledCardHeight);
            return;
        }

        // A press that starts inside the settings panel must never be interpreted as a
        // card-drag start, even if the (user-positioned) card visually overlaps the panel.
        if (!isOverPanel(mouseX, mouseY) && isOverCard(mouseX, mouseY)) {
            dragging = true;
            dragOffsetX = mouseX - cardX;
            dragOffsetY = mouseY - cardY;
        }
    }

    private void updateOpacityFromMouse(int mouseX) {
        int trackX = panelX + 6;
        int trackW = PANEL_WIDTH - 12;
        int percent = Math.round((mouseX - trackX) / (float) trackW * 100f);
        percent = Math.max(0, Math.min(100, percent));
        if (percent != CropHudMod.hudPositionStore().getBackgroundOpacity()) {
            CropHudMod.hudPositionStore().setBackgroundOpacity(percent);
        }
    }

    private void updateSizeFromMouse(int mouseX) {
        int trackX = panelX + 6;
        int trackW = PANEL_WIDTH - 12;
        float fraction = (mouseX - trackX) / (float) trackW;
        int percent = MIN_SIZE_PERCENT + Math.round(fraction * (MAX_SIZE_PERCENT - MIN_SIZE_PERCENT));
        percent = Math.max(MIN_SIZE_PERCENT, Math.min(MAX_SIZE_PERCENT, percent));
        HudPositionStore store = CropHudMod.hudPositionStore();
        if (percent != store.getHudScalePercent()) {
            store.setHudScalePercent(percent);
            updateScaledCardSize();
            // Keep the card on screen if growing the size would push it past an edge.
            cardX = CropHudClientMod.clamp(cardX, 0, width  - scaledCardWidth);
            cardY = CropHudClientMod.clamp(cardY, 0, height - scaledCardHeight);
        }
    }

    // -------------------------------------------------------------------------
    // Image input — drag & drop and the OS file picker both funnel through here
    // -------------------------------------------------------------------------

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (!paths.isEmpty()) {
            handleImageFile(paths.get(0));
        }
    }

    private static final String[] IMAGE_EXTENSIONS = {".png", ".jpg", ".jpeg", ".bmp", ".gif"};

    private void openFileChooser() {
        statusMessage = Component.translatable("crophud.hud_bg_editor.picking");


        Thread chooserThread = new Thread(() -> {
            final Path[] chosen = new Path[1];
            try {
                // java.awt.FileDialog delegates to the OS's native file picker (the normal
                // Windows Explorer-style "Open" dialog on Windows) instead of Swing's own
                // outdated cross-platform look, which is what JFileChooser would show.
                SwingUtilities.invokeAndWait(() -> {
                    FileDialog dialog = new FileDialog((Frame) null,
                            "Select HUD background image", FileDialog.LOAD);
                    dialog.setAlwaysOnTop(true);
                    dialog.setFilenameFilter((dir, name) -> {
                        String lower = name.toLowerCase(Locale.ROOT);
                        for (String ext : IMAGE_EXTENSIONS) {
                            if (lower.endsWith(ext)) return true;
                        }
                        return false;
                    });
                    dialog.setVisible(true);
                    String file = dialog.getFile();
                    String dir = dialog.getDirectory();
                    if (file != null && dir != null) {
                        chosen[0] = Path.of(dir, file);
                    }
                });
            } catch (Exception e) {
                CropHudMod.LOGGER.error("Failed to open HUD background file chooser", e);
            }

            Minecraft client = Minecraft.getInstance();
            if (chosen[0] != null) {
                Path picked = chosen[0];
                client.execute(() -> handleImageFile(picked));
            } else {
                client.execute(() -> statusMessage = null);
            }
        }, "crophud-file-chooser");
        chooserThread.setDaemon(true);
        chooserThread.start();
    }

    private void handleImageFile(Path path) {
        statusMessage = Component.translatable("crophud.hud_bg_editor.processing");
        int width  = cardWidth;
        int height = cardHeight;

        Thread processingThread = new Thread(() -> {
            String error = HudBackgroundImageProcessor.process(path, width, height);
            Minecraft.getInstance().execute(() -> {
                if (error == null) {
                    HudBackgroundTexture.invalidate();
                    CropHudMod.hudPositionStore().setUseImageBackground(true);
                    statusMessage = Component.translatable("crophud.hud_bg_editor.processed");
                } else {
                    statusMessage = Component.translatable("crophud.hud_bg_editor.process_failed", error);
                }
            });
        }, "crophud-image-processor");
        processingThread.setDaemon(true);
        processingThread.start();
    }

    // -------------------------------------------------------------------------
    // Close / save
    // -------------------------------------------------------------------------

    @Override
    public void onClose() {
        // Persist the final position as a custom pixel offset.
        // (Background settings already persist immediately, per change, via HudPositionStore.)
        CropHudMod.hudPositionStore().setCustomPosition(cardX, cardY);
        CropHudMod.hudPositionStore().flush();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        // Keep the game running so the HUD card shows live data.
        return false;
    }

    // -------------------------------------------------------------------------
    // Snapping helpers
    // -------------------------------------------------------------------------

    /**
     * Snaps X to left edge (0), right edge, or horizontal center of the
     * card-within-screen range when within {@link #SNAP_THRESHOLD} pixels.
     */
    private int snapX(int v) {
        int rightEdge  = width  - scaledCardWidth;
        int centerLine = rightEdge / 2;
        if (Math.abs(v)            <= SNAP_THRESHOLD) return 0;
        if (Math.abs(v - centerLine) <= SNAP_THRESHOLD) return centerLine;
        if (Math.abs(v - rightEdge) <= SNAP_THRESHOLD) return rightEdge;
        return v;
    }

    /**
     * Snaps Y to top edge (0), bottom edge, or vertical center of the
     * card-within-screen range when within {@link #SNAP_THRESHOLD} pixels.
     */
    private int snapY(int v) {
        int bottomEdge = height - scaledCardHeight;
        int centerLine = bottomEdge / 2;
        if (Math.abs(v)             <= SNAP_THRESHOLD) return 0;
        if (Math.abs(v - centerLine)  <= SNAP_THRESHOLD) return centerLine;
        if (Math.abs(v - bottomEdge)  <= SNAP_THRESHOLD) return bottomEdge;
        return v;
    }

    // -------------------------------------------------------------------------
    // Utilities
    // -------------------------------------------------------------------------

    private boolean isOverCard(int mx, int my) {
        return mx >= cardX && mx <= cardX + scaledCardWidth
                && my >= cardY && my <= cardY + scaledCardHeight;
    }

    private boolean isOverPanel(double mx, double my) {
        return mx >= panelX - 6 && mx <= panelX + PANEL_WIDTH + 6
                && my >= panelY - 6 && my <= panelBottom;
    }

    private static boolean isOver(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private static Component onOff(boolean value) {
        return Component.translatable(value ? "crophud.command.hud.background_on" : "crophud.command.hud.background_off");
    }

    private static String toHex(int rgb) {
        return String.format("%06X", rgb & 0xFFFFFF);
    }

    /** Parses an RRGGBB (optionally "#"-prefixed) color string; returns null when invalid or incomplete. */
    private static Integer parseHex(String raw) {
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        if (hex.length() != 6) return null;
        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

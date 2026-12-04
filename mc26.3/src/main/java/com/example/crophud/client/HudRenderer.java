package com.example.crophud.client;

import com.example.crophud.CropHudMod;
import com.example.crophud.hud.HudPositionStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;

/**
 * HUD 카드 그리기. 표시 값(문자열·폭)은 값이 바뀔 때만 다시 계산해 캐시한다.
 *
 * <p>구성: 헤더(작물 아이콘 + 제목 + 상태 점) / 구분선 / 값 행 5개(라벨 왼쪽, 값 오른쪽 정렬).
 * 상태 색은 활성(초록)·일시정지(주황) 점과 상단 강조선으로만 쓰고, 나머지는 은은한 톤으로 둔다.</p>
 */
final class HudRenderer {
    static final int CARD_HEIGHT = 92;
    private static final int PAD_X = 8;
    private static final int HEADER_H = 22;
    private static final int ROW_H = 10;
    private static final int ROWS_TOP = HEADER_H + 5;
    private static final int ICON_SIZE = 16;
    private static final int MIN_WIDTH = 120;
    private static final int VALUE_GAP = 12;

    private static final int COLOR_TITLE = 0xFFFDF7FF;
    private static final int COLOR_LABEL = 0xFFB9A9BC;
    private static final int COLOR_DIVIDER = 0x33FFFFFF;
    private static final int COLOR_ACTIVE = 0xFF6ABF9E;
    private static final int COLOR_PAUSED = 0xFFE2A56F;
    private static final int COLOR_ACCENT_BORDER = 0x40FFFFFF;

    private static final Component TITLE = Component.translatable("crophud.hud.title");
    private static final Component STATUS_ACTIVE = Component.translatable("crophud.hud.status.active");
    private static final Component STATUS_PAUSED = Component.translatable("crophud.hud.status.paused");
    private static final Component[] LABELS = {
            Component.translatable("crophud.hud.crop_label"),
            Component.translatable("crophud.hud.units_label"),
            Component.translatable("crophud.hud.special_label"),
            Component.translatable("crophud.hud.active_label"),
            Component.translatable("crophud.hud.value_label"),
            Component.translatable("crophud.hud.rate_label"),
    };
    private static final int[] VALUE_COLORS = {0xFFFDF7FF, 0xFFE7F4FF, 0xFFE7F4FF, 0xFFFFF1B8, 0xFFB7FF9C, 0xFF8FD8FF};
    private static final int SPECIAL_ACTIVE_COLOR = 0xFFFFD080;

    // 캐시: 입력 값이 같으면 이전에 만든 문자열·폭을 그대로 쓴다.
    private static final Component[] values = new Component[6];
    private static final int[] valueWidths = new int[6];
    private static long cachedSeconds = -1;
    private static int cachedUnits = Integer.MIN_VALUE;
    private static int cachedSpecials = Integer.MIN_VALUE;
    private static BigDecimal cachedValue;
    private static Item cachedCrop;
    private static boolean cachedHasCrop;
    private static boolean cachedActive;
    private static int cachedLabelWidth;
    private static int cachedTitleWidth;
    private static int cachedWidth;
    private static ItemStack cachedIcon = ItemStack.EMPTY;
    private static boolean dirty = true;

    private HudRenderer() {
    }

    /** 언어 변경 등으로 캐시를 버려야 할 때 호출한다. */
    static void invalidate() {
        dirty = true;
    }

    /** 현재 값으로 캐시를 갱신하고 카드 폭을 돌려준다. */
    static int cardWidth(Minecraft client) {
        refresh(client);
        return cachedWidth;
    }

    private static void refresh(Minecraft client) {
        long seconds = Math.max(0L, ClientSessionState.activeMillis() / 1000L);
        int units = ClientSessionState.harvestedUnits();
        int specials = ClientSessionState.specialDrops();
        BigDecimal total = ClientSessionState.totalValue();
        Item crop = CropHudClientMod.currentCrop();
        boolean active = ClientSessionState.active();

        boolean same = !dirty
                && seconds == cachedSeconds && units == cachedUnits && specials == cachedSpecials
                && crop == cachedCrop && active == cachedActive
                && (total == cachedValue || (total != null && cachedValue != null && total.compareTo(cachedValue) == 0));
        if (same) {
            return;
        }

        if (dirty) {
            int labelW = 0;
            for (Component label : LABELS) {
                labelW = Math.max(labelW, client.font.width(label));
            }
            cachedLabelWidth = labelW;
            cachedTitleWidth = client.font.width(TITLE);
        }
        boolean cropChanged = dirty || crop != cachedCrop;
        dirty = false;
        cachedSeconds = seconds;
        cachedUnits = units;
        cachedSpecials = specials;
        cachedValue = total;
        cachedCrop = crop;
        cachedActive = active;

        if (cropChanged) {
            cachedHasCrop = crop != null;
            cachedIcon = crop != null ? new ItemStack(crop) : ItemStack.EMPTY;
        }
        values[0] = crop != null ? cachedIcon.getHoverName() : Component.translatable("crophud.hud.crop_empty");
        values[1] = Component.literal(CropHudClientMod.formatInteger(BigDecimal.valueOf(units)));
        values[2] = Component.literal(String.valueOf(specials));
        values[3] = Component.literal(CropHudClientMod.formatDuration(seconds * 1000L));
        values[4] = Component.literal(CropHudClientMod.formatInteger(total == null ? BigDecimal.ZERO : total));

        // 시간당 수익: 10초 미만은 값이 튀므로 0으로 둔다.
        BigDecimal t0 = total == null ? BigDecimal.ZERO : total;
        BigDecimal perHour = seconds >= 10 ? t0.multiply(BigDecimal.valueOf(3600L)).divide(BigDecimal.valueOf(seconds), 0, java.math.RoundingMode.DOWN) : BigDecimal.ZERO;
        values[5] = Component.literal(CropHudClientMod.formatInteger(perHour));

        int rowsW = 0;
        for (int i = 0; i < values.length; i++) {
            valueWidths[i] = client.font.width(values[i]);
            rowsW = Math.max(rowsW, cachedLabelWidth + VALUE_GAP + valueWidths[i]);
        }
        // 헤더: 아이콘 + 제목 + 상태 점
        int pillW = Math.max(client.font.width(STATUS_ACTIVE), client.font.width(STATUS_PAUSED)) + 8;
        int headerW = ICON_SIZE + 4 + cachedTitleWidth + 8 + pillW;
        cachedWidth = Math.max(MIN_WIDTH, Math.max(headerW, rowsW) + PAD_X * 2);
    }

    /** (x, y)에 카드를 scale배로 그린다. 폭은 확대 전 논리 크기. */
    static void drawScaled(GuiGraphicsExtractor ctx, int x, int y, int cardWidth, float scale) {
        if (scale == 1.0f) {
            draw(ctx, x, y, cardWidth);
            return;
        }
        ctx.pose().pushMatrix();
        ctx.pose().translate(x, y);
        ctx.pose().scale(scale, scale);
        draw(ctx, 0, 0, cardWidth);
        ctx.pose().popMatrix();
    }

    static void draw(GuiGraphicsExtractor ctx, int x, int y, int cardWidth) {
        Minecraft client = Minecraft.getInstance();
        refresh(client);
        int w = cardWidth;
        int h = CARD_HEIGHT;
        boolean active = cachedActive;
        int accent = active ? COLOR_ACTIVE : COLOR_PAUSED;

        HudPositionStore store = CropHudMod.hudPositionStore();
        if (store.isShowBackground() && !(store.isUseImageBackground() && HudBackgroundTexture.isAvailable())) {
            // 부드러운 그림자(2단)
            ctx.fill(x + 2, y + 2, x + w + 1, y + h + 2, 0x16000000);
            ctx.fill(x + 1, y + 1, x + w + 1, y + h + 1, 0x22000000);
        }
        if (store.isShowBackground()) {
            if (store.isUseImageBackground() && HudBackgroundTexture.isAvailable()) {
                HudBackgroundTexture.draw(ctx, x, y, w, h);
            } else {
                drawPanel(ctx, x, y, w, h, store.getBackgroundColor(), store.getBackgroundOpacity());
            }
        }
        // 상태 강조선(상단 2px) — 이미지·색 배경 모두에서 상태를 한눈에 보이게 한다.
        ctx.fill(x + 2, y, x + w - 2, y + 2, accent);

        // 헤더
        int iconX = x + PAD_X;
        int iconY = y + 4;
        if (cachedHasCrop) {
            ctx.item(cachedIcon, iconX, iconY);
        } else {
            ctx.fill(iconX + 3, iconY + 3, iconX + 13, iconY + 13, 0x33FFFFFF);
        }
        int titleX = iconX + ICON_SIZE + 4;
        ctx.text(client.font, TITLE, titleX, y + 9, COLOR_TITLE, true);
        // 상태 알약(우측): 활성/일시정지 문구를 상태색 틴트 배경에 표시
        Component status = active ? STATUS_ACTIVE : STATUS_PAUSED;
        int sw = client.font.width(status) + 8;
        int sx = x + w - PAD_X - sw;
        int sy = y + 7;
        int tint = (0x40 << 24) | (accent & 0xFFFFFF);
        ctx.fill(sx + 1, sy, sx + sw - 1, sy + 11, tint);
        ctx.fill(sx, sy + 1, sx + sw, sy + 10, tint);
        ctx.fill(sx + 3, sy + 3, sx + 5, sy + 5, accent);
        ctx.text(client.font, status, sx + 6, sy + 2, 0xFFEDE6F0, false);
        ctx.fill(x + PAD_X, y + HEADER_H, x + w - PAD_X, y + HEADER_H + 1, COLOR_DIVIDER);

        // 값 행: 라벨은 왼쪽, 값은 오른쪽 정렬
        int rowY = y + ROWS_TOP;
        int rightX = x + w - PAD_X;
        for (int i = 0; i < LABELS.length; i++) {
            int color = (i == 2 && cachedSpecials > 0) ? SPECIAL_ACTIVE_COLOR : VALUE_COLORS[i];
            ctx.text(client.font, LABELS[i], x + PAD_X, rowY, COLOR_LABEL, false);
            ctx.text(client.font, values[i], rightX - valueWidths[i], rowY, color, false);
            rowY += ROW_H;
        }
    }

    /** 둥근 느낌의 패널(모서리 1px 깎기) + 은은한 안쪽 테두리. */
    private static void drawPanel(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int rgb, int opacityPercent) {
        rgb &= 0xFFFFFF;
        int alpha = Math.round(opacityPercent / 100f * 255);
        int base = (alpha << 24) | rgb;
        int border = (Math.min(255, alpha + 40) << 24) | brighten(rgb, 28);
        // 본체(모서리 1px 비움)
        ctx.fill(x + 1, y, x + w - 1, y + h, base);
        ctx.fill(x, y + 1, x + w, y + h - 1, base);
        // 테두리
        ctx.fill(x + 1, y, x + w - 1, y + 1, border);
        ctx.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        ctx.fill(x, y + 1, x + 1, y + h - 1, border);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
        // 아래쪽으로 갈수록 살짝 어두운 느낌
        // 위→아래 그라데이션: 위쪽은 살짝 밝게, 아래쪽은 어둡게(4단 밴드)
        ctx.fill(x + 1, y + 3, x + w - 1, y + 14, 0x0CFFFFFF);
        ctx.fill(x + 1, y + h - 24, x + w - 1, y + h - 14, 0x0E000000);
        ctx.fill(x + 1, y + h - 14, x + w - 1, y + h - 1, 0x1C000000);
        ctx.fill(x + 1, y + 2, x + w - 1, y + 3, COLOR_ACCENT_BORDER & 0x18FFFFFF);
    }

    private static int brighten(int rgb, int amount) {
        int r = Math.min(255, ((rgb >> 16) & 0xFF) + amount);
        int g = Math.min(255, ((rgb >> 8) & 0xFF) + amount);
        int b = Math.min(255, (rgb & 0xFF) + amount);
        return (r << 16) | (g << 8) | b;
    }
}

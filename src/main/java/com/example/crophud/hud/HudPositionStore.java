package com.example.crophud.hud;

import com.example.crophud.CropHudMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * HUD 위치·배경·크기·일시정지 설정을 {@code config/crophud/crophud_hud.json}에 저장한다.
 *
 * <p>슬라이더를 끌 때처럼 값이 연달아 바뀌어도 매번 파일을 쓰지 않는다. 변경은 "더러움" 표시만 하고,
 * {@link #tick(long)}이 마지막 변경 뒤 {@link #SAVE_DELAY_MS}가 지나면 한 번에 저장한다.
 * 화면을 닫거나 접속을 끊을 때는 {@link #flush()}로 즉시 저장한다.</p>
 */
public class HudPositionStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "crophud_hud.json";
    private static final long SAVE_DELAY_MS = 500L;

    private final Path filePath;
    private HudAnchor anchor = HudAnchor.TOP_RIGHT;
    // useCustom이 true면 앵커 프리셋 대신 (customX, customY)에 카드를 놓는다.
    private boolean useCustom = false;
    private int customX = 0;
    private int customY = 0;
    private boolean showBackground = true;
    /** 활동이 없을 때 타이머를 멈추기까지의 초. 기본 5, 범위 1~300. */
    private int idlePauseSeconds = 5;
    /** 카드 배경 기본색(0xRRGGBB). */
    private int backgroundColor = 0x262033;
    /** 배경 불투명도(0~100%). */
    private int backgroundOpacity = 71;
    /** true면 색 대신 config/crophud/background.png 를 그린다. */
    private boolean useImageBackground = false;
    /** 카드 배율(50~200%). 기본 100. */
    private int hudScalePercent = 100;

    private boolean dirty = false;
    private long dirtySinceMs = 0L;

    public HudPositionStore() {
        this.filePath = FabricLoader.getInstance().getConfigDir().resolve(CropHudMod.MOD_ID).resolve(FILE_NAME);
    }

    // -------------------------------------------------------------------------
    // 저장·불러오기
    // -------------------------------------------------------------------------

    public void load() {
        if (!Files.exists(filePath)) {
            markDirty();
            flush();
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(filePath), JsonObject.class);
            if (root == null) {
                return;
            }
            String savedAnchor = readString(root, "anchor");
            if (savedAnchor != null) anchor = HudAnchor.fromId(savedAnchor);
            if ("custom".equals(readString(root, "mode"))) {
                useCustom = true;
                customX = readInt(root, "customX", customX, Integer.MIN_VALUE, Integer.MAX_VALUE);
                customY = readInt(root, "customY", customY, Integer.MIN_VALUE, Integer.MAX_VALUE);
            }
            showBackground = readBoolean(root, "showBackground", showBackground);
            idlePauseSeconds = readInt(root, "idlePauseSeconds", idlePauseSeconds, 1, 300);
            backgroundColor = readInt(root, "backgroundColor", backgroundColor, 0, Integer.MAX_VALUE) & 0xFFFFFF;
            backgroundOpacity = readInt(root, "backgroundOpacity", backgroundOpacity, 0, 100);
            useImageBackground = readBoolean(root, "useImageBackground", useImageBackground);
            hudScalePercent = readInt(root, "hudScalePercent", hudScalePercent, 50, 200);
        } catch (Exception e) {
            CropHudMod.LOGGER.error("Failed to load HUD positions from {}", filePath, e);
        }
    }

    private static JsonElement primitive(JsonObject root, String key) {
        JsonElement element = root.get(key);
        return element != null && element.isJsonPrimitive() ? element : null;
    }

    private static String readString(JsonObject root, String key) {
        JsonElement element = primitive(root, key);
        return element == null ? null : element.getAsString();
    }

    private static boolean readBoolean(JsonObject root, String key, boolean fallback) {
        JsonElement element = primitive(root, key);
        return element == null ? fallback : element.getAsBoolean();
    }

    private static int readInt(JsonObject root, String key, int fallback, int min, int max) {
        JsonElement element = primitive(root, key);
        return element == null ? fallback : Math.max(min, Math.min(max, element.getAsInt()));
    }

    /** 저장이 필요함을 표시한다. 실제 쓰기는 {@link #tick(long)}이나 {@link #flush()}에서 한다. */
    private void markDirty() {
        dirty = true;
        dirtySinceMs = System.currentTimeMillis();
    }

    /** 클라이언트 틱마다 호출한다. 마지막 변경 뒤 잠시 조용해지면 저장한다. */
    public void tick(long nowMs) {
        if (dirty && nowMs - dirtySinceMs >= SAVE_DELAY_MS) {
            flush();
        }
    }

    /** 저장할 변경이 있으면 지금 바로 파일에 쓴다. */
    public void flush() {
        if (!dirty) {
            return;
        }
        dirty = false;
        try {
            Files.createDirectories(filePath.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("mode", useCustom ? "custom" : "anchor");
            root.addProperty("anchor", anchor.id());
            root.addProperty("customX", customX);
            root.addProperty("customY", customY);
            root.addProperty("showBackground", showBackground);
            root.addProperty("idlePauseSeconds", idlePauseSeconds);
            root.addProperty("backgroundColor", backgroundColor);
            root.addProperty("backgroundOpacity", backgroundOpacity);
            root.addProperty("useImageBackground", useImageBackground);
            root.addProperty("hudScalePercent", hudScalePercent);
            // 쓰는 도중 게임이 꺼져도 설정이 깨지지 않도록 임시 파일에 쓴 뒤 바꿔치기한다.
            Path temp = filePath.resolveSibling(FILE_NAME + ".tmp");
            Files.writeString(temp, GSON.toJson(root));
            Files.move(temp, filePath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            dirty = true;
            CropHudMod.LOGGER.error("Failed to save HUD positions to {}", filePath, e);
        }
    }

    // -------------------------------------------------------------------------
    // 위치
    // -------------------------------------------------------------------------

    public HudAnchor getAnchor() {
        return anchor;
    }

    /** 앵커 프리셋 위치로 바꾸고 저장 예약한다. */
    public void setPosition(HudAnchor anchor) {
        this.anchor = anchor;
        this.useCustom = false;
        markDirty();
    }

    /** 편집 화면에서 정한 절대 좌표 위치를 쓰는 중인지. */
    public boolean isCustom() {
        return useCustom;
    }

    public int getCustomX() {
        return customX;
    }

    public int getCustomY() {
        return customY;
    }

    public void setCustomPosition(int x, int y) {
        this.customX = x;
        this.customY = y;
        this.useCustom = true;
        markDirty();
    }

    // -------------------------------------------------------------------------
    // 배경 표시
    // -------------------------------------------------------------------------

    public boolean isShowBackground() {
        return showBackground;
    }

    public void setShowBackground(boolean show) {
        this.showBackground = show;
        markDirty();
    }

    // -------------------------------------------------------------------------
    // 일시정지 대기시간
    // -------------------------------------------------------------------------

    public long getIdlePauseMillis() {
        return idlePauseSeconds * 1000L;
    }

    public int getIdlePauseSeconds() {
        return idlePauseSeconds;
    }

    public void setIdlePauseSeconds(int seconds) {
        this.idlePauseSeconds = Math.max(1, Math.min(300, seconds));
        markDirty();
    }

    // -------------------------------------------------------------------------
    // 배경 모양(색, 불투명도, 이미지)
    // -------------------------------------------------------------------------

    public int getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(int rgb) {
        this.backgroundColor = rgb & 0xFFFFFF;
        markDirty();
    }

    public int getBackgroundOpacity() {
        return backgroundOpacity;
    }

    public void setBackgroundOpacity(int percent) {
        this.backgroundOpacity = Math.max(0, Math.min(100, percent));
        markDirty();
    }

    public boolean isUseImageBackground() {
        return useImageBackground;
    }

    public void setUseImageBackground(boolean use) {
        this.useImageBackground = use;
        markDirty();
    }

    // -------------------------------------------------------------------------
    // 크기
    // -------------------------------------------------------------------------

    public int getHudScalePercent() {
        return hudScalePercent;
    }

    /** 카드 배율(0.5~2.0). */
    public float getHudScale() {
        return hudScalePercent / 100f;
    }

    public void setHudScalePercent(int percent) {
        this.hudScalePercent = Math.max(50, Math.min(200, percent));
        markDirty();
    }
}

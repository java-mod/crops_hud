package com.example.crophud.command;

import com.example.crophud.CropHudMod;
import com.example.crophud.client.HudEditScreen;
import com.example.crophud.crop.CropNaming;
import com.example.crophud.hud.HudAnchor;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;

/**
 * Root command: {@code /hud} (English) / {@code /허드} (Korean).
 *
 * <pre>
 *   /hud reset                  — reset the current harvest session
 *   /hud position <anchor>      — set HUD position to a preset anchor
 *   /hud position reset         — reset HUD position back to the default (top-right)
 *   /hud size <50-200>          — set HUD render scale as a percentage
 *   /hud edit                   — open the drag-and-drop HUD editor, which also has a
 *                                  live panel for background color/opacity/image/size
 *   /hud background on|off      — toggle the card background
 *   /hud background color <hex> — set the background color (RRGGBB)
 *   /hud background opacity <n> — set the background opacity (0–100)
 *   /hud background image on|off — use config/crophud/background.png instead of a color fill
 *   /hud pause <seconds>        — set idle pause delay (1–300 s)
 *   /hud lockcrop <crop>        — lock tracking to a specific crop
 *   /hud lockcrop off           — remove crop lock
 * </pre>
 */
public final class HudCommand {
    private static final SuggestionProvider<FabricClientCommandSource> POSITION_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(HudAnchor.commandAliases(), builder);

    private HudCommand() {
    }

    private static final SuggestionProvider<FabricClientCommandSource> CROP_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggest(CropNaming.koreanCommandNames(), builder);

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(buildRoot("hud",  "reset", "position", "edit", "background", "pause", "lockcrop", "size"));
        dispatcher.register(buildRoot("허드", "초기화", "위치",     "편집", "배경",        "대기시간", "작물고정", "크기"));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> buildRoot(
            String root, String resetLit, String positionLit, String editLit, String bgLit,
            String pauseLit, String lockCropLit, String sizeLit) {
        return ClientCommands.literal(root)
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(Component.translatable("crophud.command.hud.usage"));
                    return 1;
                })
                .then(buildReset(resetLit))
                .then(buildPosition(positionLit))
                .then(buildEdit(editLit))
                .then(buildBackground(bgLit))
                .then(buildPause(pauseLit))
                .then(buildLockCrop(lockCropLit))
                .then(buildSize(sizeLit));
    }

    // /hud reset
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildReset(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    CropHudMod.tracker().reset();
                    ctx.getSource().sendFeedback(Component.translatable("crophud.command.hud.reset"));
                    return 1;
                });
    }

    // /hud position <anchor>
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildPosition(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(Component.translatable("crophud.command.hud.position_usage"));
                    return 1;
                })
                .then(ClientCommands.literal("reset")
                        .executes(HudCommand::executePositionReset))
                .then(ClientCommands.literal("초기화")
                        .executes(HudCommand::executePositionReset))
                .then(ClientCommands.argument("anchor", StringArgumentType.greedyString())
                        .suggests(POSITION_SUGGESTIONS)
                        .executes(ctx -> {
                            String anchorId = StringArgumentType.getString(ctx, "anchor").trim();
                            if (!HudAnchor.isValid(anchorId)) {
                                ctx.getSource().sendError(Component.translatable(
                                        "crophud.command.hud.position_invalid", anchorId));
                                return 0;
                            }
                            HudAnchor anchor = HudAnchor.fromId(anchorId);
                            CropHudMod.tracker().setHudAnchor(anchor);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.position_set", anchor.displayName()));
                            return 1;
                        }));
    }

    // /hud position reset — back to the default anchor (top-right), clearing any custom drag position
    private static int executePositionReset(CommandContext<FabricClientCommandSource> ctx) {
        CropHudMod.tracker().setHudAnchor(HudAnchor.TOP_RIGHT);
        ctx.getSource().sendFeedback(Component.translatable(
                "crophud.command.hud.position_set", HudAnchor.TOP_RIGHT.displayName()));
        return 1;
    }

    // /hud edit  — scheduled for the next tick so the chat screen closes first
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildEdit(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        client.execute(() -> {
                            if (!(client.gui.screen() instanceof HudEditScreen)) {
                                client.gui.setScreen(new HudEditScreen());
                            }
                        });
                    }
                    return 1;
                });
    }

    // /hud pause <seconds>  — configures idle pause delay
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildPause(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    int current = CropHudMod.hudPositionStore().getIdlePauseSeconds();
                    ctx.getSource().sendFeedback(Component.translatable(
                            "crophud.command.hud.pause_status", current));
                    return 1;
                })
                .then(ClientCommands.argument("seconds", IntegerArgumentType.integer(1, 300))
                        .executes(ctx -> {
                            int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
                            CropHudMod.hudPositionStore().setIdlePauseSeconds(seconds);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.pause_set", seconds));
                            return 1;
                        }));
    }

    // /hud lockcrop <crop>  — lock tracking to a specific crop (or "off" to unlock)
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildLockCrop(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    if (CropHudMod.tracker().isLocked()) {
                        Item locked = CropHudMod.tracker().getLockedCropItem();
                        ctx.getSource().sendFeedback(Component.translatable(
                                "crophud.command.hud.lockcrop_current",
                                CropNaming.koreanName(locked)));
                    } else {
                        ctx.getSource().sendFeedback(Component.translatable(
                                "crophud.command.hud.lockcrop_usage"));
                    }
                    return 1;
                })
                .then(ClientCommands.literal("off")
                        .executes(ctx -> {
                            CropHudMod.tracker().unlockCrop();
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.lockcrop_off"));
                            return 1;
                        }))
                .then(ClientCommands.literal("해제")
                        .executes(ctx -> {
                            CropHudMod.tracker().unlockCrop();
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.lockcrop_off"));
                            return 1;
                        }))
                .then(ClientCommands.argument("crop", StringArgumentType.greedyString())
                        .suggests(CROP_SUGGESTIONS)
                        .executes(ctx -> {
                            String cropName = StringArgumentType.getString(ctx, "crop").trim();
                            Item crop = CropNaming.koreanAliases().get(cropName);
                            if (crop == null) {
                                ctx.getSource().sendError(Component.translatable(
                                        "crophud.command.cropprice.unknown_crop", cropName));
                                return 0;
                            }
                            CropHudMod.tracker().lockCrop(crop);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.lockcrop_set",
                                    CropNaming.koreanName(crop)));
                            return 1;
                        }));
    }

    // /hud background on|off
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildBackground(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    // No argument — show current state
                    boolean current = CropHudMod.hudPositionStore().isShowBackground();
                    ctx.getSource().sendFeedback(Component.translatable(
                            "crophud.command.hud.background_status",
                            Component.translatable(current
                                    ? "crophud.command.hud.background_on"
                                    : "crophud.command.hud.background_off")));
                    return 1;
                })
                .then(ClientCommands.literal("on")
                        .executes(ctx -> {
                            CropHudMod.hudPositionStore().setShowBackground(true);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_set",
                                    Component.translatable("crophud.command.hud.background_on")));
                            return 1;
                        }))
                .then(ClientCommands.literal("off")
                        .executes(ctx -> {
                            CropHudMod.hudPositionStore().setShowBackground(false);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_set",
                                    Component.translatable("crophud.command.hud.background_off")));
                            return 1;
                        }))
                .then(buildBackgroundColor("color"))
                .then(buildBackgroundColor("색상"))
                .then(buildBackgroundOpacity("opacity"))
                .then(buildBackgroundOpacity("투명도"))
                .then(buildBackgroundImage("image", "on", "off"))
                .then(buildBackgroundImage("이미지", "켜기", "끄기"));
    }

    // /hud background color <hex>  — sets the background base color (RRGGBB, '#' optional)
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildBackgroundColor(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    int current = CropHudMod.hudPositionStore().getBackgroundColor();
                    ctx.getSource().sendFeedback(Component.translatable(
                            "crophud.command.hud.background_color_status", toHex(current)));
                    return 1;
                })
                .then(ClientCommands.argument("hex", StringArgumentType.word())
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "hex");
                            Integer rgb = parseHexColor(raw);
                            if (rgb == null) {
                                ctx.getSource().sendError(Component.translatable(
                                        "crophud.command.hud.background_color_invalid", raw));
                                return 0;
                            }
                            CropHudMod.hudPositionStore().setBackgroundColor(rgb);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_color_set", toHex(rgb)));
                            return 1;
                        }));
    }

    // /hud background opacity <0-100>
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildBackgroundOpacity(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    int current = CropHudMod.hudPositionStore().getBackgroundOpacity();
                    ctx.getSource().sendFeedback(Component.translatable(
                            "crophud.command.hud.background_opacity_status", current));
                    return 1;
                })
                .then(ClientCommands.argument("percent", IntegerArgumentType.integer(0, 100))
                        .executes(ctx -> {
                            int percent = IntegerArgumentType.getInteger(ctx, "percent");
                            CropHudMod.hudPositionStore().setBackgroundOpacity(percent);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_opacity_set", percent));
                            return 1;
                        }));
    }

    // /hud background image on|off  — use config/crophud/background.png instead of a color fill
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildBackgroundImage(
            String lit, String onLit, String offLit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    boolean current = CropHudMod.hudPositionStore().isUseImageBackground();
                    ctx.getSource().sendFeedback(Component.translatable(
                            "crophud.command.hud.background_image_status",
                            Component.translatable(current
                                    ? "crophud.command.hud.background_on"
                                    : "crophud.command.hud.background_off")));
                    return 1;
                })
                .then(ClientCommands.literal(onLit)
                        .executes(ctx -> {
                            CropHudMod.hudPositionStore().setUseImageBackground(true);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_image_set",
                                    Component.translatable("crophud.command.hud.background_on")));
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_image_hint"));
                            return 1;
                        }))
                .then(ClientCommands.literal(offLit)
                        .executes(ctx -> {
                            CropHudMod.hudPositionStore().setUseImageBackground(false);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.background_image_set",
                                    Component.translatable("crophud.command.hud.background_off")));
                            return 1;
                        }));
    }

    // /hud size <50-200>  — sets the HUD card render scale as a percentage
    private static LiteralArgumentBuilder<FabricClientCommandSource> buildSize(String lit) {
        return ClientCommands.literal(lit)
                .executes(ctx -> {
                    int current = CropHudMod.hudPositionStore().getHudScalePercent();
                    ctx.getSource().sendFeedback(Component.translatable(
                            "crophud.command.hud.size_status", current));
                    return 1;
                })
                .then(ClientCommands.argument("percent", IntegerArgumentType.integer(50, 200))
                        .executes(ctx -> {
                            int percent = IntegerArgumentType.getInteger(ctx, "percent");
                            CropHudMod.hudPositionStore().setHudScalePercent(percent);
                            ctx.getSource().sendFeedback(Component.translatable(
                                    "crophud.command.hud.size_set", percent));
                            return 1;
                        }));
    }

    /** Parses an RRGGBB (optionally "#"-prefixed) color string; returns null when invalid. */
    private static Integer parseHexColor(String raw) {
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        if (hex.length() != 6) return null;
        try {
            return Integer.parseInt(hex, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String toHex(int rgb) {
        return String.format("%06X", rgb & 0xFFFFFF);
    }
}

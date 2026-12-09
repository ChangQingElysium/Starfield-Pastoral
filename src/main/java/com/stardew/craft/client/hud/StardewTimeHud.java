package com.stardew.craft.client.hud;

import com.stardew.craft.client.font.StardewFonts;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * 星露谷物语原版风格HUD
 * 完全按照原版坐标还原
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public class StardewTimeHud {
    
    // 纹理资源
    @SuppressWarnings("null")
    private static final ResourceLocation POINTER = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/cursor.png");
    @SuppressWarnings("null")
    private static final ResourceLocation SEASON_SPRING = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/spring.png");
    @SuppressWarnings("null")
    private static final ResourceLocation SEASON_SUMMER = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/summer.png");
    @SuppressWarnings("null")
    private static final ResourceLocation SEASON_FALL = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/fall.png");
    @SuppressWarnings("null")
    private static final ResourceLocation SEASON_WINTER = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/winter.png");
    @SuppressWarnings("null")
    private static final ResourceLocation WEATHER_SUNNY = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/sunny.png");
    private static final ResourceLocation CURSORS = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/cursors.png");
    @SuppressWarnings("null")
    private static final ResourceLocation WEATHER_GREEN_RAIN = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/green_rain_weather.png");
    private static final ResourceLocation WEATHER_RAINY = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/rainy.png");
    @SuppressWarnings("null")
    private static final ResourceLocation WEATHER_STORMY = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/stormy.png");
    @SuppressWarnings("null")
    private static final ResourceLocation WEATHER_SNOWY = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/snowy.png");
    @SuppressWarnings("null")
    private static final ResourceLocation WEATHER_WINDY_SPRING = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/windy_spring.png");
    @SuppressWarnings("null")
    private static final ResourceLocation WEATHER_WINDY_FALL = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/windy_fall.png");
    @SuppressWarnings("null")
    private static final ResourceLocation CALICO_RATING_ICON = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/gui/desert_festival/calico_rating_icon.png");
    
    // UI尺寸
    private static final int BG_WIDTH = StardewHudLayout.TIME_BG_WIDTH;
    private static final int BG_HEIGHT = StardewHudLayout.TIME_BG_HEIGHT;
    private static final int POINTER_WIDTH = 7;
    private static final int POINTER_HEIGHT = 19;
    private static final int ICON_WIDTH = 12;
    private static final int ICON_HEIGHT = 8;
    private static final int CALICO_RATING_ICON_WIDTH = 19;
    private static final int CALICO_RATING_ICON_HEIGHT = 21;
    
    // 指针旋转中心（在背景图内的坐标）
    private static final int POINTER_PIVOT_X = 22;
    private static final int POINTER_PIVOT_Y = 22;
    
    // 图标位置（在背景图内的坐标）
    private static final int WEATHER_X = 29;
    private static final int WEATHER_Y = 17;
    private static final int SEASON_X = 53;
    private static final int SEASON_Y = 17;
    private static final float HUD_FONT_SCALE = 0.75F;
    private static final int SDV_TEXT_COLOR = 0xFF56160C;
    private static final int SDV_TEXT_SHADOW = 0xFFDD9454;
    
    private static StardewTimeManager clientTimeCache = new StardewTimeManager();
    private static volatile boolean timeSyncedFromServer = false;
    private static MoneyDial moneyDial = new MoneyDial(8, true);
    private static int moneyShakeTimer = 0;
    private static int desertFestivalMineRating = 0;
    private static int desertFestivalMineRatingShakeTimer = 0;
    private static boolean fairFishingHudActive = false;
    private static int fairFishingRemainingMs = 0;
    private static int fairFishingScore = 0;
    private static java.util.List<com.stardew.craft.network.payload.IceFishingHudStatePayload.Standing> iceStandings = java.util.List.of();
    private static boolean iceFishingHudActive = false;
    private static int iceFishingRemainingMs = 0;
    private static int iceFishingFishCaught = 0;
    @SuppressWarnings("unused")
    private static boolean moneyInitialized = false;
    
    // 对标 SDV DayTimeMoneyBox.timeShakeTimer — 深夜时钟抖动
    private static int timeShakeTimer = 0;

    public static void updateClientTime(StardewTimeManager timeData) {
        clientTimeCache = timeData;
        timeSyncedFromServer = true;
        refreshTerrainSeason(timeData.getCurrentSeason());
    }

    private static void refreshTerrainSeason(int season) {
        com.stardew.craft.block.tree.StardewLeavesBlock.updateClientSeason(season);
        com.stardew.craft.block.decor.IceCreamStandBlock.updateClientSeason(season);
        com.stardew.craft.block.decor.PlazaDisplayBlock.updateClientSeason(season);
        if (com.stardew.craft.client.model.terrain.TerrainSeasonTextures.updateSeason(season)) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) minecraft.levelRenderer.allChanged();
        }
    }

    public static boolean isTimeSynced() {
        return timeSyncedFromServer;
    }

    public static void resetTimeSync() {
        timeSyncedFromServer = false;
        refreshTerrainSeason(-1);
        fairFishingHudActive = false;
        iceFishingHudActive = false;
        FestivalCurrencyHudState.reset();
    }
    
    public static void updateClientMoney(int money) {
        // MoneyDial会在draw时自动处理动画，这里只需要标记已初始化
        moneyInitialized = true;
    }
    
    public static void triggerMoneyShake() {
        moneyShakeTimer = 100;
    }

    /** SDV parity: dayTimeMoneyBox.moneyShakeTimer = millis (e.g. 1000 ms for insufficient funds). */
    public static void triggerMoneyShake(int millis) {
        moneyShakeTimer = Math.max(moneyShakeTimer, millis);
    }

    public static void updateDesertFestivalMineRating(int displayRating, boolean shake) {
        desertFestivalMineRating = Math.max(0, displayRating);
        if (shake) {
            desertFestivalMineRatingShakeTimer = Math.max(desertFestivalMineRatingShakeTimer, 1500);
        }
    }
    
    public static StardewTimeManager getClientTimeCache() {
        return clientTimeCache;
    }
    
    /**
     * 触发时钟抖动效果（对标 SDV dayTimeMoneyBox.timeShakeTimer = 2000）
     * 2000ms ≈ 40 ticks
     */
    public static void triggerTimeShake() {
        timeShakeTimer = 2000;
    }
    
    /**
     * 根据季节编号获取对应的季节图标
     * @param season 季节编号 (0=春季, 1=夏季, 2=秋季, 3=冬季)
     * @return 对应季节的ResourceLocation
     */
    private static ResourceLocation getSeasonIcon(int season) {
        return switch (season) {
            case 0 -> SEASON_SPRING;
            case 1 -> SEASON_SUMMER;
            case 2 -> SEASON_FALL;
            case 3 -> SEASON_WINTER;
            default -> SEASON_SPRING; // 默认春季
        };
    }
    
    /**
     * 根据天气类型获取对应的天气图标
     * @param weather 天气类型 (Sun, Rain, Storm, Snow, WindSpring, WindFall, Festival)
     * @return 对应天气的ResourceLocation
     */
    private static ResourceLocation getWeatherIcon(String weather) {
        return switch (weather) {
            case "GreenRain" -> WEATHER_GREEN_RAIN;
            case "Rain" -> WEATHER_RAINY;
            case "Storm" -> WEATHER_STORMY;
            case "Snow" -> WEATHER_SNOWY;
            case "WindSpring" -> WEATHER_WINDY_SPRING;
            case "WindFall" -> WEATHER_WINDY_FALL;
            case "Festival" -> WEATHER_SUNNY; // 节日用晴天图标
            default -> WEATHER_SUNNY; // 默认晴天
        };
    }
    
    /** Shared by rendering and the addon API so visibility rules cannot diverge. */
    public static boolean isMainHudVisible() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator()
                || mc.screen instanceof StardewHudLayoutEditorScreen) return false;
        boolean dimension = mc.level.dimension() == ModDimensions.STARDEW_VALLEY
                || mc.level.dimension() == com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING;
        return dimension && (!FestivalHudState.hidden() || FestivalCurrencyHudState.active() || isCasinoCurrencyActive());
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (mc.screen instanceof StardewHudLayoutEditorScreen) {
            return;
        }
        @SuppressWarnings("null")
        boolean spectator = mc.player.isSpectator();
        if (mc.options.hideGui || spectator) {
            return;
        }
        
        @SuppressWarnings("null")
        boolean isStardewDimension = mc.level.dimension() == ModDimensions.STARDEW_VALLEY 
            || mc.level.dimension() == com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING;
        if (!isStardewDimension) {
            return;
        }

        if (!isMainHudVisible()) {
            renderFairFishingHud(event.getGuiGraphics());
            renderIceFishingHud(event.getGuiGraphics());
            return;
        }
        
        renderStardewHUD(event.getGuiGraphics());
        renderFairFishingHud(event.getGuiGraphics());
        renderIceFishingHud(event.getGuiGraphics());
    }
    
    @SuppressWarnings("null")
    private static void renderStardewHUD(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        StardewHudLayout.Placement placement = StardewHudLayout.current(screenWidth, screenHeight);
        renderMainHudAt(graphics, placement.x(), placement.y(), placement.scale());
        renderAttachedCurrency(graphics, placement);
        renderDesertFestivalMineRating(graphics);
        StardewAddonHudBridge.renderPost(graphics, screenWidth, screenHeight, placement);
    }

    static void renderPreview(GuiGraphics graphics, int x, int y, float scale) {
        renderMainHudAt(graphics, x, y, scale);
    }

    /** Framebuffer pixels per DayTimeMoneyBox art pixel for the box being drawn (4 at the default size). */
    private static int artZoom = 4;

    private static void renderMainHudAt(GuiGraphics graphics, int x, int y, float renderScale) {
        artZoom = Math.max(1, Math.round(renderScale
                * (float) Math.max(1.0D, Minecraft.getInstance().getWindow().getGuiScale())));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(renderScale, renderScale, 1.0F);
        try {
            // DayTimeMoneyBox.draw: Cursors (333,431,71,43), pixelZoom 4.
            CommonGuiTextures.drawDayTimeMoneyBox(graphics, 0, 0);

            // 2. 渲染天气图标（位置29,16）
            Minecraft mc = Minecraft.getInstance();
            String currentWeather = com.stardew.craft.weather.ClientWeatherCache.getCurrentWeather(mc.level.dimension());
            if ("Wedding".equals(currentWeather)) {
                graphics.blit(CURSORS, WEATHER_X, WEATHER_Y, 317, 421, ICON_WIDTH, ICON_HEIGHT, 704, 2256);
            } else {
                graphics.blit(getWeatherIcon(currentWeather), WEATHER_X, WEATHER_Y, 0, 0,
                        ICON_WIDTH, ICON_HEIGHT, ICON_WIDTH, ICON_HEIGHT);
            }

            // 3. 渲染季节图标（位置53,16）
            ResourceLocation seasonIcon = getSeasonIcon(clientTimeCache.getCurrentSeason());
            graphics.blit(seasonIcon, SEASON_X, SEASON_Y, 0, 0,
                    ICON_WIDTH, ICON_HEIGHT, ICON_WIDTH, ICON_HEIGHT);

            // 4. 渲染旋转指针
            renderPointer(graphics, 0, 0);

            // 5. 渲染文字信息
            renderText(graphics);
        } finally {
            graphics.pose().popPose();
        }
    }
    
    /**
     * 渲染时钟指针
     * 旋转中心在(19, 20)，从0度逆时针转到180度
     * 6:00 AM = 0度（正着），2:00 AM = 180度（倒着）
     */
    @SuppressWarnings("null")
    private static void renderPointer(GuiGraphics graphics, int hudX, int hudY) {
        float angle = calculatePointerAngle();
        
        graphics.pose().pushPose();
        
        // 移动到指针底部旋转中心
        graphics.pose().translate(
            hudX + POINTER_PIVOT_X, 
            hudY + POINTER_PIVOT_Y, 
            0
        );
        
        // 逆时针旋转（负角度）
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-angle));
        
        // 绘制指针（底部中心对齐）
        graphics.blit(POINTER, 
            -3, -17,
            0, 0, 
            POINTER_WIDTH, POINTER_HEIGHT, 
            POINTER_WIDTH, POINTER_HEIGHT);
        
        graphics.pose().popPose();
    }
    
    /**
     * 计算指针角度
     * 6:00 AM (360分钟) = 180度（反向起点）
     * 2:00 AM (1560分钟) = 0度（正向终点）
     * 顺时针旋转180度
     */
    private static float calculatePointerAngle() {
        int currentTime = clientTimeCache.getCurrentTime();
        
        int offset = currentTime - 360;  // 从6:00 AM开始
        if (offset < 0) offset = 0;
        if (offset > 1200) offset = 1200;
        
        // 从180度开始，顺时针转到0度
        return 180.0f - (offset / 1200.0f) * 180.0f;
    }
    
    /**
     * 渲染文字信息：日期、时间、金钱
     */
    private static void renderText(GuiGraphics graphics) {
        int currentTime = clientTimeCache.getCurrentTime();
        int currentDay = clientTimeCache.getCurrentDay();

        String language = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase(java.util.Locale.ROOT);
        boolean korean = language.startsWith("ko");
        Font clockFont = korean ? StardewFonts.small() : StardewFonts.dialogue();
        StardewFonts.Role clockRole = korean ? StardewFonts.Role.SMALL : StardewFonts.Role.DIALOGUE;

        String weekdayName = getWeekdayName(currentDay);
        String dateStr = I18n.get("stardewcraft.hud.date_format", currentDay, weekdayName);
        float clockLineHeight = StardewFonts.lineHeight(clockRole);
        float dateScale = com.stardew.craft.client.gui.common.GuiLayoutMath.fitTextScale(
                HUD_FONT_SCALE, clockFont.width(dateStr), clockLineHeight, 38.0F, 9.0F);
        float dateX = 333.0F * 0.5625F / 4.0F - clockFont.width(dateStr) * dateScale / 2.0F;
        float dateY = 431.0F * 0.1F / 4.0F - clockLineHeight * dateScale / 2.0F;
        drawHudTextWithShadow(graphics, clockFont, dateStr, dateX, dateY, SDV_TEXT_COLOR, korean || isLongWordLanguage(language), dateScale);

        String timeStr = formatClockTime(currentTime, language);
        boolean isLateNight = currentTime >= 1440;
        int timeColor = isLateNight ? 0xFFFF0000 : SDV_TEXT_COLOR;
        // SDV DayTimeMoneyBox.draw parity: while shouldTimePass() is false, the time text spends
        // one second at full brightness and one second at 50% intensity. A black screen fade is
        // explicitly excluded by the original nofade condition.
        boolean blackFadeActive = com.stardew.craft.cutscene.runtime.EventScreenFade.isActive();
        timeColor = pausedTimeTextColor(
            timeColor,
            com.stardew.craft.client.StardewClientTimeState.isTimeFrozenCurrentLevel(),
            blackFadeActive,
            Util.getMillis()
        );
        
        if (timeShakeTimer > 0) {
            timeShakeTimer -= (int)(Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() * 50);
        }
        float timeShakeX = timeShakeTimer > 0 ? (float)(Math.random() * 5.0D - 2.0D) / 4.0F : 0.0F;
        float timeShakeY = timeShakeTimer > 0 ? (float)(Math.random() * 5.0D - 2.0D) / 4.0F : 0.0F;
        float timeScale = com.stardew.craft.client.gui.common.GuiLayoutMath.fitTextScale(
                HUD_FONT_SCALE, clockFont.width(timeStr), clockLineHeight, 38.0F, 9.0F);
        float timeX = 333.0F * 0.55F / 4.0F - clockFont.width(timeStr) * timeScale / 2.0F + timeShakeX;
        float timeY = 431.0F * 0.31F / 4.0F - clockLineHeight * timeScale / 2.0F + timeShakeY;
        drawHudTextWithShadow(graphics, clockFont, timeStr, timeX, timeY, timeColor, korean || isLongWordLanguage(language), timeScale);

        if (moneyShakeTimer > 0) {
            moneyShakeTimer -= (int)(Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() * 50);
        }
        float shakeX = moneyShakeTimer > 0 ? (float)(Math.random() * 7.0D - 3.0D) / 4.0F : 0.0F;
        float shakeY = moneyShakeTimer > 0 ? (float)(Math.random() * 7.0D - 3.0D) / 4.0F : 0.0F;
        graphics.pose().pushPose();
        graphics.pose().translate(shakeX, shakeY, 0.0F);
        CommonGuiTextures.drawMoneyBox(graphics, 7, 43, 1.0F);
        moneyDial.draw(graphics, 17, 49, ClientPlayerDataCache.getMoney());
        graphics.pose().popPose();
    }

    private static String formatClockTime(int totalMinutes, String language) {
        int hour24 = Math.floorMod(totalMinutes / 60, 24);
        int minute = Math.floorMod(totalMinutes, 60) / 10 * 10;
        boolean twentyFourHour = language.startsWith("ru") || language.startsWith("zh")
                || language.startsWith("pt") || language.startsWith("es") || language.startsWith("de")
                || language.startsWith("th") || language.startsWith("fr") || language.startsWith("tr")
                || language.startsWith("hu");
        if (twentyFourHour) {
            return String.format(java.util.Locale.ROOT, "%02d:%02d", hour24, minute);
        }
        int hour12 = hour24 % 12;
        if (hour12 == 0) {
            hour12 = language.startsWith("ja") ? 0 : 12;
        }
        String base = String.format(java.util.Locale.ROOT, "%d:%02d", hour12, minute);
        String marker = I18n.get(hour24 < 12 || totalMinutes >= 1440
                ? "stardewcraft.shop.hours.am"
                : "stardewcraft.shop.hours.pm");
        if (language.startsWith("ja")) {
            return marker + " " + base;
        }
        if (language.startsWith("ko")) {
            return base + marker;
        }
        return language.startsWith("en") || language.startsWith("it") ? base + " " + marker : base;
    }

    private static boolean isLongWordLanguage(String language) {
        return language.startsWith("ru") || language.startsWith("de");
    }

    private static void drawHudTextWithShadow(GuiGraphics graphics, Font font, String text,
                                              float x, float y, int color, boolean compactShadow, float textScale) {
        // Whole framebuffer pixels per glyph pixel (SDV: 3 at pixelZoom 4) and a pixel-aligned origin and shadow.
        int glyph = Math.max(1, (int) Math.floor(textScale * artZoom + 1.0E-3F));
        textScale = glyph / (float) artZoom;
        x = Math.round(x * artZoom) / (float) artZoom;
        y = Math.round(y * artZoom) / (float) artZoom;
        float shadowX = Math.min(-1, Math.round((compactShadow ? -2.0F / 3.0F : -1.0F) * glyph)) / (float) glyph;
        float shadowY = Math.max(1, Math.round((compactShadow ? 2.0F / 3.0F : 1.0F) * glyph)) / (float) glyph;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(textScale, textScale, 1.0F);
        drawHudTextAt(graphics, font, text, shadowX, shadowY, SDV_TEXT_SHADOW);
        drawHudTextAt(graphics, font, text, shadowX, 0.0F, SDV_TEXT_SHADOW);
        drawHudTextAt(graphics, font, text, 0.0F, shadowY, SDV_TEXT_SHADOW);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    private static void drawHudTextAt(GuiGraphics graphics, Font font, String text,
                                      float x, float y, int color) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    static int pausedTimeTextColor(int baseColor, boolean timeFrozen, boolean blackFadeActive, long elapsedMillis) {
        boolean fullBrightness = !timeFrozen || blackFadeActive || elapsedMillis % 2000L > 1000L;
        if (fullBrightness) {
            return baseColor;
        }
        int red = ((baseColor >>> 16) & 0xFF) / 2;
        int green = ((baseColor >>> 8) & 0xFF) / 2;
        int blue = (baseColor & 0xFF) / 2;
        return 0x80000000 | (red << 16) | (green << 8) | blue;
    }

    public static void setFairFishingHudState(boolean active, int remainingMs, int score) {
        fairFishingHudActive = active;
        fairFishingRemainingMs = Math.max(0, remainingMs);
        fairFishingScore = Math.max(0, score);
    }

    public static void setIceFishingHudState(boolean active, int remainingMs, int fishCaught,
            java.util.List<com.stardew.craft.network.payload.IceFishingHudStatePayload.Standing> standings) {
        iceStandings = standings;
        iceFishingHudActive = active;
        iceFishingRemainingMs = Math.max(0, remainingMs);
        iceFishingFishCaught = Math.max(0, fishCaught);
    }

    private static void renderFairFishingHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!fairFishingHudActive || mc.player == null || mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        int seconds = Math.max(0, (int) Math.ceil(fairFishingRemainingMs / 1000.0D));
        String time = String.format("%d:%02d", seconds / 60, seconds % 60);
        StardewHudLayout.Placement placement = StardewHudLayout.current(
                Config.HudElement.FESTIVAL_SCORE, graphics.guiWidth(), graphics.guiHeight());
        graphics.pose().pushPose();
        graphics.pose().translate(placement.x(), placement.y(), 0.0F);
        graphics.pose().scale(placement.scale(), placement.scale(), 1.0F);
        drawBorderedText(graphics, StardewFonts.dialogue(), I18n.get("stardewcraft.fair.fishing.score", fairFishingScore), 0, 0, 0xFFFFFFFF, 0xFF000000);
        drawBorderedText(graphics, StardewFonts.dialogue(), I18n.get("stardewcraft.fair.fishing.time", time), 0, 32, 0xFFFFFFFF, 0xFF000000);
        graphics.pose().popPose();
    }

    private static void renderIceFishingHud(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (!iceFishingHudActive || mc.player == null || mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        int seconds = Math.max(0, (int) Math.ceil(iceFishingRemainingMs / 1000.0D));
        String time = String.format("%d:%02d", seconds / 60, seconds % 60);
        StardewHudLayout.Placement placement = StardewHudLayout.current(
                Config.HudElement.FESTIVAL_SCORE, graphics.guiWidth(), graphics.guiHeight());
        graphics.pose().pushPose();
        graphics.pose().translate(placement.x(), placement.y(), 0.0F);
        graphics.pose().scale(placement.scale(), placement.scale(), 1.0F);
        graphics.fill(0, 0, 34, 32, 0xC0000000);
        graphics.blit(ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/festival_ice_score_fish.png"),
                4, 0, 0, 0, 16, 16, 16, 16);
        drawBorderedText(graphics, mc.font, Integer.toString(iceFishingFishCaught), 20, 5, 0xFFFFFFFF, 0xFF000000);
        drawBorderedText(graphics, mc.font, time, 4, 20, 0xFFFFFFFF, 0xFF000000);
        graphics.pose().popPose();
        if (iceStandings.size() < 2) return;
        graphics.pose().pushPose();
        graphics.pose().translate(8, graphics.guiHeight() - 8, 0);
        graphics.pose().scale(placement.scale(), placement.scale(), 1);
        int row = -iceStandings.size() * (mc.font.lineHeight + 2);
        for (var standing : iceStandings) {
            drawBorderedText(graphics, mc.font, standing.name() + "  " + standing.fish(), 0, row, 0xFFFFFFFF, 0xFF000000);
            row += mc.font.lineHeight + 2;
        }
        graphics.pose().popPose();
    }

    private static void renderAttachedCurrency(GuiGraphics graphics, StardewHudLayout.Placement placement) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) {
            return;
        }
        boolean festivalCurrency = FestivalCurrencyHudState.active();
        boolean casinoCurrency = !festivalCurrency && isCasinoCurrencyActive();
        if (!festivalCurrency && !casinoCurrency) {
            return;
        }
        byte type = FestivalCurrencyHudState.currencyType();
        int count = casinoCurrency
                ? ClientPlayerDataCache.getClubCoins()
                : type == FestivalCurrencyHudState.CALICO_EGG
                ? player.getInventory().countItem(ModItems.CALICO_EGG.get())
                : ClientPlayerDataCache.getFairStarTokens();
        // Club.drawOverlays: SpriteText.drawStringWithScrollBackground(coinBuffer + coins) with the currency
        // sprite (drawWithShadow, one art pixel down-left) sitting in the coin buffer. Kept beside the quest
        // button so it follows the user's HUD layout instead of the fixed (64, 16) screen corner.
        Font font = Minecraft.getInstance().font;
        Component shown = StardewFonts.bannerTitle(Component.literal(String.valueOf(count)));
        int iconWidth = type == FestivalCurrencyHudState.CALICO_EGG && !casinoCurrency ? 16 : 10;
        int textWidth = iconWidth + 2 + font.width(shown);
        int scrollRight = 50;
        int textX = scrollRight - 12 - textWidth;
        int textY = 61;
        graphics.pose().pushPose();
        graphics.pose().translate(placement.x(), placement.y(), 0.0F);
        graphics.pose().scale(placement.scale(), placement.scale(), 1.0F);
        com.stardew.craft.client.gui.common.CommonGuiTextures.drawScrollBanner(graphics, textX, textY - 3, textWidth, 1.0F);
        if (casinoCurrency) {
            drawWithShadow(graphics, textX + 1, textY + 1, 211, 373, 9, 10);
        } else if (type == FestivalCurrencyHudState.FAIR_STAR_TOKEN) {
            drawWithShadow(graphics, textX + 1, textY + 2, 338, 400, 8, 8);
        } else {
            com.stardew.craft.client.gui.common.CommonGuiTextures.drawItem(graphics,
                    new net.minecraft.world.item.ItemStack(ModItems.CALICO_EGG.get()), textX, textY - 2, 1.0F);
        }
        graphics.drawString(font, shown, textX + iconWidth + 2, textY, 0xFFFFFFFF, false);
        graphics.pose().popPose();
    }

    /** Utility.drawWithShadow: the sprite in black at 35% one art pixel down-left, then the sprite. */
    private static void drawWithShadow(GuiGraphics graphics, int x, int y, int u, int v, int w, int h) {
        com.stardew.craft.client.gui.common.sdv.SdvUi.cursorsTint(graphics, x - 1, y + 1, u, v, w, h, 0x59000000);
        com.stardew.craft.client.gui.common.sdv.SdvUi.cursors(graphics, x, y, u, v, w, h);
    }

    private static boolean isCasinoCurrencyActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null
                || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || mc.screen instanceof com.stardew.craft.client.gui.casino.CalicoJackScreen
                || mc.screen instanceof com.stardew.craft.client.gui.casino.SlotsScreen) {
            return false;
        }
        return com.stardew.craft.interior.InteriorRegionRegistry.fixedInteriorAt(
                        mc.player.blockPosition())
                .map(region -> region.id().equals("casino"))
                .orElse(false);
    }

    private static void drawBorderedText(GuiGraphics graphics, Font font, String text, int x, int y, int color, int borderColor) {
        graphics.drawString(font, text, x - 1, y, borderColor, false);
        graphics.drawString(font, text, x + 1, y, borderColor, false);
        graphics.drawString(font, text, x, y - 1, borderColor, false);
        graphics.drawString(font, text, x, y + 1, borderColor, false);
        graphics.drawString(font, text, x, y, color, false);
    }

    private static void renderDesertFestivalMineRating(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null
                || mc.level.dimension() != com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING
                || desertFestivalMineRating <= 0) {
            return;
        }
        int currentFloor = (int) Math.max(0, Math.round(player.getZ() / com.stardew.craft.mining.MiningCoordinates.FLOOR_SPACING));
        if (currentFloor <= 120) {
            return;
        }
        if (desertFestivalMineRatingShakeTimer > 0) {
            desertFestivalMineRatingShakeTimer -= (int)(mc.getTimer().getRealtimeDeltaTicks() * 50);
        }

        int iconW = CALICO_RATING_ICON_WIDTH;
        int iconH = CALICO_RATING_ICON_HEIGHT;
        StardewHudLayout.Placement placement = StardewHudLayout.current(
                Config.HudElement.FESTIVAL_CURRENCY, graphics.guiWidth(), graphics.guiHeight());
        int x = 0;
        int y = (Config.HudElement.FESTIVAL_CURRENCY.baseHeight() - iconH) / 2;
        graphics.pose().pushPose();
        graphics.pose().translate(placement.x(), placement.y(), 0.0F);
        graphics.pose().scale(placement.scale(), placement.scale(), 1.0F);
        // Whole framebuffer pixels per glyph pixel for the 0.75 rating digits.
        int zoom = Math.max(1, Math.round(placement.scale() * (float) mc.getWindow().getGuiScale()));
        float digitScale = Math.max(1, Math.round(0.75F * zoom)) / (float) zoom;
        if (desertFestivalMineRatingShakeTimer > 0) {
            x += (int)(Math.random() * 7 - 3);
            y += (int)(Math.random() * 7 - 3);
            drawCenteredScaledText(graphics, StardewFonts.dialogue(), "+1", x + iconW / 2, y - 10, 0xFFFFFFFF, digitScale, true);
        }
        graphics.blit(CALICO_RATING_ICON, x, y, iconW, iconH, 0, 0,
            CALICO_RATING_ICON_WIDTH, CALICO_RATING_ICON_HEIGHT,
            CALICO_RATING_ICON_WIDTH, CALICO_RATING_ICON_HEIGHT);
        String rating = String.valueOf(desertFestivalMineRating);
        drawCenteredScaledText(graphics, StardewFonts.dialogue(), rating, x + iconW / 2, y + iconH / 2 - 1, 0xFF3F2A13, digitScale, true);
        graphics.pose().popPose();
    }

    private static void drawCenteredScaledText(GuiGraphics graphics, Font font, String text, int centerX, int centerY,
                                               int color, float scale, boolean shadow) {
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1.0F);
        int x = Math.round((centerX - font.width(text) * scale / 2.0F) / scale);
        int y = Math.round((centerY - font.lineHeight * scale / 2.0F) / scale);
        graphics.drawString(font, text, x, y, color, shadow);
        graphics.pose().popPose();
    }
    
    /**
     * 获取星期名称 (每月1日是周一)
     */
    @SuppressWarnings("null")
    private static String getWeekdayName(int day) {
        String[] weekdayKeys = {
            "stardewcraft.hud.monday",
            "stardewcraft.hud.tuesday", 
            "stardewcraft.hud.wednesday",
            "stardewcraft.hud.thursday",
            "stardewcraft.hud.friday",
            "stardewcraft.hud.saturday",
            "stardewcraft.hud.sunday"
        };
        int index = Math.floorMod(day - 1, 7);
        return net.minecraft.client.resources.language.I18n.get(weekdayKeys[index]);
    }
}

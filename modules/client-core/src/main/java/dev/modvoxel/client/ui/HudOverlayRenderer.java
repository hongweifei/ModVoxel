package dev.modvoxel.client.ui;

import dev.modvoxel.client.scene.HotbarSlot;

/**
 * 在基础 {@code HudBuilder} 几何体顶部绘制内聚 UIHUD 层：选定的槽位脉冲轮廓、每槽位耐久条、副手槽位、生命/饥饿/空气/装甲条、XP 条和水平、boss 条、动作条和上下文十字线标记。几何图形以转换为虚拟单位的帧缓冲区像素镜像基本热栏，因此两个层以任何
 * DPI 比例对齐。Toast 由主机覆盖堆栈绘制。
 */
public final class HudOverlayRenderer {

    private HudOverlayRenderer() {
    }

    private record Hotbar(int startX, int y, int slot, int gap, int totalWidth) {
    }

    private static Hotbar hotbar(UiPainter painter) {
        UiViewport viewport = painter.viewport();
        int width = viewport.framebufferWidth();
        int height = viewport.framebufferHeight();
        int slot = Math.max(30, Math.min(64, height / 15));
        int gap = Math.max(2, Math.round(slot * 0.08f));
        int totalWidth = 9 * slot + 8 * gap;
        int startX = (width - totalWidth) / 2;
        int y0 = height - slot - Math.max(10, Math.round(height * 0.04f));
        return new Hotbar(startX, y0, slot, gap, totalWidth);
    }

    public static void draw(UiPainter painter, HudState state) {
        if (state == null) {
            return;
        }
        UiViewport viewport = painter.viewport();
        if (viewport.framebufferWidth() <= 0 || viewport.framebufferHeight() <= 0) {
            return;
        }
        float scale = viewport.scale();
        Hotbar bar = hotbar(painter);
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        int selected = state.selectedSlot();
        if (state.damageFlash() > 0.0f) {
            painter.fill(viewport.canvas(), palette.danger(), state.damageFlash() * 0.35f);
        }
        if (state.lowHealth() > 0.0f) {
            float pulse = painter.reducedMotion() ? 0.75f : 0.65f + 0.18f * (float) Math.sin(painter.timeSeconds() * 3.2);
            painter.vignette(viewport.canvas(), palette.danger(), state.lowHealth() * pulse);
        }

        // 选定的-槽位脉冲轮廓（基本选择周围微妙的附加突出显示）。
        float pulse = selectedSlotPulse(painter.timeSeconds(), painter.reducedMotion());
        float selectedX = (bar.startX() + selected * (bar.slot() + bar.gap())) / scale + 2.0f;
        float selectedY = bar.y() / scale + 2.0f;
        float selectedSize = bar.slot() / scale - 4.0f;
        painter.strokeRound(selectedX, selectedY, selectedSize, selectedSize, theme.radii().sm(), 2.0f / scale,
                palette.accent(), state.minimal() ? 0.35f : pulse);

        // 将基础 HUD 的平面颜色四边形替换为真实的程序物品图标并重新绘制
        // 顶部的堆栈计数徽章。图标是缓存的运行长度位图，因此没有每个帧像素的工作。
        for (int index = 0; index < 9; index++) {
            UiIcon icon = state.iconAt(index);
            if (icon == null) {
                continue;
            }
            float x = bar.startX() + index * (bar.slot() + bar.gap());
            float inset = bar.slot() * 0.14f;
            float iconX = (x + inset) / scale;
            float iconY = (bar.y() + inset) / scale;
            float iconSize = (bar.slot() - inset * 2.0f) / scale;
            painter.fillRound(iconX, iconY, iconSize, iconSize, theme.radii().sm(), palette.surfaceSunken(), 0.82f);
            float iconInset = 2.0f / scale;
            icon.draw(painter, iconX + iconInset, iconY + iconInset, iconSize - iconInset * 2.0f,
                    iconSize - iconInset * 2.0f, 1.0f);
            HotbarSlot slot = index < state.hotbar().size() ? state.hotbar().get(index) : HotbarSlot.EMPTY;
            if (slot.count() > 1) {
                String count = Integer.toString(slot.count());
                float w = painter.measureWidth(count, UiTextRole.CAPTION);
                float h = painter.measureHeight(UiTextRole.CAPTION);
                float bx = (x + bar.slot() - 2.0f) / scale - w;
                float by = (bar.y() + bar.slot() - 2.0f) / scale - h;
                painter.fillRound(bx - 2.0f, by - 1.0f, w + 4.0f, h + 2.0f,
                        theme.radii().sm(), palette.surface(), 0.82f);
                painter.text(count, bx, by, UiTextRole.CAPTION, palette.text(), 1.0f,
                        dev.modvoxel.client.text.TextAlignment.LEFT);
            }
        }

        // 每槽位耐久条。
        for (int index = 0; index < 9; index++) {
            float durability = state.durabilityAt(index);
            if (durability < 0.0f || durability >= 0.999f) {
                continue;
            }
            float x = bar.startX() + index * (bar.slot() + bar.gap());
            float inset = bar.slot() * 0.16f;
            float barY = bar.y() + bar.slot() - 5.0f;
            float barW = bar.slot() - inset * 2.0f;
            int color = durability > 0.5f ? palette.success() : (durability > 0.25f ? palette.warning() : palette.danger());
            float durX = (x + inset) / scale;
            float durY = barY / scale;
            float durW = barW / scale;
            float durH = 3.0f / scale;
            painter.fill(durX, durY, durW, durH, 0x101318, 0.9f);
            painter.fill(durX, durY, durW * durability, durH, color, 0.98f);
        }

        if (state.minimal()) {
            return;
        }

        // 副手槽位位于热键栏左侧。
        if (state.offhand().occupied()) {
            int offX = bar.startX() - bar.slot() - bar.gap() * 2;
            UiRect offRect = new UiRect(offX / scale, bar.y() / scale, bar.slot() / scale, bar.slot() / scale);
            painter.fillRound(offRect, theme.radii().sm(), palette.surfaceRaised(), 0.78f);
            painter.strokeRound(offRect, theme.radii().sm(), 1.0f / scale, palette.border(), 0.9f);
            float inset = bar.slot() * 0.2f;
            UiRect icon = new UiRect((offX + inset) / scale, (bar.y() + inset) / scale,
                    (bar.slot() - inset * 2.0f) / scale, (bar.slot() - inset * 2.0f) / scale);
            if (state.offhandIcon() != null) {
                painter.fillRound(icon.inset(1.5f / scale), theme.radii().sm(), palette.surfaceSunken(), 0.85f);
                state.offhandIcon().draw(painter, icon.inset(2.0f / scale), 1.0f);
            } else {
                painter.fillRound(icon, theme.radii().sm(), state.offhand().colorRgb(), 1.0f);
            }
            if (state.offhand().count() > 1) {
                UiRect textArea = new UiRect(offRect.x(), offRect.y(), offRect.width(), offRect.height());
                painter.textInRect(Integer.toString(state.offhand().count()), textArea, UiTextRole.CAPTION,
                        palette.text(), 1.0f);
            }
        }

        float hotbarTop = bar.y() / scale;
        float hotbarLeft = bar.startX() / scale;
        float hotbarWidth = bar.totalWidth() / scale;

        // 快捷栏上方的生存栏。
        HudState.Bars status = state.bars();
        if (status.any()) {
            float icon = Math.max(9.0f, bar.slot() * 0.2f) / scale;
            float iconGap = 2.0f / scale;
            float rowWidth = 10.0f * (icon + iconGap) - iconGap;
            float rowY = hotbarTop - icon - 4.0f / scale;
            if (status.health() != null) {
                drawSegmentRow(painter, hotbarLeft, rowY, icon, iconGap, 10, status.health() / HudState.HEALTH_MAX,
                        status.health() / HudState.HEALTH_MAX > 0.5f ? palette.success() : palette.danger());
            }
            if (status.hunger() != null) {
                drawSegmentRow(painter, hotbarLeft + hotbarWidth - rowWidth, rowY, icon, iconGap, 10,
                        status.hunger() / HudState.HUNGER_MAX, palette.warning());
            }
            if (status.armor() != null) {
                drawSegmentRow(painter, hotbarLeft, rowY - icon - 3.0f / scale, icon, iconGap, 10,
                        status.armor() / HudState.ARMOR_MAX, palette.focus());
            }
            if (status.air() != null && status.air() < HudState.AIR_MAX) {
                drawSegmentRow(painter, hotbarLeft + hotbarWidth - rowWidth, rowY - icon - 3.0f / scale,
                        icon, iconGap, 10, status.air() / HudState.AIR_MAX, palette.focus());
            }
            float xpY = hotbarTop - 6.0f / scale;
            UiRect xpTrack = new UiRect(hotbarLeft, xpY, hotbarWidth, 4.0f / scale);
            painter.fillRound(xpTrack, 2.0f / scale, palette.surfaceSunken(), 0.9f);
            float xp = status.xpProgress() == null ? 0.0f : status.xpProgress();
            if (xp > 0.0f) {
                painter.fillRound(new UiRect(xpTrack.x(), xpTrack.y(), xpTrack.width() * xp, xpTrack.height()),
                        2.0f / scale, palette.accent(), 1.0f);
            }
            if (status.xpLevel() != null) {
                UiRect levelArea = new UiRect(hotbarLeft, xpY - painter.measureHeight(UiTextRole.CAPTION) - 1.0f / scale,
                        hotbarWidth, painter.measureHeight(UiTextRole.CAPTION));
                painter.textInRect(Integer.toString(status.xpLevel()), levelArea, UiTextRole.CAPTION, palette.accent(), 1.0f);
            }
        }

        // 操作栏位于热键栏上方。
        if (!state.actionBar().isEmpty()) {
            String text = state.actionBar();
            float textW = painter.measureWidth(text, UiTextRole.BODY);
            float y = hotbarTop - 30.0f / scale - (status.any() ? 16.0f / scale : 0.0f);
            UiRect backing = new UiRect((hotbarLeft + hotbarWidth * 0.5f) - textW * 0.5f - 8.0f,
                    y - 3.0f, textW + 16.0f, painter.measureHeight(UiTextRole.BODY) + 6.0f);
            painter.fillRound(backing, theme.radii().sm(), palette.surfaceOverlay(), 0.72f);
            painter.textCenter(text, hotbarLeft + hotbarWidth * 0.5f, y + painter.measureHeight(UiTextRole.BODY) * 0.5f - 3.0f + 3.0f,
                    UiTextRole.BODY, palette.text(), 1.0f);
        }

        // 老板酒吧位于顶部中心。
        HudState.BossBar boss = state.bossBar();
        if (boss != null) {
            UiRect safe = viewport.safeRect();
            float width = Math.min(420.0f, viewport.virtualWidth() * 0.55f);
            float x = (viewport.virtualWidth() - width) * 0.5f;
            float y = safe.y() + theme.spacing().lg();
            float titleHeight = painter.measureHeight(UiTextRole.LABEL);
            painter.textCenter(boss.title(), viewport.virtualWidth() * 0.5f, y + titleHeight * 0.5f,
                    UiTextRole.LABEL, palette.text(), 1.0f);
            UiRect track = new UiRect(x, y + titleHeight + theme.spacing().xs(), width, 10.0f);
            float radius = 5.0f;
            painter.fillRound(new UiRect(track.x() - 2.0f, track.y() - 2.0f, track.width() + 4.0f, track.height() + 4.0f),
                    radius + 2.0f, palette.scrim(), 0.8f);
            painter.fillRound(track, radius, palette.surfaceSunken(), 0.95f);
            if (boss.progress() > 0.0f) {
                painter.fillRound(new UiRect(track.x(), track.y(), Math.max(8.0f, track.width() * boss.progress()), track.height()),
                        radius, theme.statusColor(boss.tone()), 1.0f);
            }
            painter.strokeRound(track, radius, theme.borders().hairline(), palette.border(), 0.9f);
        }

        // 上下文十字线标记（基本十字线由 HudBuilder 绘制）。
        if (state.crosshair() != HudState.CrosshairStyle.DEFAULT && state.crosshair() != HudState.CrosshairStyle.HIDDEN) {
            float cx = viewport.virtualWidth() * 0.5f;
            float cy = viewport.virtualHeight() * 0.5f;
            float arm = Math.max(7.0f, Math.min(viewport.virtualWidth(), viewport.virtualHeight()) * 0.016f);
            int color = state.crosshair() == HudState.CrosshairStyle.ATTACK ? palette.danger() : palette.accent();
            float thickness = 2.0f / scale;
            if (state.crosshair() == HudState.CrosshairStyle.ATTACK) {
                float r = arm + 5.0f;
                painter.fill(new UiRect(cx - r - 4.0f, cy - thickness * 0.5f, 4.0f, thickness), color, 0.95f);
                painter.fill(new UiRect(cx + r, cy - thickness * 0.5f, 4.0f, thickness), color, 0.95f);
                painter.fill(new UiRect(cx - thickness * 0.5f, cy - r - 4.0f, thickness, 4.0f), color, 0.95f);
                painter.fill(new UiRect(cx - thickness * 0.5f, cy + r, thickness, 4.0f), color, 0.95f);
            } else {
                float r = arm + 3.0f;
                painter.strokeRound(new UiRect(cx - r, cy - r, r * 2.0f, r * 2.0f), r, thickness, color, 0.9f);
            }
        }
    }

    /**
     * 选定-槽位轮廓 alpha。量化至 32 个级别，因此可以在小脉冲步骤之间缓存静态 HUD 叠加，而无需更改可见的动画节奏。
     */
    public static float selectedSlotPulse(float timeSeconds, boolean reducedMotion) {
        if (reducedMotion) {
            return 0.65f;
        }
        float wave = Math.round((float) Math.sin(timeSeconds * 4.0f) * 16.0f) / 16.0f;
        return 0.45f + 0.25f * wave;
    }

    private static void drawSegmentRow(UiPainter painter, float x, float y, float icon, float gap, int segments,
            float fraction, int filledColor) {
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        float clamped = Math.max(0.0f, Math.min(1.0f, fraction));
        float levels = clamped * segments;
        for (int index = 0; index < segments; index++) {
            float sx = x + index * (icon + gap);
            painter.fillRound(sx, y, icon, icon, 2.0f, palette.scrim(), 0.55f);
            float fill = Math.max(0.0f, Math.min(1.0f, levels - index));
            if (fill > 0.0f) {
                painter.fillRound(sx, y, icon * fill, icon, 2.0f, filledColor, 0.96f);
            }
        }
    }

    private static int colorOf(HotbarSlot slot) {
        return slot == null || !slot.occupied() ? HotbarSlot.DEFAULT_ICON_COLOR : slot.colorRgb();
    }
}

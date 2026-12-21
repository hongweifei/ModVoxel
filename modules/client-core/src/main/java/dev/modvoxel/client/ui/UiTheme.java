package dev.modvoxel.client.ui;

import dev.modvoxel.client.text.TextStyle;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * ModVoxelUI 的中心设计标记：语义调色板、间距比例、半径、边框宽度、版式比例、高度和运动。UI 绘制的每个颜色和指标都来自主题实例；界面从不硬编码颜色。
 *
 * <p>提供了三个确定性内置主题：{@link #DARK}（默认）、{@link #LIGHT} 和 {@link #HIGH_CONTRAST}。主题是不可变的值；模组可以通过 {@link UiRegistry} 注册衍生主题，主机在运行时切换主题。</p>
 */
public record UiTheme(
        String id,
        boolean dark,
        boolean highContrast,
        Palette palette,
        Typography typography,
        Spacing spacing,
        Radii radii,
        Borders borders,
        Elevation elevation,
        Motion motion,
        Controls controls) {

    /** 语义颜色标记。所有值都是不透明的 {@code 0xRRGGBB}。 */
    public record Palette(
            int surface,
            int surfaceRaised,
            int surfaceSunken,
            int surfaceOverlay,
            int border,
            int borderStrong,
            int text,
            int textMuted,
            int textInverse,
            int accent,
            int accentHover,
            int accentPressed,
            int accentText,
            int success,
            int warning,
            int danger,
            int focus,
            int scrim,
            int shadow,
            int selection,
            int hover,
            int pressed,
            int disabledSurface,
            int disabledText,
            int tooltipSurface,
            int inputSurface) {

        public Palette {
            int[] tokens = {surface, surfaceRaised, surfaceSunken, surfaceOverlay, border, borderStrong,
                    text, textMuted, textInverse, accent, accentHover, accentPressed, accentText,
                    success, warning, danger, focus, scrim, shadow, selection, hover, pressed,
                    disabledSurface, disabledText, tooltipSurface, inputSurface};
            for (int token : tokens) {
                if ((token & ~0xFFFFFF) != 0) {
                    throw new IllegalArgumentException(
                            "Theme colour token must be 24-bit 0xRRGGBB, got 0x" + Integer.toHexString(token));
                }
            }
        }
    }

    /** 在 DPI 缩放之前输入虚拟像素的比例。 */
    public record Typography(
            float displayPx,
            float titlePx,
            float headingPx,
            float bodyPx,
            float labelPx,
            float captionPx,
            boolean boldHeadings,
            float lineGap) {

        public Typography {
            if (!Float.isFinite(displayPx) || displayPx < 8.0f || !Float.isFinite(titlePx) || titlePx < 8.0f
                    || !Float.isFinite(headingPx) || headingPx < 8.0f || !Float.isFinite(bodyPx) || bodyPx < 8.0f
                    || !Float.isFinite(labelPx) || labelPx < 8.0f || !Float.isFinite(captionPx) || captionPx < 8.0f) {
                throw new IllegalArgumentException("Typography sizes must be finite and at least 8 virtual pixels");
            }
            if (!Float.isFinite(lineGap)) {
                throw new IllegalArgumentException("lineGap must be finite");
            }
        }
    }

    /** 间距比例（4 点网格）。 */
    public record Spacing(float xs, float sm, float md, float lg, float xl, float xxl) {

        /** 最小的半步（在标题和说明文字之间使用）。 */
        public float xxs() {
            return xs * 0.5f;
        }

        public Spacing {
            float[] values = {xs, sm, md, lg, xl, xxl};
            for (float value : values) {
                if (!Float.isFinite(value) || value < 0.0f) {
                    throw new IllegalArgumentException("Spacing tokens must be finite and non-negative");
                }
            }
        }
    }

    /** 虚拟像素中的角半径。 */
    public record Radii(float sm, float md, float lg, float pill) {

        public Radii {
            float[] values = {sm, md, lg, pill};
            for (float value : values) {
                if (!Float.isFinite(value) || value < 0.0f) {
                    throw new IllegalArgumentException("Radii must be finite and non-negative");
                }
            }
        }
    }

    /** 以虚拟像素为单位的边框宽度。 */
    public record Borders(float hairline, float regular, float strong) {

        public Borders {
            float[] values = {hairline, regular, strong};
            for (float value : values) {
                if (!Float.isFinite(value) || value <= 0.0f) {
                    throw new IllegalArgumentException("Border widths must be finite and positive");
                }
            }
        }
    }

    /** 投影和稀松布参数。 */
    public record Elevation(float shadowOffset, float shadowAlpha, float scrimAlpha, int shadowLayers) {

        public Elevation {
            if (!Float.isFinite(shadowOffset) || shadowOffset < 0.0f
                    || !Float.isFinite(shadowAlpha) || shadowAlpha < 0.0f || shadowAlpha > 1.0f
                    || !Float.isFinite(scrimAlpha) || scrimAlpha < 0.0f || scrimAlpha > 1.0f
                    || shadowLayers < 0 || shadowLayers > 8) {
                throw new IllegalArgumentException("Invalid elevation tokens");
            }
        }
    }

    /** 确定性缓动曲线。 */
    public enum Easing {
        LINEAR {
            @Override
            public float apply(float t) {
                return t;
            }
        },
        OUT_CUBIC {
            @Override
            public float apply(float t) {
                float inverse = 1.0f - t;
                return 1.0f - inverse * inverse * inverse;
            }
        },
        IN_OUT_CUBIC {
            @Override
            public float apply(float t) {
                return t < 0.5f ? 4.0f * t * t * t : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3.0) / 2.0f;
            }
        };

        public abstract float apply(float t);
    }

    /** 动画持续时间（以毫秒为单位）加上工具提示/吐司时间。 */
    public record Motion(
            int fastMs,
            int normalMs,
            int slowMs,
            int toastMs,
            int tooltipDelayMs,
            Easing easing) {

        public Motion {
            if (fastMs < 0 || normalMs < 0 || slowMs < 0 || toastMs < 0 || tooltipDelayMs < 0) {
                throw new IllegalArgumentException("Motion durations must be non-negative");
            }
            Objects.requireNonNull(easing, "easing");
        }

        public float seconds(int milliseconds) {
            return milliseconds / 1000.0f;
        }
    }

    /** 控制指标。触摸目标永远不会低于 {@link #MIN_TOUCH_TARGET} 虚拟像素。 */
    public record Controls(
            float buttonHeight,
            float fieldHeight,
            float rowHeight,
            float scrollbarWidth,
            float focusRingWidth,
            float minTouchTarget,
            float iconSize) {

        public static final float MIN_TOUCH_TARGET = 44.0f;

        public Controls {
            float[] values = {buttonHeight, fieldHeight, rowHeight, scrollbarWidth, focusRingWidth,
                    minTouchTarget, iconSize};
            for (float value : values) {
                if (!Float.isFinite(value) || value <= 0.0f) {
                    throw new IllegalArgumentException("Control metrics must be finite and positive");
                }
            }
            if (minTouchTarget < MIN_TOUCH_TARGET) {
                throw new IllegalArgumentException(
                        "Touch targets must be at least " + MIN_TOUCH_TARGET + " virtual pixels");
            }
        }
    }

    public UiTheme {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("Theme id must not be blank");
        }
        id = id.trim();
        Objects.requireNonNull(palette, "palette");
        Objects.requireNonNull(typography, "typography");
        Objects.requireNonNull(spacing, "spacing");
        Objects.requireNonNull(radii, "radii");
        Objects.requireNonNull(borders, "borders");
        Objects.requireNonNull(elevation, "elevation");
        Objects.requireNonNull(motion, "motion");
        Objects.requireNonNull(controls, "controls");
    }

    private static final Typography DEFAULT_TYPOGRAPHY = new Typography(
            40.0f, 28.0f, 20.0f, 14.0f, 13.0f, 11.0f, true, 1.0f);
    private static final Spacing DEFAULT_SPACING = new Spacing(4.0f, 8.0f, 12.0f, 16.0f, 24.0f, 32.0f);
    private static final Radii DEFAULT_RADII = new Radii(4.0f, 8.0f, 12.0f, 999.0f);
    private static final Borders DEFAULT_BORDERS = new Borders(1.0f, 1.5f, 2.0f);
    private static final Elevation DEFAULT_ELEVATION = new Elevation(3.0f, 0.45f, 0.62f, 2);
    private static final Motion DEFAULT_MOTION = new Motion(120, 200, 320, 2000, 350, Easing.OUT_CUBIC);
    private static final Controls DEFAULT_CONTROLS = new Controls(40.0f, 40.0f, 44.0f, 8.0f, 2.0f, 44.0f, 20.0f);

    /** 默认的深色石板主题带有琥珀色。 */
    public static final UiTheme DARK = new UiTheme(
            "dark", true, false,
            new Palette(
                    0x0F141C, 0x18202B, 0x0A0E14, 0x0B0F16,
                    0x334155, 0x55657C,
                    0xF3F6FB, 0xA9B7CA, 0x0B1017,
                    0xFFC857, 0xFFD77A, 0xE0A93B, 0x1B1405,
                    0x5BD6A0, 0xF5C451, 0xFF6B6B, 0x7DD3FC,
                    0x04070B, 0x000000, 0x2C4662, 0x263242, 0x1B2532,
                    0x141B24, 0x6C7A8D, 0x0B1017, 0x111923),
            DEFAULT_TYPOGRAPHY, DEFAULT_SPACING, DEFAULT_RADII, DEFAULT_BORDERS,
            DEFAULT_ELEVATION, DEFAULT_MOTION, DEFAULT_CONTROLS);

    /** 浅色纸张主题，带有深蓝色调。 */
    public static final UiTheme LIGHT = new UiTheme(
            "light", false, false,
            new Palette(
                    0xF2F5F9, 0xFFFFFF, 0xE1E8F1, 0xFFFFFF,
                    0x9AA9BA, 0x5D6E82,
                    0x0E1622, 0x435368, 0xFFFFFF,
                    0x0B5FA8, 0x0F74C9, 0x084A80, 0xFFFFFF,
                    0x0F6B3B, 0x8A4B00, 0xA51C28, 0x0B5FA8,
                    0x0A0E14, 0x1B2430, 0xBBD9F7, 0xD8E5F4, 0xC6D8EC,
                    0xE3E8EF, 0x6B7889, 0xFFFFFF, 0xFFFFFF),
            DEFAULT_TYPOGRAPHY, DEFAULT_SPACING, DEFAULT_RADII, DEFAULT_BORDERS,
            DEFAULT_ELEVATION, DEFAULT_MOTION, DEFAULT_CONTROLS);

    /** 适用于低视力和高眩光环境的最大对比度黑色/黄色/青色主题。 */
    public static final UiTheme HIGH_CONTRAST = new UiTheme(
            "high-contrast", true, true,
            new Palette(
                    0x000000, 0x0A0A0A, 0x000000, 0x000000,
                    0xFFFFFF, 0xFFFFFF,
                    0xFFFFFF, 0xFFE066, 0x000000,
                    0xFFE600, 0xFFF04D, 0xCCB800, 0x000000,
                    0x66FF99, 0xFFE066, 0xFF8080, 0x00FFFF,
                    0x000000, 0x000000, 0x333333, 0x333333, 0x4D4D4D,
                    0x1A1A1A, 0xB3B3B3, 0x000000, 0x000000),
            new Typography(40.0f, 28.0f, 20.0f, 15.0f, 14.0f, 12.0f, true, 1.0f),
            DEFAULT_SPACING, DEFAULT_RADII,
            new Borders(1.5f, 2.0f, 3.0f),
            new Elevation(0.0f, 0.0f, 0.78f, 0),
            DEFAULT_MOTION, new Controls(44.0f, 44.0f, 46.0f, 10.0f, 3.0f, 44.0f, 20.0f));

    /** 内置主题的确定性有序列表。 */
    public static final List<UiTheme> BUILT_IN = List.of(DARK, LIGHT, HIGH_CONTRAST);

    /** 通过 id 查找内置主题；未知时抛出 {@link IllegalArgumentException}。 */
    public static UiTheme byId(String id) {
        Objects.requireNonNull(id, "id");
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "dark", "default" -> DARK;
            case "light" -> LIGHT;
            case "high-contrast", "high_contrast", "contrast" -> HIGH_CONTRAST;
            default -> throw new IllegalArgumentException(
                    "Unknown UI theme '" + id + "'; expected one of: dark, light, high-contrast");
        };
    }

    /** 语义角色的解析文本样式，用主要文本标记着色。 */
    public TextStyle textStyle(UiTextRole role) {
        Objects.requireNonNull(role, "role");
        float pixels = switch (role) {
            case DISPLAY -> typography.displayPx();
            case TITLE -> typography.titlePx();
            case HEADING -> typography.headingPx();
            case BODY -> typography.bodyPx();
            case LABEL -> typography.labelPx();
            case CAPTION -> typography.captionPx();
            case BUTTON -> typography.bodyPx();
            case MONO -> Math.max(8.0f, typography.bodyPx() - 1.0f);
        };
        boolean bold = switch (role) {
            case DISPLAY, TITLE, HEADING -> typography.boldHeadings();
            case BUTTON, LABEL -> true;
            default -> false;
        };
        int rgb = switch (role) {
            case CAPTION -> palette.textMuted();
            default -> palette.text();
        };
        return new TextStyle(Math.max(1, Math.round(pixels)), rgb, 1.0f, bold, false,
                dark && !highContrast, 1.0f, typography.lineGap());
    }

    public UiTheme withId(String newId) {
        return new UiTheme(newId, dark, highContrast, palette, typography, spacing, radii, borders,
                elevation, motion, controls);
    }

    public UiTheme withPalette(Palette newPalette) {
        return new UiTheme(id, dark, highContrast, newPalette, typography, spacing, radii, borders,
                elevation, motion, controls);
    }

    public UiTheme withTypography(Typography newTypography) {
        return new UiTheme(id, dark, highContrast, palette, newTypography, spacing, radii, borders,
                elevation, motion, controls);
    }

    public UiTheme withSpacing(Spacing newSpacing) {
        return new UiTheme(id, dark, highContrast, palette, typography, newSpacing, radii, borders,
                elevation, motion, controls);
    }

    public UiTheme withRadii(Radii newRadii) {
        return new UiTheme(id, dark, highContrast, palette, typography, spacing, newRadii, borders,
                elevation, motion, controls);
    }

    public UiTheme withBorders(Borders newBorders) {
        return new UiTheme(id, dark, highContrast, palette, typography, spacing, radii, newBorders,
                elevation, motion, controls);
    }

    public UiTheme withMotion(Motion newMotion) {
        return new UiTheme(id, dark, highContrast, palette, typography, spacing, radii, borders,
                elevation, newMotion, controls);
    }

    public UiTheme withControls(Controls newControls) {
        return new UiTheme(id, dark, highContrast, palette, typography, spacing, radii, borders,
                elevation, motion, newControls);
    }

    /**
     * 给定调色板的核心文本/背景对的最小 WCAG 对比度。故意排除禁用文本（WCAG 1.4.3 免除非活动控件）。
     */
    public double minimumTextContrast() {
        Palette p = palette;
        double minimum = Double.MAX_VALUE;
        for (int background : new int[] {p.surface(), p.surfaceRaised(), p.surfaceSunken(), p.surfaceOverlay(),
                p.tooltipSurface(), p.inputSurface()}) {
            minimum = Math.min(minimum, UiColors.contrastRatio(p.text(), background));
            minimum = Math.min(minimum, UiColors.contrastRatio(p.textMuted(), background));
        }
        minimum = Math.min(minimum, UiColors.contrastRatio(p.accentText(), p.accent()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.text(), p.hover()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.text(), p.pressed()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.text(), p.selection()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.accentText(), p.accentHover()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.accentText(), p.accentPressed()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.focus(), p.surface()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.focus(), p.surfaceRaised()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.danger(), p.surfaceRaised()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.warning(), p.surfaceRaised()));
        minimum = Math.min(minimum, UiColors.contrastRatio(p.success(), p.surfaceRaised()));
        return minimum;
    }

    /** 将语义 UI 色调解析为当前主题的调色板颜色。 */
    public int tone(UiTone tone) {
        Objects.requireNonNull(tone, "tone");
        return switch (tone) {
            case DEFAULT -> palette.text();
            case MUTED -> palette.textMuted();
            case ACCENT -> palette.accent();
            case ACCENT_HOVER -> palette.accentHover();
            case ACCENT_PRESSED -> palette.accentPressed();
            case ON_ACCENT -> palette.accentText();
            case SUCCESS -> palette.success();
            case WARNING -> palette.warning();
            case DANGER -> palette.danger();
            case FOCUS -> palette.focus();
            case INVERSE -> palette.textInverse();
            case DISABLED -> palette.disabledText();
            case BORDER -> palette.border();
            case BORDER_STRONG -> palette.borderStrong();
            case SURFACE -> palette.surface();
            case RAISED -> palette.surfaceRaised();
            case SUNKEN -> palette.surfaceSunken();
            case OVERLAY -> palette.surfaceOverlay();
            case HOVER -> palette.hover();
            case PRESSED -> palette.pressed();
            case SELECTION -> palette.selection();
            case DISABLED_SURFACE -> palette.disabledSurface();
            case INPUT -> palette.inputSurface();
            case TOOLTIP -> palette.tooltipSurface();
        };
    }

    /** 便利性：语义状态颜色。 */
    public int statusColor(Status status) {
        Objects.requireNonNull(status, "status");
        return switch (status) {
            case SUCCESS -> palette.success();
            case WARNING -> palette.warning();
            case DANGER -> palette.danger();
            case INFO -> palette.focus();
            case NEUTRAL -> palette.textMuted();
        };
    }

    /** 徽章、toast 和内联指示器的语义状态音。 */
    public enum Status {
        SUCCESS,
        WARNING,
        DANGER,
        INFO,
        NEUTRAL
    }
}

package dev.modvoxel.client.ui;

import java.util.Objects;

/**
 * 主题表面容器：垂直布局，带有背景填充、可选的圆形边框和立面阴影。表面和边框来自主题标记，因此当主机主题更改时，面板会实时重新样式。
 */
public class UiPanel extends UiColumn {

    public enum Surface {
        SURFACE,
        RAISED,
        SUNKEN,
        OVERLAY,
        ACCENT,
        DANGER,
        GHOST
    }

    public enum Radius {
        NONE,
        SM,
        MD,
        LG
    }

    private Surface surface = Surface.RAISED;
    private Radius radius = Radius.MD;
    private boolean border = true;
    private boolean shadow = false;
    private float fillAlpha = 1.0f;
    private UiTone borderTone = UiTone.BORDER;

    public UiPanel() {
    }

    public UiPanel(Surface surface) {
        this.surface = Objects.requireNonNull(surface, "surface");
    }

    public UiPanel surface(Surface value) {
        this.surface = Objects.requireNonNull(value, "surface");
        return this;
    }

    public UiPanel radius(Radius value) {
        this.radius = Objects.requireNonNull(value, "radius");
        return this;
    }

    public UiPanel border(boolean value) {
        this.border = value;
        return this;
    }

    public UiPanel shadow(boolean value) {
        this.shadow = value;
        return this;
    }

    public UiPanel fillAlpha(float value) {
        this.fillAlpha = Math.max(0.0f, Math.min(1.0f, value));
        return this;
    }

    public UiPanel borderTone(UiTone value) {
        this.borderTone = Objects.requireNonNull(value, "borderTone");
        return this;
    }

    public Surface surfaceToken() {
        return surface;
    }

    /** 以虚拟单位解析当前主题的角半径。 */
    public float radiusPx(UiTheme theme) {
        UiTheme.Radii radii = theme.radii();
        return switch (radius) {
            case NONE -> 0.0f;
            case SM -> radii.sm();
            case MD -> radii.md();
            case LG -> radii.lg();
        };
    }

    private int background(UiTheme theme) {
        return switch (surface) {
            case SURFACE -> theme.palette().surface();
            case RAISED -> theme.palette().surfaceRaised();
            case SUNKEN -> theme.palette().surfaceSunken();
            case OVERLAY -> theme.palette().surfaceOverlay();
            case ACCENT -> theme.palette().accent();
            case DANGER -> theme.palette().danger();
            case GHOST -> 0;
        };
    }

    @Override
    public UiPanel padding(UiInsets value) {
        super.padding(value);
        return this;
    }

    @Override
    public UiPanel padding(float all) {
        super.padding(all);
        return this;
    }

    @Override
    public UiPanel gap(float value) {
        super.gap(value);
        return this;
    }

    @Override
    public UiPanel crossAlign(UiAlign value) {
        super.crossAlign(value);
        return this;
    }

    @Override
    public UiPanel mainAlign(UiAlign value) {
        super.mainAlign(value);
        return this;
    }

    @Override
    public void draw(UiPainter painter) {
        if (bounds().isEmpty()) {
            return;
        }
        UiTheme theme = painter.theme();
        float radiusPx = radiusPx(theme);
        if (shadow) {
            painter.shadow(bounds(), radiusPx);
        }
        if (surface != Surface.GHOST) {
            int background = background(theme);
            if (surface == Surface.OVERLAY) {
                background = theme.palette().surfaceOverlay();
            }
            painter.fillRound(bounds(), radiusPx, background, fillAlpha);
        }
        if (border) {
            painter.strokeRound(bounds(), radiusPx, theme.borders().regular(),
                    theme.tone(borderTone), surface == Surface.GHOST ? 0.0f : 1.0f);
        }
        super.draw(painter);
    }
}

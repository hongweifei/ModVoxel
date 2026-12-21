package dev.modvoxel.client.ui.internal.inventory;

import dev.modvoxel.client.ui.UiColors;
import dev.modvoxel.client.ui.UiIcon;
import dev.modvoxel.client.ui.UiLayoutContext;
import dev.modvoxel.client.ui.UiNode;
import dev.modvoxel.client.ui.UiPainter;
import dev.modvoxel.client.ui.UiRect;
import dev.modvoxel.client.ui.UiSize;
import dev.modvoxel.client.ui.UiTheme;

import java.util.ArrayList;
import java.util.List;

/** 装备纸娃娃预览：身体轮廓，锚点上有真实装备的物品图标。 */
public final class InventoryCharacterPreview extends UiNode {

    private final List<UiIcon> armorIcons;

    public InventoryCharacterPreview(List<UiIcon> armorIcons) {
        this.armorIcons = armorIcons == null ? new ArrayList<>() : new ArrayList<>(armorIcons);
        accessibility("img", "Character equipment preview");
    }

    @Override
    public UiSize measure(UiLayoutContext ctx, float availableWidth, float availableHeight) {
        float w = hasFixedWidth() ? preferredWidth() : 168.0f;
        float h = hasFixedHeight() ? preferredHeight() : 204.0f;
        return clampSize(Math.min(w, availableWidth), Math.min(h, availableHeight));
    }

    @Override
    public void draw(UiPainter painter) {
        UiRect rect = bounds();
        if (rect.isEmpty()) {
            return;
        }
        UiTheme theme = painter.theme();
        UiTheme.Palette palette = theme.palette();
        float cx = rect.centerX();
        float top = rect.y() + rect.height() * 0.06f;
        float unit = rect.width() / 168.0f;
        painter.fillRound(new UiRect(cx - 56.0f * unit, rect.y1() - 26.0f * unit, 112.0f * unit, 12.0f * unit),
                theme.radii().pill(), palette.shadow(), 0.55f);
        painter.fillRound(rect.inset(2.0f), theme.radii().md(), palette.surfaceSunken(), 0.35f);
        int bodyColor = UiColors.mix(palette.surfaceRaised(), palette.textMuted(), 0.35f);
        int bodyShadow = UiColors.mix(bodyColor, palette.scrim(), 0.35f);
        UiRect head = new UiRect(cx - 20.0f * unit, top, 40.0f * unit, 40.0f * unit);
        painter.fillRound(head, 8.0f * unit, bodyColor, 1.0f);
        painter.fillRound(new UiRect(head.x(), head.y() + head.height() * 0.35f, head.width(), head.height() * 0.65f),
                8.0f * unit, bodyShadow, 0.35f);
        UiRect torso = new UiRect(cx - 27.0f * unit, head.y1() + 3.0f * unit, 54.0f * unit, 66.0f * unit);
        painter.fillRound(torso, 8.0f * unit, bodyColor, 1.0f);
        UiRect leftArm = new UiRect(cx - 44.0f * unit, torso.y() + 4.0f * unit, 14.0f * unit, 58.0f * unit);
        UiRect rightArm = new UiRect(cx + 30.0f * unit, torso.y() + 4.0f * unit, 14.0f * unit, 58.0f * unit);
        painter.fillRound(leftArm, 6.0f * unit, bodyShadow, 1.0f);
        painter.fillRound(rightArm, 6.0f * unit, bodyShadow, 1.0f);
        UiRect leftLeg = new UiRect(cx - 25.0f * unit, torso.y1() + 3.0f * unit, 22.0f * unit, 58.0f * unit);
        UiRect rightLeg = new UiRect(cx + 3.0f * unit, torso.y1() + 3.0f * unit, 22.0f * unit, 58.0f * unit);
        painter.fillRound(leftLeg, 6.0f * unit, bodyColor, 1.0f);
        painter.fillRound(rightLeg, 6.0f * unit, bodyShadow, 1.0f);
        UiRect[] anchors = {
                new UiRect(head.x() + 4.0f * unit, head.y() + 4.0f * unit,
                        head.width() - 8.0f * unit, head.height() - 8.0f * unit),
                torso.inset(5.0f * unit),
                new UiRect(cx - 24.0f * unit, torso.y1() - 2.0f * unit, 48.0f * unit, 26.0f * unit),
                new UiRect(cx - 24.0f * unit, torso.y1() + 12.0f * unit, 48.0f * unit, 38.0f * unit),
                new UiRect(rect.x() + 8.0f * unit, rect.y1() - 42.0f * unit, 30.0f * unit, 30.0f * unit)
        };
        for (int index = 0; index < anchors.length; index++) {
            UiIcon icon = index < armorIcons.size() ? armorIcons.get(index) : null;
            UiRect anchor = anchors[index];
            if (icon != null) {
                icon.draw(painter, anchor, 1.0f);
            } else {
                painter.strokeRound(anchor, theme.radii().sm(), 1.0f, palette.border(), 0.65f);
            }
        }
        painter.fillRound(new UiRect(cx - 34.0f * unit, rect.y1() - 8.0f * unit, 68.0f * unit, 3.0f * unit),
                theme.radii().pill(), palette.accent(), 0.55f);
    }
}

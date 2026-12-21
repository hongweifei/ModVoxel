package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.scene.HotbarSlot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.modvoxel.client.ui.UiTestSupport.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiRegistryModExtensionTest {

    /** 仅用于测试的示例模组对每个公共扩展点进行接线。 */
    private static final class SampleModUi {
        static final ResourceLocation BADGE = ResourceLocation.of("samplemod", "badge");
        static final ResourceLocation PANEL = ResourceLocation.of("samplemod", "panel");

        static void register(UiRegistry registry) {
            registry.registerWidget(BADGE, (id, label) -> {
                UiButton badge = UiButton.secondary(label, null);
                badge.id(id).enabled(false, "Read-only test widget");
                return badge;
            });
            registry.registerScreen(PANEL, "samplemod.panel.title", false, host -> new UiScreen(PANEL.toString()) {
                @Override
                protected UiNode build() {
                    UiTheme theme = host().theme();
                    UiColumn column = new UiColumn(theme.spacing().sm()).padding(theme.spacing().lg());
                    column.add(new UiLabel(host().strings().text("samplemod.panel.title"), UiTextRole.HEADING));
                    column.add(registry.widgets().create(BADGE, "samplemod.badge", "Sample badge"));
                    return column;
                }
            });
            registry.registerKeybinding(ResourceLocation.of("samplemod", "open_panel"), "F9",
                    "Open the sample mod panel");
            registry.registerHudElement(ResourceLocation.of("samplemod", "badge"), UiRegistry.HudAnchor.TOP_RIGHT,
                    10, -8.0f, 8.0f, false, (painter, context) -> {
                        painter.fill(new UiRect(context.anchorX() - 16.0f, context.anchorY(), 16.0f, 16.0f),
                                context.theme().palette().accent(), 1.0f);
                    });
        }
    }

    @Test
    void registryValidatesAndRegistersModExtensionsAndWidgets() {
        registryValidatesNamespacesDuplicatesAndFactoryContracts();
        sampleModRegistersWidgetScreenKeybindingHudElementAndTheme();
        widgetFactoryValidationAndCustomCreatorReuse();
    }

    @Test
    void registeredExtensionsKeepDeterministicOrderAndAnchorSemantics() {
        screensKeybindingsHudElementsAndThemesHaveDeterministicOrder();
        hudElementAnchorResolvesAgainstSafeViewportAndSupportsMinimalFiltering();
    }

    private void registryValidatesNamespacesDuplicatesAndFactoryContracts() {
        UiRegistry registry = new UiRegistry();
        UiRegistry.ScreenFactory factory = host -> new UiScreen("samplemod:ok") {
            @Override
            protected UiNode build() {
                return new UiLabel("ok", UiTextRole.BODY);
            }
        };
        assertThrows(IllegalArgumentException.class, () -> registry.registerScreen(
                ResourceLocation.of("modvoxel", "hijack"), "x", false, factory));
        assertThrows(IllegalArgumentException.class, () -> registry.registerScreen(
                ResourceLocation.of("minecraft", "hijack"), "x", false, factory));
        assertThrows(IllegalArgumentException.class, () -> registry.registerScreen(
                ResourceLocation.of("samplemod", "blank"), "  ", false, factory));
        assertThrows(IllegalArgumentException.class, () -> ResourceLocation.of("Bad", "x"));
        assertThrows(IllegalArgumentException.class, () -> registry.registerWidget(
                ResourceLocation.of("modvoxel", "builtin"), (id, label) -> new UiLabel("x", UiTextRole.BODY)));

        ResourceLocation screenId = ResourceLocation.of("samplemod", "ok");
        registry.registerScreen(screenId, "sample.title", false, factory);
        assertTrue(registry.hasScreen(screenId));
        assertThrows(IllegalStateException.class, () -> registry.registerScreen(screenId, "sample.title", false, factory));
        registry.registerKeybinding(ResourceLocation.of("samplemod", "k"), "K", "K");
        assertThrows(IllegalStateException.class, () -> registry.registerKeybinding(
                ResourceLocation.of("samplemod", "k"), "J", "J"));
        assertThrows(IllegalArgumentException.class, () -> registry.registerKeybinding(
                ResourceLocation.of("samplemod", "bad"), " ", "desc"));
        assertThrows(IllegalArgumentException.class, () -> registry.registerKeybinding(
                ResourceLocation.of("samplemod", "bad2"), "K", " "));

        registry.registerHudElement(ResourceLocation.of("samplemod", "hud"), UiRegistry.HudAnchor.TOP_LEFT,
                1, 0, 0, true, (painter, context) -> { });
        assertThrows(IllegalStateException.class, () -> registry.registerHudElement(
                ResourceLocation.of("samplemod", "hud"), UiRegistry.HudAnchor.TOP_LEFT, 1, 0, 0, true,
                (painter, context) -> { }));
        assertThrows(IllegalArgumentException.class, () -> registry.registerHudElement(
                ResourceLocation.of("samplemod", "bad"), UiRegistry.HudAnchor.TOP_LEFT, 1, Float.NaN, 0, true,
                (painter, context) -> { }));

        // Factory 契约：打开时拒绝错误的 id 或错误的模态标志。
        ResourceLocation mismatchId = ResourceLocation.of("samplemod", "mismatch");
        registry.registerScreen(mismatchId, "sample.title", false, h -> new UiScreen("samplemod:other") {
            @Override
            protected UiNode build() {
                return new UiLabel("x", UiTextRole.BODY);
            }
        });
        UiHost host = host(960, 540);
        assertThrows(IllegalStateException.class, () -> registry.openScreen(mismatchId, host));
        ResourceLocation mismatchModal = ResourceLocation.of("samplemod", "modal_mismatch");
        registry.registerScreen(mismatchModal, "sample.title", true, h -> new UiScreen("samplemod:modal_mismatch", false) {
            @Override
            protected UiNode build() {
                return new UiLabel("x", UiTextRole.BODY);
            }
        });
        assertThrows(IllegalStateException.class, () -> registry.openScreen(mismatchModal, host));
        assertFalse(registry.openScreen(ResourceLocation.of("samplemod", "missing"), host));
        assertTrue(host.screenIds().isEmpty());
    }

    private void sampleModRegistersWidgetScreenKeybindingHudElementAndTheme() {
        UiRegistry registry = new UiRegistry();
        SampleModUi.register(registry);

        assertEquals(List.of(SampleModUi.BADGE), registry.widgets().types());
        assertTrue(registry.widgets().supports(SampleModUi.BADGE));
        assertFalse(registry.widgets().supports(ResourceLocation.of("samplemod", "unknown")));
        assertThrows(IllegalArgumentException.class, () -> registry.widgets()
                .create(ResourceLocation.of("samplemod", "unknown"), "x", "x"));
        UiNode custom = registry.widgets().create(SampleModUi.BADGE, "samplemod.badge", "Sample badge");
        assertEquals("samplemod.badge", custom.id());
        assertFalse(custom.enabled());

        UiHost host = host(960, 540);
        assertTrue(registry.openScreen(SampleModUi.PANEL, host));
        draw(host);
        assertEquals("samplemod:panel", host.topScreen().id());
        assertEquals("samplemod.badge", node(host, "samplemod.badge").id());
        assertEquals("Read-only test widget", node(host, "samplemod.badge").description());
        key(host, UiKey.ESCAPE, false);
        assertEquals(0, host.size());

        List<UiRegistry.Keybinding> bindings = registry.keybindings();
        assertEquals(1, bindings.size());
        assertEquals("F9", bindings.get(0).defaultChord());
        assertEquals("samplemod:open_panel", bindings.get(0).id().toString());

        UiTheme customTheme = registry.registerTheme("samplemod:midnight", UiTheme.DARK.withPalette(UiTheme.DARK.palette()));
        assertEquals("samplemod:midnight", customTheme.id());
        assertTrue(registry.theme("samplemod:midnight").isPresent());
        assertTrue(registry.applyTheme("samplemod:midnight", host));
        assertEquals("samplemod:midnight", host.theme().id());
        assertTrue(registry.themeNames().contains("samplemod:midnight"));
        assertTrue(registry.themeNames().contains("high-contrast"));
        assertThrows(IllegalArgumentException.class, () -> registry.registerTheme("dark", UiTheme.DARK));
        assertThrows(IllegalStateException.class, () -> registry.registerTheme("samplemod:midnight", UiTheme.DARK));
        assertThrows(IllegalArgumentException.class, () -> registry.registerTheme("Bad Name", UiTheme.DARK));
    }

    private void screensKeybindingsHudElementsAndThemesHaveDeterministicOrder() {
        UiRegistry registry = new UiRegistry();
        UiRegistry.ScreenFactory factory = host -> new UiScreen("samplemod:order") {
            @Override
            protected UiNode build() {
                return new UiLabel("order", UiTextRole.BODY);
            }
        };
        registry.registerScreen(ResourceLocation.of("samplemod", "zeta"), "z", false, factory);
        registry.registerScreen(ResourceLocation.of("samplemod", "alpha"), "a", false, factory);
        registry.registerScreen(ResourceLocation.of("samplemod", "middle"), "m", false, factory);
        assertEquals(List.of("samplemod:alpha", "samplemod:middle", "samplemod:zeta"),
                registry.screens().stream().map(descriptor -> descriptor.id().toString()).toList());
        assertThrows(IllegalArgumentException.class, () -> registry.registerScreen(
                ResourceLocation.of("modvoxel", "nope"), "n", false, factory));

        registry.registerKeybinding(ResourceLocation.of("samplemod", "z"), "Z", "z");
        registry.registerKeybinding(ResourceLocation.of("samplemod", "a"), "A", "a");
        assertEquals(List.of("samplemod:a", "samplemod:z"),
                registry.keybindings().stream().map(binding -> binding.id().toString()).toList());

        List<String> renderOrder = new ArrayList<>();
        registry.registerHudElement(ResourceLocation.of("samplemod", "zeta"), UiRegistry.HudAnchor.TOP_LEFT, 5, 0, 0,
                true, (painter, context) -> renderOrder.add("zeta"));
        registry.registerHudElement(ResourceLocation.of("samplemod", "alpha"), UiRegistry.HudAnchor.TOP_LEFT, 5, 0, 0,
                true, (painter, context) -> renderOrder.add("alpha"));
        registry.registerHudElement(ResourceLocation.of("samplemod", "first"), UiRegistry.HudAnchor.TOP_LEFT, 1, 0, 0,
                true, (painter, context) -> renderOrder.add("first"));
        assertEquals(List.of("samplemod:first", "samplemod:alpha", "samplemod:zeta"),
                registry.hudElements().stream().map(element -> element.id().toString()).toList());

        UiHost host = host(960, 540);
        UiCanvas canvas = new UiCanvas(960, 540);
        HudState hud = HudState.hotbar(0, List.of(HotbarSlot.EMPTY));
        UiOverlayComposer.paint(canvas, host, host.textRenderer(), hud, null, null, registry);
        assertEquals(List.of("first", "alpha", "zeta"), renderOrder);

        renderOrder.clear();
        HudState minimal = new HudState(0, List.of(HotbarSlot.EMPTY), List.of(), HotbarSlot.EMPTY,
                HudState.Bars.NONE, null, "", HudState.CrosshairStyle.DEFAULT, true,
                List.of(), null, 0.0f, 0.0f);
        UiOverlayComposer.paint(new UiCanvas(960, 540), host, host.textRenderer(), minimal, null, null, registry);
        assertEquals(List.of("first", "alpha", "zeta"), renderOrder, "visibleInMinimal elements still draw");

        registry.registerTheme("samplemod:b", UiTheme.DARK);
        registry.registerTheme("samplemod:a", UiTheme.DARK);
        List<String> names = registry.themeNames();
        assertTrue(names.indexOf("samplemod:a") < names.indexOf("samplemod:b"));
        assertTrue(names.indexOf("dark") < names.indexOf("samplemod:a"));
    }

    private void hudElementAnchorResolvesAgainstSafeViewportAndSupportsMinimalFiltering() {
        UiRegistry registry = new UiRegistry();
        List<UiRegistry.HudContext> contexts = new ArrayList<>();
        registry.registerHudElement(ResourceLocation.of("samplemod", "corner"), UiRegistry.HudAnchor.BOTTOM_RIGHT,
                1, -4.0f, -6.0f, false, (painter, context) -> {
                    contexts.add(context);
                    painter.fill(new UiRect(context.anchorX() - 10.0f, context.anchorY() - 10.0f, 10.0f, 10.0f),
                            context.theme().palette().success(), 1.0f);
                });
        UiHost host = new UiHost(UiTheme.DARK, new UiViewport(1920, 1080, 2.0f, 40.0f, 20.0f, 0.0f, 10.0f),
                UiStrings.english());
        host.setReducedMotion(true);
        host.setTextRenderer(renderer());
        HudState hud = HudState.hotbar(0, List.of(HotbarSlot.EMPTY));
        UiCanvas canvas = new UiCanvas(1920, 1080);
        UiOverlayComposer.paint(canvas, host, host.textRenderer(), hud, null, null, registry);
        assertEquals(1, contexts.size());
        UiRegistry.HudContext context = contexts.get(0);
        assertEquals(UiRegistry.HudAnchor.BOTTOM_RIGHT, context.anchor());
        // 虚拟画布 960x540，安全区域右/下 = 960, 535；偏移量-4、-6。
        assertEquals(956.0f, context.anchorX(), 1.0e-4f);
        assertEquals(529.0f, context.anchorY(), 1.0e-4f);
        assertNotNull(context.hudState());

        contexts.clear();
        HudState minimal = new HudState(0, List.of(HotbarSlot.EMPTY), List.of(), HotbarSlot.EMPTY,
                HudState.Bars.NONE, null, "", HudState.CrosshairStyle.DEFAULT, true,
                List.of(), null, 0.0f, 0.0f);
        UiOverlayComposer.paint(new UiCanvas(1920, 1080), host, host.textRenderer(), minimal, null, null, registry);
        assertTrue(contexts.isEmpty(), "element hidden in minimal HUD mode");
    }

    private void widgetFactoryValidationAndCustomCreatorReuse() {
        WidgetFactory factory = new WidgetFactory();
        ResourceLocation type = ResourceLocation.of("samplemod", "pill");
        AtomicInteger builds = new AtomicInteger();
        factory.register(type, (id, label) -> {
            builds.incrementAndGet();
            UiLabel pill = new UiLabel(label, UiTextRole.CAPTION);
            pill.id(id);
            return pill;
        });
        assertThrows(IllegalStateException.class, () -> factory.register(type, (id, label) ->
                new UiLabel(label, UiTextRole.BODY)));
        assertThrows(IllegalArgumentException.class, () -> factory.register(
                ResourceLocation.of("modvoxel", "reserved"), (id, label) -> new UiLabel(label, UiTextRole.BODY)));
        assertEquals(1, factory.size());
        assertEquals(List.of(type), factory.types());
        UiNode created = factory.create(type, "widget.1", "Hi");
        assertEquals("widget.1", created.id());
        assertEquals("Hi", node(hostWith(created), "widget.1").label());
        assertEquals(1, builds.get());
        factory.register(ResourceLocation.of("samplemod", "broken"),
                (id, label) -> null);
        assertThrows(NullPointerException.class, () -> factory.create(ResourceLocation.of("samplemod", "broken"),
                "x", "x"));
    }

    private static UiHost hostWith(UiNode child) {
        UiHost host = host(400, 200);
        UiColumn column = new UiColumn();
        column.add(child);
        host.pushImmediate(new TestScreen("widget.host", () -> column));
        draw(host);
        return host;
    }
}

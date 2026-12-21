package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * 面向公共模组的 UI 扩展注册表：界面、键绑定、HUD 元素、主题扩展和自定义控件类型。每个条目都有一个稳定的命名空间 ID；验证拒绝保留的命名空间、格式错误的 ID、重复项和无效的描述符。所有列表都使用确定性排序（规范 id，或 HUD 顺序然后 id），因此渲染和无头测试是可重现的。
 *
 * <p>模组拥有自己的命名空间（例如 {@code samplemod:panel}）；引擎命名空间 {@code modvoxel} 和 {@code minecraft} 保留用于内置界面、键绑定和 HUD 元素。注册表是一个普通的每个运行时对象，没有静态可变的状态；平台拥有注册表并将其传递给 {@link UiOverlayComposer} 进行 HUD 元素绘制。</p>
 */
public final class UiRegistry {

    private static final Pattern THEME_NAME = Pattern.compile("[a-z0-9_.:-]{1,64}");
    private static final String RESERVED_NAMESPACE = ResourceLocation.DEFAULT_NAMESPACE;
    private static final String RESERVED_MINECRAFT = "minecraft";

    /** 工厂创建界面；接收它将被推送到的持久主机。 */
    @FunctionalInterface
    public interface ScreenFactory {
        UiScreen create(UiHost host);
    }

    /** HUD 与元素偏移一起使用的锚角/边缘。 */
    public enum HudAnchor {
        TOP_LEFT,
        TOP_CENTER,
        TOP_RIGHT,
        CENTER,
        BOTTOM_LEFT,
        BOTTOM_CENTER,
        BOTTOM_RIGHT
    }

    /**
     * 将每个帧数据传递给模组 HUD 元素渲染器。{@code anchorX}/{@code anchorY} 是虚拟 UI 单位中解析的锚点（包括元素的偏移量）：左/中/右 x 表示锚列，上/中/下 y 表示锚行。
     */
    public record HudContext(
            UiHost host,
            HudState hudState,
            DebugInfo debugInfo,
            UiViewport viewport,
            UiTheme theme,
            UiStrings strings,
            float timeSeconds,
            boolean reducedMotion,
            HudAnchor anchor,
            float anchorX,
            float anchorY) {
    }

    /** 在虚拟 UI 坐标中渲染一个自定义 HUD 元素。 */
    @FunctionalInterface
    public interface HudRenderer {
        void render(UiPainter painter, HudContext context);
    }

    public record ScreenDescriptor(
            ResourceLocation id,
            String titleKey,
            boolean modal,
            ScreenFactory factory) {
        public ScreenDescriptor {
            Objects.requireNonNull(id, "id");
            requireModNamespace(id);
            if (titleKey == null || titleKey.isBlank()) {
                throw new IllegalArgumentException("Screen title key must not be blank");
            }
            Objects.requireNonNull(factory, "factory");
        }
    }

    public record HudElement(
            ResourceLocation id,
            HudAnchor anchor,
            int order,
            float offsetX,
            float offsetY,
            boolean visibleInMinimal,
            HudRenderer renderer) {
        public HudElement {
            Objects.requireNonNull(id, "id");
            requireModNamespace(id);
            Objects.requireNonNull(anchor, "anchor");
            if (!Float.isFinite(offsetX) || !Float.isFinite(offsetY)) {
                throw new IllegalArgumentException("HUD element offsets must be finite");
            }
            Objects.requireNonNull(renderer, "renderer");
        }
    }

    public record Keybinding(ResourceLocation id, String defaultChord, String description) {
        public Keybinding {
            Objects.requireNonNull(id, "id");
            requireModNamespace(id);
            if (defaultChord == null || defaultChord.isBlank()) {
                throw new IllegalArgumentException("Keybinding chord must not be blank");
            }
            if (description == null || description.isBlank()) {
                throw new IllegalArgumentException("Keybinding description must not be blank");
            }
        }
    }

    private static final Comparator<HudElement> HUD_ORDER = Comparator
            .comparingInt(HudElement::order)
            .thenComparing(element -> element.id().toString());

    private final WidgetFactory widgetFactory = new WidgetFactory();
    private final ScreenRegistry screenRegistry = new ScreenRegistry(this);
    private final Map<ResourceLocation, ScreenDescriptor> screens = new LinkedHashMap<>();
    private final Map<ResourceLocation, Keybinding> keybindings = new LinkedHashMap<>();
    private final List<HudElement> hudElements = new ArrayList<>();
    private List<HudElement> hudElementsView = List.of();
    private final Map<String, UiTheme> themes = new TreeMap<>();

    /** 拒绝模组拥有的注册的引擎保留命名空间。 */
    static void requireModNamespace(ResourceLocation id) {
        String namespace = id.namespace();
        if (RESERVED_NAMESPACE.equals(namespace) || RESERVED_MINECRAFT.equals(namespace)) {
            throw new IllegalArgumentException("Namespace '" + namespace + "' is reserved for built-in UI: " + id);
        }
    }

    public WidgetFactory widgets() {
        return widgetFactory;
    }

    /** 用于注册和开放的集中立面界面；共享此注册表的界面表。 */
    public ScreenRegistry screenRegistry() {
        return screenRegistry;
    }

    public void registerWidget(ResourceLocation typeId, WidgetFactory.Creator creator) {
        widgetFactory.register(typeId, creator);
    }

    /** 注册一个界面创建工厂。重复的 ID 将被拒绝。 */
    public void registerScreen(ResourceLocation id, String titleKey, boolean modal, ScreenFactory factory) {
        ScreenDescriptor descriptor = new ScreenDescriptor(id, titleKey, modal, factory);
        if (screens.containsKey(id)) {
            throw new IllegalStateException("Screen already registered: " + id);
        }
        screens.put(id, descriptor);
    }

    /** 从其工厂创建一个界面并验证其 id 与注册匹配。 */
    public Optional<UiScreen> createScreen(ResourceLocation id, UiHost host) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(host, "host");
        ScreenDescriptor descriptor = screens.get(id);
        if (descriptor == null) {
            return Optional.empty();
        }
        UiScreen screen = Objects.requireNonNull(descriptor.factory().create(host),
                "Screen factory returned null for " + id);
        if (!screen.id().equals(id.toString())) {
            throw new IllegalStateException("Screen factory for " + id + " returned screen id " + screen.id());
        }
        if (screen.modal() != descriptor.modal()) {
            throw new IllegalStateException("Screen factory for " + id + " mismatched modal flag");
        }
        return Optional.of(screen);
    }

    /** 创建并推送已注册的界面；当 id 未知时返回 false。 */
    public boolean openScreen(ResourceLocation id, UiHost host) {
        Objects.requireNonNull(host, "host");
        Optional<UiScreen> created = createScreen(id, host);
        if (created.isEmpty()) {
            return false;
        }
        if (created.get().modal()) {
            host.pushModal(created.get());
        } else {
            host.push(created.get());
        }
        return true;
    }

    /** 界面描述符按照确定的注册 ID 顺序。 */
    public List<ScreenDescriptor> screens() {
        List<ScreenDescriptor> copy = new ArrayList<>(screens.values());
        copy.sort(Comparator.comparing(descriptor -> descriptor.id().toString()));
        return Collections.unmodifiableList(copy);
    }

    public boolean hasScreen(ResourceLocation id) {
        return screens.containsKey(id);
    }

    /** 注册一个平台可绑定的键绑定描述符。重复的 ID 将被拒绝。 */
    public void registerKeybinding(ResourceLocation id, String defaultChord, String description) {
        Keybinding binding = new Keybinding(id, defaultChord, description);
        if (keybindings.containsKey(id)) {
            throw new IllegalStateException("Keybinding already registered: " + id);
        }
        keybindings.put(id, binding);
    }

    /** 键绑定按规范 ID 排序。 */
    public List<Keybinding> keybindings() {
        List<Keybinding> copy = new ArrayList<>(keybindings.values());
        copy.sort(Comparator.comparing(binding -> binding.id().toString()));
        return Collections.unmodifiableList(copy);
    }

    /** 注册一个 HUD 元素；由 {@link UiOverlayComposer} 按顺序绘制，然后按 id 顺序绘制。 */
    public void registerHudElement(ResourceLocation id, HudAnchor anchor, int order, float offsetX, float offsetY,
            boolean visibleInMinimal, HudRenderer renderer) {
        HudElement element = new HudElement(id, anchor, order, offsetX, offsetY, visibleInMinimal, renderer);
        for (HudElement existing : hudElements) {
            if (existing.id().equals(id)) {
                throw new IllegalStateException("HUD element already registered: " + id);
            }
        }
        hudElements.add(element);
        hudElements.sort(HUD_ORDER);
        hudElementsView = List.copyOf(hudElements);
    }

    /** HUD 元素按确定顺序排列，然后按规范 id 顺序排列。 */
    public List<HudElement> hudElements() {
        return hudElementsView;
    }

    /** 按名称注册或替换模组主题；内置名称不能被覆盖。 */
    public UiTheme registerTheme(String name, UiTheme theme) {
        Objects.requireNonNull(theme, "theme");
        if (name == null || !THEME_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid theme name: " + name);
        }
        if (builtInTheme(name) != null) {
            throw new IllegalArgumentException("Theme name is built in and cannot be replaced: " + name);
        }
        if (themes.containsKey(name)) {
            throw new IllegalStateException("Theme already registered: " + name);
        }
        UiTheme copy = theme.id().equals(name) ? theme : theme.withId(name);
        themes.put(name, copy);
        return copy;
    }

    /**
     * 注册或替换模组主题以进行热重载。内置主题保持不变且无法替换。
     */
    public UiTheme registerOrReplaceTheme(String name, UiTheme theme) {
        Objects.requireNonNull(theme, "theme");
        if (name == null || !THEME_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid theme name: " + name);
        }
        if (builtInTheme(name) != null) {
            throw new IllegalArgumentException("Theme name is built in and cannot be replaced: " + name);
        }
        UiTheme copy = theme.id().equals(name) ? theme : theme.withId(name);
        themes.put(name, copy);
        return copy;
    }

    public Optional<UiTheme> theme(String name) {
        if (name == null) {
            return Optional.empty();
        }
        UiTheme builtIn = builtInTheme(name);
        return builtIn != null ? Optional.of(builtIn) : Optional.ofNullable(themes.get(name));
    }

    private static UiTheme builtInTheme(String name) {
        for (UiTheme theme : UiTheme.BUILT_IN) {
            if (theme.id().equals(name)) {
                return theme;
            }
        }
        return null;
    }

    /** 查找主题并将其应用于主机；未知时返回 false。 */
    public boolean applyTheme(String name, UiHost host) {
        Objects.requireNonNull(host, "host");
        Optional<UiTheme> found = theme(name);
        found.ifPresent(host::setTheme);
        return found.isPresent();
    }

    /** 所有主题名称：内置然后模组主题，排序。 */
    public List<String> themeNames() {
        List<String> names = new ArrayList<>();
        for (UiTheme theme : UiTheme.BUILT_IN) {
            names.add(theme.id());
        }
        names.addAll(themes.keySet());
        Collections.sort(names);
        return Collections.unmodifiableList(names);
    }
}

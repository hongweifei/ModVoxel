package dev.modvoxel.desktop.session;

import dev.modvoxel.api.version.RuntimeVersion;
import dev.modvoxel.app.GameRuntime;
import dev.modvoxel.client.effect.ParticleSystem;
import dev.modvoxel.client.command.LocalCommandService;
import dev.modvoxel.client.ui.ChatModel;
import dev.modvoxel.client.ui.DebugHistory;
import dev.modvoxel.client.ui.InventoryScreen;
import dev.modvoxel.client.ui.UiHost;
import dev.modvoxel.client.ui.UiKeybindings;
import dev.modvoxel.client.ui.UiRegistry;
import dev.modvoxel.client.ui.UiSettings;
import dev.modvoxel.client.world.BlockVisuals;
import dev.modvoxel.client.world.ChunkRenderer;
import dev.modvoxel.client.world.ProceduralAtlas;
import dev.modvoxel.desktop.client.ClientWindow;
import dev.modvoxel.desktop.config.ClientOptions;
import dev.modvoxel.desktop.config.ClientSettingsStore;
import dev.modvoxel.desktop.player.PlayerController;
import dev.modvoxel.client.render.SceneRenderer;
import dev.modvoxel.client.ui.TextRenderer;
import dev.modvoxel.render.RenderBackend;
import dev.modvoxel.render.RenderDevice;
import dev.modvoxel.render.RenderSurface;

/**
 * 正在运行的桌面会话的共享可变状态。所有字段都在渲染线程上拥有和改变；此包中的会话管理器通过此上下文进行协作，不返回到 {@code ClientSession}。上下文每个会话创建一次并在关闭期间清除。
 */
public final class SessionContext {

    public static final String CLIENT_VERSION = RuntimeVersion.text();

    public final ClientOptions options;
    public final UiRegistry uiRegistry = new UiRegistry();
    public final DebugHistory debugHistory = new DebugHistory();
    public final ChatModel chatModel = new ChatModel();
    public LocalCommandService commands;

    public GameRuntime runtime;
    public ClientWindow window;
    public RenderBackend backend;
    public RenderDevice device;
    public RenderSurface surface;
    public ProceduralAtlas atlas;
    public BlockVisuals visuals;
    public ChunkRenderer chunks;
    public PlayerController player;
    public ParticleSystem particles;
    public InventoryScreen inventoryScreen;
    public SceneRenderer sceneRenderer;
    public TextRenderer textRenderer;
    public UiHost uiHost;
    public UiSettings uiSettings;
    public ClientSettingsStore settingsStore;
    public UiKeybindings uiKeybindings;
    public String rendererDescription = "";
    public long sessionStartNanos;
    public long startupNanos;
    public boolean returnCapture;
    public double tickAccumulator;
    public boolean closed;
    public boolean demoHud;
    public boolean debugOverlay;

    public WorldManager world;
    public UiSession ui;
    public ScreenRouter screens;
    public AudioController audio;
    public SignEditorController signEditor;
    public FrameRenderer frames;
    public InputRouter input;
    public AmbientEffects ambient;
    public CursorManager cursors;

    public SessionContext(ClientOptions options) {
        this.options = options;
    }

    /** 启用 {@code --ime-debug} 时记录详细的 IME 诊断。 */
    public void imeLog(String message) {
        if (options.imeDebug()) {
            System.out.println("[ime] " + message);
            System.out.flush();
        }
    }
}

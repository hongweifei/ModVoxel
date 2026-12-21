package dev.modvoxel.client.ui;

/** “关于”选项卡上显示的不可变环境事实。 */
public record UiEnvironmentInfo(
        String clientVersion,
        String javaVersion,
        String backend,
        String renderer,
        int loadedMods) {

    public UiEnvironmentInfo {
        clientVersion = clientVersion == null ? "" : clientVersion;
        javaVersion = javaVersion == null ? "" : javaVersion;
        backend = backend == null ? "" : backend;
        renderer = renderer == null ? "" : renderer;
        loadedMods = Math.max(0, loadedMods);
    }
}

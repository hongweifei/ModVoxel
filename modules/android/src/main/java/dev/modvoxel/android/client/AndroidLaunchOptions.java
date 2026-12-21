package dev.modvoxel.android.client;

import android.content.Intent;

/**
 * 已解析 {@code modvoxel.*} 启动额外功能，用于验证、基准测试、演示视图和音频/帧预算开关。将 Intent 解析排除在活动和渲染器之外。
 */
public record AndroidLaunchOptions(
        boolean demoMode,
        String demoView,
        boolean benchmark,
        int benchmarkFrames,
        int benchmarkWarmup,
        boolean glCheck,
        String qualityOverride,
        Boolean vsyncOverride,
        String languageOverride,
        String startupScreen,
        boolean audioEnabled,
        boolean audioPrewarm,
        boolean audioLowMemory) {

    public static AndroidLaunchOptions fromIntent(Intent intent) {
        boolean demo = intent.getBooleanExtra("modvoxel.demo", false);
        String demoView = intent.getStringExtra("modvoxel.demoView");
        boolean benchmark = intent.getBooleanExtra("modvoxel.benchmark", false);
        String benchmarkView = intent.getStringExtra("modvoxel.benchmarkView");
        if (benchmark && benchmarkView != null && !benchmarkView.isBlank()
                && !"terrain".equalsIgnoreCase(benchmarkView)
                && !"default".equalsIgnoreCase(benchmarkView)) {
            demo = true;
            demoView = benchmarkView;
        }
        Boolean vsyncOverride = intent.hasExtra("modvoxel.vsync")
                ? intent.getBooleanExtra("modvoxel.vsync", true) : null;
        return new AndroidLaunchOptions(
                demo,
                demoView,
                benchmark,
                intent.getIntExtra("modvoxel.benchmarkFrames", 120),
                intent.getIntExtra("modvoxel.benchmarkWarmup", 30),
                intent.getBooleanExtra("modvoxel.glCheck", false),
                intent.getStringExtra("modvoxel.quality"),
                vsyncOverride,
                intent.getStringExtra("modvoxel.language"),
                intent.getStringExtra("modvoxel.screen"),
                !intent.hasExtra("modvoxel.audio")
                        || intent.getBooleanExtra("modvoxel.audio", true),
                intent.getBooleanExtra("modvoxel.audioPrewarm", false),
                !intent.hasExtra("modvoxel.audioLowMemory")
                        || intent.getBooleanExtra("modvoxel.audioLowMemory", true));
    }

    public void applyTo(GameRenderer renderer) {
        renderer.configureBenchmark(benchmark, benchmarkFrames, benchmarkWarmup);
        renderer.setGlCheckEnabled(glCheck);
        renderer.setQualityOverride(qualityOverride);
        if (vsyncOverride != null) {
            renderer.setVsyncOverride(vsyncOverride);
        }
        renderer.setLanguageOverride(languageOverride);
        renderer.setStartupScreen(startupScreen);
        renderer.setAudioEnabled(audioEnabled);
        renderer.setAudioPrewarmEnabled(audioPrewarm);
        renderer.setAudioLowMemory(audioLowMemory);
    }
}

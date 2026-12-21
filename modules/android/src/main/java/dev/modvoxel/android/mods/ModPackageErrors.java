package dev.modvoxel.android.mods;

import java.nio.file.Path;

/** 用于运行时模组包验证和提取的共享诊断格式。 */
final class ModPackageErrors {

    private ModPackageErrors() {
    }

    static String packageError(String packageName, Path source, String reason) {
        return "Invalid mod package '" + packageName + "' (" + source.toAbsolutePath() + "): " + reason;
    }

    static String describe(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.trim().isEmpty()
                ? failure.getClass().getSimpleName()
                : message;
    }
}

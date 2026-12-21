package dev.modvoxel.loader;

/**
 * 加载器故障的共享诊断格式。
 */
final class ModErrors {

    private ModErrors() {
    }

    static String describe(Throwable failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank()
                ? failure.getClass().getName()
                : failure.getClass().getSimpleName() + ": " + message;
    }
}

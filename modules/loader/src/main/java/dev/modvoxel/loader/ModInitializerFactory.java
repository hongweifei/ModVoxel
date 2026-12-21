package dev.modvoxel.loader;

import dev.modvoxel.api.mod.ModInitializer;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

/**
 * 反射地构造由模组描述符声明的入口点实例。
 */
final class ModInitializerFactory {

    private ModInitializerFactory() {
    }

    static List<ModInitializer> constructInitializers(ModContainer container) {
        List<ModInitializer> initializers = new ArrayList<>();
        ClassLoader classLoader = container.classLoader();
        for (String className : container.descriptor().entrypoints()) {
            Class<?> entrypointClass;
            try {
                entrypointClass = classLoader.loadClass(className);
            } catch (ClassNotFoundException | LinkageError failure) {
                throw new ModInitializationException(
                        container.id(),
                        "Entry point '" + className + "' of mod '" + container.id() + "' could not be loaded: "
                                + ModErrors.describe(failure),
                        failure);
            }
            if (!ModInitializer.class.isAssignableFrom(entrypointClass)) {
                throw new ModInitializationException(
                        container.id(),
                        "Entry point '" + className + "' of mod '" + container.id()
                                + "' does not implement " + ModInitializer.class.getName());
            }
            Object instance;
            try {
                instance = entrypointClass.getConstructor().newInstance();
            } catch (InvocationTargetException failure) {
                Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
                throw new ModInitializationException(
                        container.id(),
                        "Constructor of entry point '" + className + "' in mod '" + container.id() + "' failed: "
                                + ModErrors.describe(cause),
                        cause);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
                throw new ModInitializationException(
                        container.id(),
                        "Could not construct entry point '" + className + "' of mod '" + container.id()
                                + "' (a public no-argument constructor is required): "
                                + ModErrors.describe(failure),
                        failure);
            }
            initializers.add((ModInitializer) instance);
        }
        return List.copyOf(initializers);
    }
}

package dev.modvoxel.api.registry;

import dev.modvoxel.api.ResourceLocation;

/**
 * 当注册表中已存在标识符或在第二个标识符下注册相同的值实例时抛出。
 */
public final class DuplicateRegistrationException extends IllegalStateException {

    private final ResourceLocation registryId;
    private final ResourceLocation location;

    public DuplicateRegistrationException(ResourceLocation registryId, ResourceLocation location, String message) {
        super(message);
        this.registryId = registryId;
        this.location = location;
    }

    public ResourceLocation registryId() {
        return registryId;
    }

    public ResourceLocation location() {
        return location;
    }
}

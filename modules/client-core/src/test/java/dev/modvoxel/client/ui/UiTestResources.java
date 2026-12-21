package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.resource.ResourceException;
import dev.modvoxel.api.resource.ResourceManager;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** 测试专用内存资源管理器：严格 UTF-8、缺失快速失败、无类路径回退。 */
final class UiTestResources implements ResourceManager {

    private final Map<String, byte[]> entries = new LinkedHashMap<>();

    UiTestResources putUtf8(String location, String text) {
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(text, "text");
        entries.put(location, text.getBytes(StandardCharsets.UTF_8));
        return this;
    }

    @Override
    public InputStream open(ResourceLocation location) {
        return new ByteArrayInputStream(resolve(location));
    }

    @Override
    public byte[] readBytes(ResourceLocation location) {
        return resolve(location).clone();
    }

    @Override
    public String readUtf8(ResourceLocation location) {
        byte[] data = resolve(location);
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data))
                    .toString();
        } catch (CharacterCodingException failure) {
            throw new ResourceException(location, "test-memory", "Resource is not valid UTF-8", failure);
        }
    }

    @Override
    public boolean exists(ResourceLocation location) {
        return entries.containsKey(location.toString());
    }

    private byte[] resolve(ResourceLocation location) {
        Objects.requireNonNull(location, "location");
        byte[] data = entries.get(location.toString());
        if (data == null) {
            throw new ResourceException(location, "test-memory", "Resource does not exist", null);
        }
        return data;
    }
}

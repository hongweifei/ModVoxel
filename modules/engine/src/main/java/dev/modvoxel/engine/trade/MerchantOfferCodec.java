package dev.modvoxel.engine.trade;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.DataComponentCodec;
import dev.modvoxel.api.content.DataComponentMap;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.api.registry.RegistryKey;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

/**
 * {@link TradeOffer} 列表的严格、确定性持久化编码器。
 *
 * <p>编码结果使用 URL 安全 Base64 文本写入实体 {@code DataTag.StringTag}。二进制负载以大端记录数量与
 * 每条报价的规范化物品/组件、次数与价格参数；解码时验证全部边界、已注册物品和组件负载，并拒绝尾随字节。
 * 最多保存 {@value #MAX_OFFERS} 条报价、{@value #MAX_TEXT_LENGTH} 个字符。</p>
 */
public final class MerchantOfferCodec {

    public static final int MAX_OFFERS = 32;
    public static final int MAX_TEXT_LENGTH = 48_000;
    public static final int MAX_BINARY_LENGTH = 32_768;
    private static final int MAX_COMPONENT_BYTES = 32_768;

    private MerchantOfferCodec() {
    }

    public static String encode(List<TradeOffer> offers, RegistryAccess registries) {
        Objects.requireNonNull(offers, "offers");
        Objects.requireNonNull(registries, "registries");
        if (offers.size() > MAX_OFFERS) {
            throw new IllegalArgumentException(
                    "Trade offer list exceeds " + MAX_OFFERS + " entries: " + offers.size());
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(bytes);
            output.writeByte(1);
            output.writeInt(offers.size());
            for (TradeOffer offer : offers) {
                if (offer == null) {
                    throw new IllegalArgumentException("Trade offers must not contain null");
                }
                writeStack(output, offer.inputA(), registries);
                writeStack(output, offer.inputB(), registries);
                writeStack(output, offer.output(), registries);
                output.writeInt(offer.maxUses());
                output.writeInt(offer.uses());
                output.writeInt(offer.xp());
                output.writeInt((int) Math.round(offer.priceMultiplier() * 10_000.0));
                output.writeInt(offer.demand());
            }
            output.flush();
            byte[] binary = bytes.toByteArray();
            if (binary.length > MAX_BINARY_LENGTH) {
                throw new IllegalArgumentException(
                        "Encoded trade offers exceed " + MAX_BINARY_LENGTH + " bytes: " + binary.length);
            }
            String text = Base64.getUrlEncoder().withoutPadding().encodeToString(binary);
            if (text.length() > MAX_TEXT_LENGTH) {
                throw new IllegalArgumentException(
                        "Encoded trade offers exceed " + MAX_TEXT_LENGTH + " characters: " + text.length());
            }
            return text;
        } catch (IOException failure) {
            throw new IllegalStateException("Unexpected in-memory encoding failure", failure);
        }
    }

    public static List<TradeOffer> decode(String encoded, RegistryAccess registries) {
        Objects.requireNonNull(encoded, "encoded");
        Objects.requireNonNull(registries, "registries");
        if (encoded.isEmpty() || encoded.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException(
                    "Encoded trade offers length must be in [1, " + MAX_TEXT_LENGTH + "]");
        }
        byte[] binary;
        try {
            binary = Base64.getUrlDecoder().decode(encoded);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Encoded trade offers are not valid base64url", invalid);
        }
        if (binary.length == 0 || binary.length > MAX_BINARY_LENGTH) {
            throw new IllegalArgumentException(
                    "Trade offer payload length " + binary.length + " outside [1, " + MAX_BINARY_LENGTH + "]");
        }
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(binary))) {
            int version = input.readUnsignedByte();
            if (version != 1) {
                throw new IllegalArgumentException("Unsupported trade offer format version " + version);
            }
            int count = input.readInt();
            if (count < 0 || count > MAX_OFFERS) {
                throw new IllegalArgumentException(
                        "Trade offer count " + count + " outside [0, " + MAX_OFFERS + "]");
            }
            List<TradeOffer> offers = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                ItemStack inputA = readStack(input, registries, "offer #" + index + " inputA");
                ItemStack inputB = readStack(input, registries, "offer #" + index + " inputB");
                ItemStack output = readStack(input, registries, "offer #" + index + " output");
                int maxUses = input.readInt();
                int uses = input.readInt();
                int xp = input.readInt();
                int scaledMultiplier = input.readInt();
                int demand = input.readInt();
                if (scaledMultiplier < 0 || scaledMultiplier > 10_000) {
                    throw new IllegalArgumentException(
                            "Trade multiplier " + scaledMultiplier + " outside [0, 10000]");
                }
                try {
                    offers.add(new TradeOffer(inputA, inputB, output, maxUses, uses, xp,
                            scaledMultiplier / 10_000.0, demand));
                } catch (IllegalArgumentException invalid) {
                    throw new IllegalArgumentException(
                            "Invalid offer #" + index + ": " + invalid.getMessage(), invalid);
                }
            }
            if (input.read() != -1) {
                throw new IllegalArgumentException("Encoded trade offers contain trailing bytes");
            }
            return List.copyOf(offers);
        } catch (EOFException truncated) {
            throw new IllegalArgumentException("Encoded trade offers are truncated", truncated);
        } catch (IOException failure) {
            throw new IllegalArgumentException("Failed to decode trade offers", failure);
        }
    }

    private static void writeStack(
            DataOutputStream output, ItemStack stack, RegistryAccess registries) throws IOException {
        if (stack.isEmpty()) {
            output.writeByte(0);
            return;
        }
        output.writeByte(1);
        Registry<Item> items = registries.registry(Registries.ITEM);
        RegistryKey<Item> key = items.keyOf(stack.item()).orElseThrow(() ->
                new IllegalArgumentException("Trade offer references unregistered item"));
        byte[] idBytes = key.location().toString().getBytes(StandardCharsets.UTF_8);
        if (idBytes.length > 1024) {
            throw new IllegalArgumentException("Trade offer item id too long");
        }
        output.writeInt(idBytes.length);
        output.write(idBytes);
        output.writeInt(stack.count());
        byte[] components;
        try {
            components = DataComponentCodec.encode(stack.components());
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(
                    "Trade offer stack has invalid components: " + invalid.getMessage(), invalid);
        }
        output.writeInt(components.length);
        output.write(components);
    }

    private static ItemStack readStack(DataInputStream input, RegistryAccess registries, String context)
            throws IOException {
        int present = input.readUnsignedByte();
        if (present == 0) {
            return ItemStack.EMPTY;
        }
        if (present != 1) {
            throw new IllegalArgumentException(context + " present flag must be 0 or 1");
        }
        int idLength = input.readInt();
        if (idLength < 1 || idLength > 1024) {
            throw new IllegalArgumentException(context + " id length out of range: " + idLength);
        }
        if (idLength > input.available()) {
            throw new EOFException("Truncated " + context + " item id");
        }
        byte[] idBytes = new byte[idLength];
        input.readFully(idBytes);
        ResourceLocation location;
        try {
            location = ResourceLocation.parse(new String(idBytes, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(context + " invalid item id", invalid);
        }
        Registry<Item> items = registries.registry(Registries.ITEM);
        Item item = items.get(location).orElseThrow(() ->
                new IllegalArgumentException(context + " references unknown item '" + location + "'"));
        int count = input.readInt();
        int componentLength = input.readInt();
        if (componentLength < 0 || componentLength > MAX_COMPONENT_BYTES) {
            throw new IllegalArgumentException(
                    context + " component length " + componentLength + " out of range");
        }
        if (componentLength > input.available()) {
            throw new EOFException("Truncated " + context + " components");
        }
        byte[] componentBytes = new byte[componentLength];
        input.readFully(componentBytes);
        try {
            DataComponentMap components = DataComponentCodec.decode(componentBytes);
            return ItemStack.of(item, count, components);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException(
                    context + " invalid stack: " + invalid.getMessage(), invalid);
        }
    }
}

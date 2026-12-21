package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.world.ProceduralAtlas;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 锁定资源化前后代表性方块/物品图标的确定性像素输出。 */
class IconPixelRegressionTest {

    private record Expected(String blockHash, String itemHash) {
    }

    private static final Map<String, Expected> EXPECTED = new LinkedHashMap<>();

    static {
        EXPECTED.put("stone", new Expected(
                "071833a9b74924c41ecfe9541699eef848e45156dd28c93c711a5da0740c67d0",
                "c4c3aff30460f8e8f511b707626fd1d6e36d7b3f7d187a4e876c07d7f4fbad19"));
        EXPECTED.put("oak_log", new Expected(
                "4b18babccf69c5b455963e275671b7bb60b1a82c49f11655772171e70ac3aec9",
                "5199d9e4ca5cec887138efd2364a82901cea2851e104dd3cfa35cc497abe14a4"));
        EXPECTED.put("oak_stairs", new Expected(
                "2a29d1f5eb5fb5fa9b3ab4cb30d0f5c8ee6c4cb6d7e69e0dc68a80abc880f5d2",
                "e5da12cb4d0b0d70a108380d191409659377e0e656ccf509bedbea214be81766"));
        EXPECTED.put("torch", new Expected(
                "e1cc5a9f5df0fc9d8dc3b8f08132551cdd8f906bf361591a7900e9efc3f66d1c",
                "b4a0f6e94f3da352077df642e33102ade3a4cd54ecdfd6d7a3a46fb8d2a35b6d"));
        EXPECTED.put("brain_coral", new Expected(
                "3ff271fda4941dbc9d959ad33372c5a0c2c57d199a6270bc179032e5cbc3c83c",
                "3b81c69c5648532fbb177b5a4505da034a2452b3d6f1576b8081e2b131e1f303"));
        EXPECTED.put("potted_poppy", new Expected(
                "c71dacdecb653a1a79c506a7af1d1a0322fc86fcd4e57693a26bbbd966685e08",
                "b883b2c26eed73f9cc7c6adb08224edad430ee7f4a887a69f0035d3ef70db1dd"));
        EXPECTED.put("deepslate_iron_ore", new Expected(
                "642656b8d648ab96b6d641cabcb3a376220994bc0020d208170432d5221f05ca",
                "c619f648d8d0d77e2d3a2e2324001132cf9e1e8061c9187b71f240d6db8ba287"));
        EXPECTED.put("stone_pickaxe", new Expected(
                "c695bb943ac85b3e0a42a8034175feb1154c9c6f62274ac02c22b4efa548635c",
                "1775d8079cda07db87d61495b3ed295817caa2f18ebd1b40c241f4e47e60aa94"));
        EXPECTED.put("diamond", new Expected(
                "f7ab3f2a94aaa93d0c5a795e6d1e5f2350834d7f6a3332c11b887def7993f9dc",
                "e2e6f3c13fd886435ae54baf4ccc52e3064cfffb4561f9a41b17a0ad7e4399ed"));
        EXPECTED.put("apple", new Expected(
                "46029b90c2774d3e627a3dbc5df29eb240deb38eccd9341e1de283a68a00030a",
                "f3aa30b9d50a0d686daef01a6260249f29e07a45ef1de75a10cf5c3e0cb929cd"));
        EXPECTED.put("potion", new Expected(
                "b3ea6f03aa9520b074d5976785b3aa99bf17f0c584db9c804671250604402ccd",
                "3bf4794b32311f14f274986e6d21ed264c2a91fd2598af96857337d4b672fe90"));
        EXPECTED.put("boat", new Expected(
                "97443a935ce42e69afb0c74c86a51ec0e5768169342c22cb00c5a3eedfc0fcac",
                "f5b8e8723571eeb64b1fb4c72d7668ea60be52d7c2a3117c1f33853f81f72490"));
        EXPECTED.put("black_dye", new Expected(
                "94475955350f902a4258b3f2965b747a245d96e08aa0042e9bd5d1290ea91aec",
                "3bf801dead32b435f50404bf2b08eae094f3217e99cccbac0ebf112326c43708"));
        EXPECTED.put("firework_star", new Expected(
                "b6bee4597e0b1a446fc4df9e892b42653e8455ea310421c36bcfff452d3df9e8",
                "22d1c008557cc92968ecab81b8b3a4994b419cd1519790f03be280b8ade494d7"));
    }

    @Test
    void representativeBlockAndItemIconsRemainPixelIdentical() throws Exception {
        List<ResourceLocation> ids = new ArrayList<>();
        for (String path : EXPECTED.keySet()) {
            ids.add(ResourceLocation.of("modvoxel.base", path));
        }
        ProceduralAtlas atlas = ProceduralAtlas.generate(ids, List.of(), ids);
        IconArt.clearCache();
        for (ResourceLocation id : ids) {
            Expected expected = EXPECTED.get(id.path());
            assertEquals(expected.blockHash(), hash(IconArt.block(id, atlas, null)), id + " block");
            assertEquals(expected.itemHash(), hash(IconArt.item(id, atlas, null)), id + " item");
        }
    }

    private static String hash(int[] pixels) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        ByteBuffer buffer = ByteBuffer.allocate(pixels.length * 4);
        for (int pixel : pixels) {
            buffer.putInt(pixel);
        }
        return HexFormat.of().formatHex(digest.digest(buffer.array()));
    }
}

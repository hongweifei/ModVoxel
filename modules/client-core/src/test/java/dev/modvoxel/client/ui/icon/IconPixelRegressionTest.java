package dev.modvoxel.client.ui.icon;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.client.BundledModsFixture;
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
                "b93b36841dcfee40d80b50bd250532e2ad3db197b9c3d1aced0277c508416491",
                "64fcfa736b191d623001ab8954cf79436d179ca1a707861acec1288f421a49a7"));
        EXPECTED.put("oak_log", new Expected(
                "4b18babccf69c5b455963e275671b7bb60b1a82c49f11655772171e70ac3aec9",
                "7dceea2dc2cf97a81108db223bb9cea85bb4e7bb03682012852821f463a71e83"));
        EXPECTED.put("oak_stairs", new Expected(
                "69df686e1c4c762ec1bef057f415ea0eb417f6dcf6b6ed679d8620ab0342df91",
                "b96fdd969ec93cc4619209e07a61c7e37810a326c42ae2c90b778eef0f76aeff"));
        EXPECTED.put("torch", new Expected(
                "e1cc5a9f5df0fc9d8dc3b8f08132551cdd8f906bf361591a7900e9efc3f66d1c",
                "b4a0f6e94f3da352077df642e33102ade3a4cd54ecdfd6d7a3a46fb8d2a35b6d"));
        EXPECTED.put("brain_coral", new Expected(
                "3ff271fda4941dbc9d959ad33372c5a0c2c57d199a6270bc179032e5cbc3c83c",
                "8b404c3b26be77792b7df517938f805e31ded190dac79c46ef68a0687696a35f"));
        EXPECTED.put("potted_poppy", new Expected(
                "c71dacdecb653a1a79c506a7af1d1a0322fc86fcd4e57693a26bbbd966685e08",
                "e6c03fd5113e336868ecf54c18d3b7214f1270c32a17adae3aeb533ec4462be0"));
        EXPECTED.put("deepslate_iron_ore", new Expected(
                "642656b8d648ab96b6d641cabcb3a376220994bc0020d208170432d5221f05ca",
                "33660344dbaaac829d9b4bcaa843e271e1f504df0293675248ca2945f3e71acf"));
        EXPECTED.put("stone_pickaxe", new Expected(
                "262dd0125a41921906b43cc650521f95f299406ea80ad6a6f4f0adb91059032f",
                "1775d8079cda07db87d61495b3ed295817caa2f18ebd1b40c241f4e47e60aa94"));
        EXPECTED.put("diamond", new Expected(
                "e33f17f00ef454a4c59923be22ce9e8430fe8f1c120cbfd10f37ec9f109446f4",
                "e2e6f3c13fd886435ae54baf4ccc52e3064cfffb4561f9a41b17a0ad7e4399ed"));
        EXPECTED.put("apple", new Expected(
                "b278de7d562d3d10051ea24d7fe32b6a56fbb15f983661916d2fc3ec24d2f44c",
                "f3aa30b9d50a0d686daef01a6260249f29e07a45ef1de75a10cf5c3e0cb929cd"));
        EXPECTED.put("potion", new Expected(
                "b3ea6f03aa9520b074d5976785b3aa99bf17f0c584db9c804671250604402ccd",
                "3bf4794b32311f14f274986e6d21ed264c2a91fd2598af96857337d4b672fe90"));
        EXPECTED.put("boat", new Expected(
                "97443a935ce42e69afb0c74c86a51ec0e5768169342c22cb00c5a3eedfc0fcac",
                "f5b8e8723571eeb64b1fb4c72d7668ea60be52d7c2a3117c1f33853f81f72490"));
        EXPECTED.put("black_dye", new Expected(
                "3bab8a4a16b0d92d646359bbdb800e31218a1178b39b511a4b10de473a8783cd",
                "3bf801dead32b435f50404bf2b08eae094f3217e99cccbac0ebf112326c43708"));
        EXPECTED.put("firework_star", new Expected(
                "b6bee4597e0b1a446fc4df9e892b42653e8455ea310421c36bcfff452d3df9e8",
                "22d1c008557cc92968ecab81b8b3a4994b419cd1519790f03be280b8ade494d7"));
    }

    @Test
    void representativeBlockAndItemIconsRemainPixelIdentical() throws Exception {
        List<ResourceLocation> ids = new ArrayList<>();
        for (String path : EXPECTED.keySet()) {
            ids.add(BundledModsFixture.ownedId(path));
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

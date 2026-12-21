package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.mods.base.BaseTestHarness;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.engine.action.BlockActions;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;
import dev.modvoxel.mods.deepfreeze.DeepFreezeContent;
import dev.modvoxel.mods.deepfreeze.JukeboxPlaylist;
import dev.modvoxel.mods.deepfreeze.JukeboxSong;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JukeboxPlaylistTest {

    @Test
    void jukeboxPlaylistCyclesDiscsAndAcceptsHeldDiscs() {
        playlistSwapsInSlotOrderRepeatsEjectsAndSwapsHeldDiscs();
        heldDiscInsertsIntoEmptyJukeboxAndEmptyUseIsIgnored();
    }

    private void playlistSwapsInSlotOrderRepeatsEjectsAndSwapsHeldDiscs() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(77L);
        Block jukeboxBlock = harness.get(Registries.BLOCK, content.jukebox);
        Block chestBlock = harness.get(Registries.BLOCK, content.discChest);
        Item disc = harness.get(Registries.ITEM, content.musicDiscFlurry);
        BlockPos jukeboxPos = new BlockPos(2, 100, 2);
        BlockPos chestPos = jukeboxPos.above();
        world.setBlockState(jukeboxPos, jukeboxBlock.defaultState());
        world.setBlockState(chestPos, chestBlock.defaultState());
        world.createBlockEntity(content.jukeboxBlockEntity.location(), jukeboxPos);
        world.createBlockEntity(content.discChestBlockEntity.location(), chestPos);

        BlockEntity jukebox = world.getBlockEntity(jukeboxPos).orElseThrow();
        BlockEntity chest = world.getBlockEntity(chestPos).orElseThrow();
        Inventory jukeInv = jukebox.inventoryOrThrow();
        Inventory chestInv = chest.inventoryOrThrow();
        chestInv.setStack(2, ItemStack.of(disc, 1));
        chestInv.setStack(7, ItemStack.of(disc, 1));

        world.tick(1);
        assertFalse(jukeInv.getStack(0).isEmpty(), "first disc moves into the jukebox");
        assertTrue(chestInv.getStack(2).isEmpty());
        assertFalse(chestInv.getStack(7).isEmpty());
        assertEquals(2, jukebox.getInt(JukeboxPlaylist.KEY_PLAYLIST_SLOT, -1));
        assertTrue(jukebox.getBoolean(JukeboxPlaylist.KEY_PLAYING, false));
        assertEquals(0, jukebox.getInt(JukeboxPlaylist.KEY_SONG_TIME, -1));
        assertEquals(7, JukeboxPlaylist.comparatorOutput(world, jukeboxPos, content));

        JukeboxSong song = world.registries().registry(DeepFreezeContent.JUKEBOX_SONG)
                .getOrThrow(content.flurrySong.location());
        jukebox.putInt(JukeboxPlaylist.KEY_SONG_TIME, song.lengthTicks() - 1);
        world.tick(2);
        assertEquals(7, jukebox.getInt(JukeboxPlaylist.KEY_PLAYLIST_SLOT, -1));
        assertEquals(0, jukebox.getInt(JukeboxPlaylist.KEY_SONG_TIME, -1));
        assertTrue(jukebox.getBoolean(JukeboxPlaylist.KEY_PLAYING, false));
        assertFalse(chestInv.getStack(7).isEmpty(), "previous disc is placed into the next disc's slot");
        assertTrue(chestInv.getStack(2).isEmpty());

        // 手动弹出将当前光盘提供给播放器并跳转到下一张容器光盘。
        Inventory player = new Inventory(3);
        assertTrue(BlockActions.useBlock(world, harness.events, player, 0, jukeboxPos));
        assertFalse(player.getStack(0).isEmpty());
        assertFalse(jukeInv.getStack(0).isEmpty());
        assertTrue(chestInv.getStack(7).isEmpty());
        assertEquals(7, jukebox.getInt(JukeboxPlaylist.KEY_PLAYLIST_SLOT, -1));
        assertTrue(jukebox.getBoolean(JukeboxPlaylist.KEY_PLAYING, false));

        // 如果容器中没有其他光盘，则当前光盘会重复。
        jukebox.putInt(JukeboxPlaylist.KEY_SONG_TIME, song.lengthTicks() - 1);
        world.tick(3);
        assertFalse(jukeInv.getStack(0).isEmpty());
        assertEquals(0, jukebox.getInt(JukeboxPlaylist.KEY_SONG_TIME, -1));
        assertTrue(jukebox.getBoolean(JukeboxPlaylist.KEY_PLAYING, false));
        assertEquals(7, JukeboxPlaylist.comparatorOutput(world, jukeboxPos, content));

        // 持有的光盘与点唱机中的光盘交换。
        assertTrue(BlockActions.useBlock(world, harness.events, player, 0, jukeboxPos));
        assertFalse(jukeInv.getStack(0).isEmpty());
        assertFalse(player.getStack(0).isEmpty());
        assertEquals(-1, jukebox.getInt(JukeboxPlaylist.KEY_PLAYLIST_SLOT, 0));
        assertEquals(0, jukebox.getInt(JukeboxPlaylist.KEY_SONG_TIME, -1));
        assertTrue(jukebox.getBoolean(JukeboxPlaylist.KEY_PLAYING, false));

        jukebox.putBoolean(JukeboxPlaylist.KEY_PLAYING, false);
        assertEquals(0, JukeboxPlaylist.comparatorOutput(world, jukeboxPos, content));
        jukebox.putBoolean(JukeboxPlaylist.KEY_PLAYING, true);
        assertEquals(7, JukeboxPlaylist.comparatorOutput(world, jukeboxPos, content));
        assertEquals(7, JukeboxPlaylist.comparatorOutput(world, ItemStack.of(disc, 1), content));
        assertEquals(0, JukeboxPlaylist.comparatorOutput(world, ItemStack.EMPTY, content));
    }

    private void heldDiscInsertsIntoEmptyJukeboxAndEmptyUseIsIgnored() {
        BaseTestHarness harness = BaseTestHarness.boot();
        DeepFreezeContent content = new DeepFreezeContent();
        World world = harness.newWorld(78L);
        Block jukeboxBlock = harness.get(Registries.BLOCK, content.jukebox);
        Item disc = harness.get(Registries.ITEM, content.musicDiscFlurry);
        BlockPos jukeboxPos = new BlockPos(2, 100, 2);
        world.setBlockState(jukeboxPos, jukeboxBlock.defaultState());
        world.createBlockEntity(content.jukeboxBlockEntity.location(), jukeboxPos);
        BlockEntity jukebox = world.getBlockEntity(jukeboxPos).orElseThrow();
        Inventory player = new Inventory(2);

        assertFalse(BlockActions.useBlock(world, harness.events, player, 0, jukeboxPos),
                "empty hand on an empty jukebox is not handled");
        player.setStack(0, ItemStack.of(disc, 1));
        assertTrue(BlockActions.useBlock(world, harness.events, player, 0, jukeboxPos));
        assertTrue(player.getStack(0).isEmpty());
        assertFalse(jukebox.inventoryOrThrow().getStack(0).isEmpty());
        assertTrue(jukebox.getBoolean(JukeboxPlaylist.KEY_PLAYING, false));
        assertEquals(0, jukebox.getInt(JukeboxPlaylist.KEY_SONG_TIME, -1));
        assertEquals(7, JukeboxPlaylist.comparatorOutput(world, jukeboxPos, content));
    }
}

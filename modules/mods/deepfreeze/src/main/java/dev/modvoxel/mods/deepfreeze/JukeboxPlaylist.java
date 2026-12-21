package dev.modvoxel.mods.deepfreeze;

import dev.modvoxel.api.content.Block;
import dev.modvoxel.api.content.BlockState;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.mod.ModContext;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.api.registry.RegistryKey;
import dev.modvoxel.engine.block.BlockEntity;
import dev.modvoxel.engine.block.BlockEntityTickEvent;
import dev.modvoxel.engine.block.BlockUseEvent;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.world.World;

import java.util.Objects;
import java.util.Optional;

/**
 * Jukebox 播放列表行为完全由方块实体刻和方块使用挂钩驱动。
 *
 * <p>自动点唱机中的音乐光盘播放其歌曲长度。当标记为 {@code modvoxel.base:jukebox_containers} 的容器位于点唱机正上方时，其槽位中的光盘（按槽位顺序，环绕并跳过空或非光盘槽位）成为播放列表：当曲目结束时，当前光盘将与容器中的下一张光盘交换。当没有其他光盘可用时，当前光盘将重复播放。在点唱机上空手使用会将当前光盘弹出到交互库存槽位，并跳转到下一个可用的容器光盘；使用音乐光盘将其与当前光盘交换。</p>
 */
public final class JukeboxPlaylist {

    public static final String KEY_PLAYLIST_SLOT = "playlist_slot";
    public static final String KEY_SONG_TIME = "song_time";
    public static final String KEY_PLAYING = "playing";

    private JukeboxPlaylist() {
    }

    static void registerEvents(ModContext context, DeepFreezeContent content) {
        context.events().subscribe(BlockEntityTickEvent.class, event -> {
            BlockEntity blockEntity = event.blockEntity();
            if (isJukeboxBlockEntity(event.world(), blockEntity, content)) {
                tick(event.world(), blockEntity, content);
            }
        });
        context.events().subscribe(BlockUseEvent.class, event -> {
            if (handleUse(event, content)) {
                event.cancel();
            }
        });
    }

    private static boolean isJukeboxBlockEntity(World world, BlockEntity blockEntity, DeepFreezeContent content) {
        Registry<dev.modvoxel.api.content.BlockEntityType> types =
                world.registries().registry(Registries.BLOCK_ENTITY_TYPE);
        return types.keyOf(blockEntity.type())
                .map(key -> key.location().equals(content.jukeboxBlockEntity.location()))
                .orElse(false);
    }

    static void tick(World world, BlockEntity jukebox, DeepFreezeContent content) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(jukebox, "jukebox");
        if (!jukebox.hasInventory()) {
            return;
        }
        Inventory jukeboxInventory = jukebox.inventoryOrThrow();
        Inventory container = containerAbove(world, jukebox.position(), content);
        ItemStack current = jukeboxInventory.getStack(0);
        JukeboxSong currentSong = songFor(world, current, content);
        if (currentSong == null) {
            jukebox.putBoolean(KEY_PLAYING, false);
            jukebox.putInt(KEY_SONG_TIME, 0);
            if (container == null) {
                return;
            }
            for (int slot = 0; slot < container.size(); slot++) {
                ItemStack candidate = container.getStack(slot);
                if (songFor(world, candidate, content) != null) {
                    container.setStack(slot, ItemStack.EMPTY);
                    jukeboxInventory.setStack(0, candidate);
                    jukebox.putInt(KEY_PLAYLIST_SLOT, slot);
                    jukebox.putInt(KEY_SONG_TIME, 0);
                    jukebox.putBoolean(KEY_PLAYING, true);
                    return;
                }
            }
            return;
        }
        if (!jukebox.getBoolean(KEY_PLAYING, false)) {
            jukebox.putBoolean(KEY_PLAYING, true);
            jukebox.putInt(KEY_SONG_TIME, 0);
            return;
        }
        int songTime = jukebox.getInt(KEY_SONG_TIME, 0) + 1;
        if (songTime < currentSong.lengthTicks()) {
            jukebox.putInt(KEY_SONG_TIME, songTime);
            return;
        }
        if (container == null) {
            jukebox.putInt(KEY_SONG_TIME, 0);
            return;
        }
        advanceTrack(world, jukebox, jukeboxInventory, container, current, content);
    }

    static void advanceTrack(
            World world,
            BlockEntity jukebox,
            Inventory jukeboxInventory,
            Inventory container,
            ItemStack currentDisc,
            DeepFreezeContent content) {
        int currentSlot = jukebox.getInt(KEY_PLAYLIST_SLOT, -1);
        int size = container.size();
        for (int offset = 1; offset <= size; offset++) {
            int slot = Math.floorMod(currentSlot + offset, size);
            ItemStack candidate = container.getStack(slot);
            if (songFor(world, candidate, content) != null) {
                container.setStack(slot, currentDisc);
                jukeboxInventory.setStack(0, candidate);
                jukebox.putInt(KEY_PLAYLIST_SLOT, slot);
                jukebox.putInt(KEY_SONG_TIME, 0);
                jukebox.putBoolean(KEY_PLAYING, true);
                return;
            }
        }
        jukebox.putInt(KEY_SONG_TIME, 0);
        jukebox.putBoolean(KEY_PLAYING, true);
    }

    static boolean handleUse(BlockUseEvent event, DeepFreezeContent content) {
        World world = event.world();
        if (event.state().block() != block(world, content.jukebox)) {
            return false;
        }
        BlockEntity jukebox = world.getBlockEntity(event.position()).orElse(null);
        if (jukebox == null || !jukebox.hasInventory()) {
            return false;
        }
        Inventory jukeboxInventory = jukebox.inventoryOrThrow();
        ItemStack held = event.held();
        JukeboxSong heldSong = songFor(world, held, content);
        ItemStack current = jukeboxInventory.getStack(0);
        boolean currentIsDisc = songFor(world, current, content) != null;
        Inventory playerInventory = event.container() instanceof Inventory inventory ? inventory : null;
        int playerSlot = event.slot();
        if (!held.isEmpty()) {
            if (heldSong == null) {
                return false;
            }
            if (playerInventory == null || playerSlot < 0) {
                return false;
            }
            jukeboxInventory.setStack(0, held);
            playerInventory.setStack(playerSlot, current);
            jukebox.putInt(KEY_PLAYLIST_SLOT, -1);
            jukebox.putInt(KEY_SONG_TIME, 0);
            jukebox.putBoolean(KEY_PLAYING, true);
            return true;
        }
        if (!currentIsDisc) {
            return false;
        }
        if (playerInventory != null && playerSlot >= 0) {
            playerInventory.setStack(playerSlot, current);
        }
        jukeboxInventory.setStack(0, ItemStack.EMPTY);
        jukebox.putInt(KEY_SONG_TIME, 0);
        jukebox.putBoolean(KEY_PLAYING, false);
        int previousSlot = jukebox.getInt(KEY_PLAYLIST_SLOT, -1);
        Inventory container = containerAbove(world, jukebox.position(), content);
        if (container != null) {
            int size = container.size();
            for (int offset = 1; offset <= size; offset++) {
                int slot = Math.floorMod(previousSlot + offset, size);
                ItemStack candidate = container.getStack(slot);
                if (songFor(world, candidate, content) != null) {
                    container.setStack(slot, ItemStack.EMPTY);
                    jukeboxInventory.setStack(0, candidate);
                    jukebox.putInt(KEY_PLAYLIST_SLOT, slot);
                    jukebox.putInt(KEY_SONG_TIME, 0);
                    jukebox.putBoolean(KEY_PLAYING, true);
                    break;
                }
            }
        }
        if (jukeboxInventory.getStack(0).isEmpty()) {
            jukebox.putInt(KEY_PLAYLIST_SLOT, -1);
            jukebox.putBoolean(KEY_PLAYING, false);
        }
        return true;
    }

    static Inventory containerAbove(World world, BlockPos jukeboxPosition, DeepFreezeContent content) {
        BlockPos above = jukeboxPosition.above();
        if (!world.containsY(above.y())) {
            return null;
        }
        Optional<BlockState> state = world.getLoadedBlockState(above);
        if (state.isEmpty() || !isJukeboxContainer(world, state.get())) {
            return null;
        }
        return world.getBlockEntity(above)
                .filter(BlockEntity::hasInventory)
                .map(BlockEntity::inventoryOrThrow)
                .orElse(null);
    }

    private static boolean isJukeboxContainer(World world, BlockState state) {
        Registry<Block> blocks = world.registries().registry(Registries.BLOCK);
        RegistryKey<Block> key = blocks.keyOf(state.block()).orElse(null);
        return key != null
                && world.registries().tags().isTagged(DeepFreezeContent.TAG_JUKEBOX_CONTAINERS, key);
    }

    /** 返回堆栈的歌曲定义，或者当堆栈不是已知音乐光盘时返回 null。 */
    public static JukeboxSong songFor(World world, ItemStack stack, DeepFreezeContent content) {
        if (stack.isEmpty()) {
            return null;
        }
        Registry<Item> items = world.registries().registry(Registries.ITEM);
        Item flurryItem = items.getOrThrow(content.musicDiscFlurry.location());
        if (stack.item() != flurryItem) {
            return null;
        }
        return world.registries().registry(DeepFreezeContent.JUKEBOX_SONG)
                .getOrThrow(content.flurrySong.location());
    }

    /** 点唱机中当前光盘的比较器信号强度，或未播放时为 0。 */
    public static int comparatorOutput(World world, BlockPos jukeboxPosition, DeepFreezeContent content) {
        BlockEntity jukebox = world.getBlockEntity(jukeboxPosition).orElse(null);
        if (jukebox == null || !jukebox.hasInventory() || !jukebox.getBoolean(KEY_PLAYING, false)) {
            return 0;
        }
        JukeboxSong song = songFor(world, jukebox.inventoryOrThrow().getStack(0), content);
        return song == null ? 0 : song.comparatorOutput();
    }

    /** 当堆栈是已知音乐光盘时，比较器信号强度，否则为 0。 */
    public static int comparatorOutput(World world, ItemStack stack, DeepFreezeContent content) {
        JukeboxSong song = songFor(world, stack, content);
        return song == null ? 0 : song.comparatorOutput();
    }

    private static Block block(World world, RegistryKey<Block> key) {
        return world.registries().registry(Registries.BLOCK).getOrThrow(key.location());
    }
}

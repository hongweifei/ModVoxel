package dev.modvoxel.client.ui;

import java.util.ArrayList;
import java.util.List;

/** 内存中世界列出由世界选择和提示流测试共享的固定装置。 */
final class InMemoryWorlds implements WorldAccess {

    private final List<WorldSave> saves = new ArrayList<>();
    String loaded;
    String createdName;
    long createdSeed;
    final List<String> deleted = new ArrayList<>();
    String renamed;
    String duplicated;

    InMemoryWorlds(List<WorldSave> initial) {
        saves.addAll(initial);
    }

    @Override
    public List<WorldSave> list() {
        return new ArrayList<>(saves);
    }

    @Override
    public WorldSave current() {
        return saves.stream().filter(WorldSave::current).findFirst().orElse(null);
    }

    @Override
    public Result create(String name, long seed) {
        saves.add(new WorldSave(name, seed, 0L, true));
        createdName = name;
        createdSeed = seed;
        return Result.ok();
    }

    @Override
    public Result load(WorldSave save) {
        loaded = save.name();
        return Result.ok();
    }

    @Override
    public Result delete(WorldSave save) {
        saves.removeIf(existing -> existing.name().equals(save.name()));
        deleted.add(save.name());
        return Result.ok();
    }

    @Override
    public Result rename(WorldSave save, String newName) {
        renamed = newName;
        for (int index = 0; index < saves.size(); index++) {
            WorldSave existing = saves.get(index);
            if (existing.name().equals(save.name())) {
                saves.set(index, new WorldSave(newName, existing.seed(), existing.sizeBytes(),
                        existing.current(), existing.lastModifiedEpochMillis(), existing.mode()));
            }
        }
        return Result.ok();
    }

    @Override
    public Result duplicate(WorldSave save, String newName) {
        duplicated = newName;
        saves.add(new WorldSave(newName, save.seed(), save.sizeBytes(), false,
                save.lastModifiedEpochMillis(), save.mode()));
        return Result.ok();
    }
}

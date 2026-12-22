package dev.modvoxel.engine.trade;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.math.BlockPos;
import dev.modvoxel.api.registry.RegistryAccess;
import dev.modvoxel.engine.entity.Entity;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 实体附带的商人档案：职业、等级、经验、声望、疲劳、工作站点、补货时间与持久化交易报价。
 *
 * <p>该视图直接操作实体的 {@code DataTag} 映射，因此所有字段随 MVXW 实体数据自动往返；
 * 内容模组负责决定职业与报价的具体内容，引擎只验证边界并维护持久化契约。</p>
 */
public final class MerchantData {

    public static final String KEY_PROFESSION = "merchant_profession";
    public static final String KEY_LEVEL = "merchant_level";
    public static final String KEY_XP = "merchant_xp";
    public static final String KEY_REPUTATION = "merchant_reputation";
    public static final String KEY_FATIGUE = "merchant_fatigue";
    public static final String KEY_WORKSTATION = "merchant_workstation";
    public static final String KEY_RESTOCK = "merchant_restock";
    public static final String KEY_OFFERS = "merchant_offers";

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 5;
    public static final int MAX_XP = 100_000;
    public static final int MAX_REPUTATION = 10_000;
    public static final int MIN_REPUTATION = -10_000;
    public static final int MAX_FATIGUE = 1_000_000;
    public static final int MAX_WORKSTATION_COORDINATE = 30_000_000;

    /** 对应等级 1..5 的最低经验阈值。 */
    public static final int[] LEVEL_XP_THRESHOLDS = {0, 10, 70, 150, 250};

    private final Entity entity;

    private MerchantData(Entity entity) {
        this.entity = Objects.requireNonNull(entity, "entity");
    }

    public static MerchantData of(Entity entity) {
        return new MerchantData(entity);
    }

    public static int levelForXp(int xp) {
        if (xp < 0) {
            throw new IllegalArgumentException("Merchant xp must not be negative");
        }
        int level = 1;
        for (int index = 1; index < LEVEL_XP_THRESHOLDS.length; index++) {
            if (xp >= LEVEL_XP_THRESHOLDS[index]) {
                level = index + 1;
            }
        }
        return level;
    }

    public Entity entity() {
        return entity;
    }

    public ResourceLocation profession() {
        String raw = entity.getString(KEY_PROFESSION, "");
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return ResourceLocation.parse(raw);
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    public void setProfession(ResourceLocation profession) {
        if (profession == null) {
            entity.removeData(KEY_PROFESSION);
        } else {
            entity.putString(KEY_PROFESSION, profession.toString());
        }
    }

    public int level() {
        return clamp(entity.getInt(KEY_LEVEL, MIN_LEVEL), MIN_LEVEL, MAX_LEVEL);
    }

    public void setLevel(int level) {
        if (level < MIN_LEVEL || level > MAX_LEVEL) {
            throw new IllegalArgumentException(
                    "Merchant level " + level + " outside [" + MIN_LEVEL + ", " + MAX_LEVEL + "]");
        }
        entity.putInt(KEY_LEVEL, level);
    }

    public int xp() {
        return clamp(entity.getInt(KEY_XP, 0), 0, MAX_XP);
    }

    public int setXp(int xp) {
        if (xp < 0 || xp > MAX_XP) {
            throw new IllegalArgumentException("Merchant xp " + xp + " outside [0, " + MAX_XP + "]");
        }
        entity.putInt(KEY_XP, xp);
        int nextLevel = levelForXp(xp);
        int previous = level();
        if (nextLevel != previous) {
            entity.putInt(KEY_LEVEL, nextLevel);
        }
        return nextLevel - previous;
    }

    /** 增加商人经验并同步等级；返回提升的等级数。 */
    public int addXp(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Merchant xp amount must not be negative");
        }
        long next = (long) xp() + amount;
        return setXp((int) Math.min(MAX_XP, next));
    }

    public int reputation() {
        return clamp(entity.getInt(KEY_REPUTATION, 0), MIN_REPUTATION, MAX_REPUTATION);
    }

    public void setReputation(int reputation) {
        if (reputation < MIN_REPUTATION || reputation > MAX_REPUTATION) {
            throw new IllegalArgumentException(
                    "Merchant reputation " + reputation + " outside ["
                            + MIN_REPUTATION + ", " + MAX_REPUTATION + "]");
        }
        entity.putInt(KEY_REPUTATION, reputation);
    }

    public void addReputation(int delta) {
        if (delta == 0) {
            return;
        }
        long next = (long) reputation() + delta;
        setReputation((int) Math.max(MIN_REPUTATION, Math.min(MAX_REPUTATION, next)));
    }

    public int fatigueTicks() {
        return clamp(entity.getInt(KEY_FATIGUE, 0), 0, MAX_FATIGUE);
    }

    public void setFatigueTicks(int ticks) {
        if (ticks < 0 || ticks > MAX_FATIGUE) {
            throw new IllegalArgumentException(
                    "Merchant fatigue " + ticks + " outside [0, " + MAX_FATIGUE + "]");
        }
        entity.putInt(KEY_FATIGUE, ticks);
    }

    public void addFatigue(int ticks) {
        if (ticks < 0) {
            throw new IllegalArgumentException("Merchant fatigue delta must not be negative");
        }
        setFatigueTicks(Math.min(MAX_FATIGUE, fatigueTicks() + ticks));
    }

    public Optional<BlockPos> workstation() {
        String raw = entity.getString(KEY_WORKSTATION, "");
        if (raw.isEmpty()) {
            return Optional.empty();
        }
        String[] parts = raw.split(",", -1);
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            int x = Integer.parseInt(parts[0]);
            int y = Integer.parseInt(parts[1]);
            int z = Integer.parseInt(parts[2]);
            if (Math.abs(x) > MAX_WORKSTATION_COORDINATE
                    || Math.abs(z) > MAX_WORKSTATION_COORDINATE
                    || Math.abs(y) > MAX_WORKSTATION_COORDINATE) {
                return Optional.empty();
            }
            return Optional.of(new BlockPos(x, y, z));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }

    public void setWorkstation(BlockPos position) {
        if (position == null) {
            entity.removeData(KEY_WORKSTATION);
            return;
        }
        if (Math.abs(position.x()) > MAX_WORKSTATION_COORDINATE
                || Math.abs(position.y()) > MAX_WORKSTATION_COORDINATE
                || Math.abs(position.z()) > MAX_WORKSTATION_COORDINATE) {
            throw new IllegalArgumentException("Workstation position out of range: " + position);
        }
        entity.putString(KEY_WORKSTATION, position.x() + "," + position.y() + "," + position.z());
    }

    public long nextRestockTick() {
        return Math.max(0L, entity.getLong(KEY_RESTOCK, 0L));
    }

    public void setNextRestockTick(long tick) {
        if (tick < 0L) {
            throw new IllegalArgumentException("nextRestockTick must not be negative");
        }
        entity.putLong(KEY_RESTOCK, tick);
    }

    public List<TradeOffer> offers(RegistryAccess registries) {
        String encoded = entity.getString(KEY_OFFERS, "");
        if (encoded.isEmpty()) {
            return List.of();
        }
        return MerchantOfferCodec.decode(encoded, registries);
    }

    public Optional<TradeOffer> offer(int index, RegistryAccess registries) {
        List<TradeOffer> current = offers(registries);
        if (index < 0 || index >= current.size()) {
            return Optional.empty();
        }
        return Optional.of(current.get(index));
    }

    public void setOffers(List<TradeOffer> offers, RegistryAccess registries) {
        Objects.requireNonNull(offers, "offers");
        Objects.requireNonNull(registries, "registries");
        if (offers.isEmpty()) {
            entity.removeData(KEY_OFFERS);
        } else {
            entity.putString(KEY_OFFERS, MerchantOfferCodec.encode(offers, registries));
        }
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}

package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.api.registry.Registry;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.entity.EntityDropSpawner;
import dev.modvoxel.engine.entity.ItemDrops;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.TradeExecutor;
import dev.modvoxel.engine.trade.TradeOffer;
import dev.modvoxel.engine.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 平台中立的商人交易界面模型：展示报价、当前声望价格、可交易/售罄状态、分页与确认交易。
 *
 * <p>本地模式直接使用引擎 {@link TradeExecutor} 修改玩家真实 {@link Inventory} 并把溢出掉落生成到世界；
 * 网络模式由 {@link Handler} 发送权威请求，再通过 {@link #applyServerSnapshot} 应用服务端快照。</p>
 */
public final class TradeModel {

    /** 与协议/引擎报价一一对应的客户端报价视图。 */
    public record Offer(
            ItemStack inputA,
            int costA,
            ItemStack inputB,
            int costB,
            ItemStack output,
            int maxUses,
            int uses,
            int xp,
            boolean outOfStock) {
        public Offer {
            Objects.requireNonNull(inputA, "inputA");
            Objects.requireNonNull(inputB, "inputB");
            Objects.requireNonNull(output, "output");
            if (inputA.isEmpty() || output.isEmpty()) {
                throw new IllegalArgumentException("Offer inputs/output must not be empty");
            }
            if (costA < 1 || maxUses < 1 || uses < 0 || uses > maxUses || xp < 0) {
                throw new IllegalArgumentException("Invalid offer counters");
            }
            if (inputB.isEmpty() ? costB != 0 : costB < 1) {
                throw new IllegalArgumentException("Invalid second input cost");
            }
        }

        public boolean hasSecondInput() {
            return !inputB.isEmpty();
        }

        public int remainingUses() {
            return Math.max(0, maxUses - uses);
        }
    }

    /** 网络模式的请求回调；本地模式可为 null。 */
    public interface Handler {
        void selectOffer(int index);

        void trade(int index, boolean bulk);

        void close();
    }

    private final World world;
    private final Entity merchant;
    private final Inventory localInventory;
    private final Registry<Item> items;
    private final Handler handler;
    private final boolean local;
    private final List<ItemStack> networkInventory = new ArrayList<>();
    private ResourceLocation profession = ResourceLocation.of("modvoxel.base", "none");
    private int level = 1;
    private int xp;
    private int reputation;
    private long revision;
    private List<Offer> offers = List.of();
    private int selectedIndex;
    private String lastRejection = "";

    private TradeModel(
            World world,
            Entity merchant,
            Inventory localInventory,
            Registry<Item> items,
            Handler handler,
            boolean local) {
        this.world = world;
        this.merchant = merchant;
        this.localInventory = localInventory;
        this.items = items;
        this.handler = handler;
        this.local = local;
    }

    /** 打开与世界中真实村民/流浪商人的本地交易模型。 */
    public static TradeModel local(World world, Entity merchant, Inventory inventory, Registry<Item> items) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(merchant, "merchant");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(items, "items");
        TradeModel model = new TradeModel(world, merchant, inventory, items, null, true);
        model.refreshFromMerchant();
        return model;
    }

    /** 使用服务端同步的报价/玩家库存构造网络交易模型。 */
    public static TradeModel remote(
            ResourceLocation profession,
            int level,
            int xp,
            int reputation,
            long revision,
            List<Offer> offers,
            int selectedIndex,
            List<ItemStack> playerInventory,
            Registry<Item> items,
            Handler handler) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(handler, "handler");
        TradeModel model = new TradeModel(null, null, null, items, handler, false);
        model.applyServerSnapshot(profession, level, xp, reputation, revision, offers,
                selectedIndex, playerInventory);
        return model;
    }

    public boolean isLocal() {
        return local;
    }

    public ResourceLocation profession() {
        return profession;
    }

    public int level() {
        return level;
    }

    public int xp() {
        return xp;
    }

    public int reputation() {
        return reputation;
    }

    public long revision() {
        return revision;
    }

    public List<Offer> offers() {
        return offers;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public Offer selectedOffer() {
        return selectedIndex >= 0 && selectedIndex < offers.size() ? offers.get(selectedIndex) : null;
    }

    public String lastRejection() {
        return lastRejection;
    }

    public synchronized void applyServerSnapshot(
            ResourceLocation profession,
            int level,
            int xp,
            int reputation,
            long revision,
            List<Offer> offers,
            int selectedIndex,
            List<ItemStack> playerInventory) {
        Objects.requireNonNull(profession, "profession");
        Objects.requireNonNull(offers, "offers");
        Objects.requireNonNull(playerInventory, "playerInventory");
        if (level < 1 || level > 5 || xp < 0 || revision < 0L) {
            throw new IllegalArgumentException("Invalid merchant snapshot profile");
        }
        if (selectedIndex < -1 || selectedIndex >= offers.size()) {
            throw new IllegalArgumentException("selectedIndex out of range: " + selectedIndex);
        }
        this.profession = profession;
        this.level = level;
        this.xp = xp;
        this.reputation = reputation;
        this.revision = revision;
        this.offers = List.copyOf(offers);
        this.selectedIndex = selectedIndex;
        networkInventory.clear();
        networkInventory.addAll(playerInventory);
        this.lastRejection = "";
    }

    public synchronized void updatePlayerInventory(List<ItemStack> inventory) {
        Objects.requireNonNull(inventory, "inventory");
        if (local) {
            return;
        }
        networkInventory.clear();
        networkInventory.addAll(inventory);
    }

    public synchronized void setRejection(String reason) {
        lastRejection = reason == null ? "" : reason;
    }

    public synchronized List<ItemStack> playerInventory() {
        if (local) {
            return localInventory.snapshot();
        }
        return List.copyOf(networkInventory);
    }

    public synchronized boolean canAfford(Offer offer) {
        Objects.requireNonNull(offer, "offer");
        List<ItemStack> inventory = playerInventory();
        if (!hasEnough(inventory, offer.inputA(), offer.costA())) {
            return false;
        }
        return !offer.hasSecondInput() || hasEnough(inventory, offer.inputB(), offer.costB());
    }

    /** 该报价是否可立即交易（库存未耗尽且玩家拥有输入）。 */
    public synchronized boolean isTradable(int index) {
        if (index < 0 || index >= offers.size()) {
            return false;
        }
        Offer offer = offers.get(index);
        return !offer.outOfStock() && canAfford(offer);
    }

    public synchronized boolean selectOffer(int index) {
        if (index < 0 || index >= offers.size()) {
            return false;
        }
        selectedIndex = index;
        if (!local && handler != null) {
            handler.selectOffer(index);
        }
        return true;
    }

    /**
     * 确认当前选中报价。本地模式立即执行并更新库存/报价；网络模式提交权威请求。
     * {@code bulk} 为 Shift 批量交易。
     */
    public synchronized boolean confirmSelected(boolean bulk) {
        return confirmOffer(selectedIndex, bulk);
    }

    public synchronized boolean confirmOffer(int index, boolean bulk) {
        if (index < 0 || index >= offers.size()) {
            return false;
        }
        if (!local) {
            if (handler != null) {
                handler.trade(index, bulk);
                return true;
            }
            return false;
        }
        TradeExecutor.Result result = TradeExecutor.trade(
                world, merchant, localInventory, index, 0, bulk);
        if (result.rejected()) {
            lastRejection = result.rejection() == null ? "" : result.rejection();
            return false;
        }
        lastRejection = "";
        spawnDrops(result.drops());
        refreshFromMerchant();
        return true;
    }

    public synchronized void close() {
        if (!local && handler != null) {
            handler.close();
        }
    }

    /** 本地模式重新读取商人报价/等级/声望。 */
    public synchronized void refreshFromMerchant() {
        if (!local || world == null || merchant == null) {
            return;
        }
        MerchantData data = MerchantData.of(merchant);
        profession = data.profession() == null
                ? ResourceLocation.of("modvoxel.base", "none") : data.profession();
        level = data.level();
        xp = data.xp();
        reputation = data.reputation();
        List<TradeOffer> raw = data.offers(world.registries());
        List<Offer> views = new ArrayList<>(raw.size());
        for (TradeOffer offer : raw) {
            views.add(new Offer(
                    offer.inputA(), offer.adjustedInputA(reputation),
                    offer.inputB(), offer.adjustedInputB(reputation), offer.output(),
                    offer.maxUses(), offer.uses(), offer.xp(), offer.isOutOfStock()));
        }
        offers = List.copyOf(views);
        if (selectedIndex < -1 || selectedIndex >= offers.size()) {
            selectedIndex = offers.isEmpty() ? -1 : Math.max(0, Math.min(selectedIndex, offers.size() - 1));
        }
        revision++;
    }

    public int pageCount(int pageSize) {
        if (pageSize < 1) {
            throw new IllegalArgumentException("pageSize must be positive");
        }
        return Math.max(1, (offers.size() + pageSize - 1) / pageSize);
    }

    public List<Integer> pageIndices(int page, int pageSize) {
        if (pageSize < 1) {
            throw new IllegalArgumentException("pageSize must be positive");
        }
        int pages = pageCount(pageSize);
        int clamped = Math.max(0, Math.min(page, pages - 1));
        int start = clamped * pageSize;
        int end = Math.min(offers.size(), start + pageSize);
        List<Integer> indices = new ArrayList<>(Math.max(0, end - start));
        for (int index = start; index < end; index++) {
            indices.add(index);
        }
        return List.copyOf(indices);
    }

    public ResourceLocation itemId(Item item) {
        Objects.requireNonNull(item, "item");
        return items.keyOf(item).map(key -> key.location())
                .orElse(ResourceLocation.of("modvoxel.base", "unknown"));
    }

    public String displayName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        return UiNames.display(itemId(stack.item()), UiStrings.ENGLISH);
    }

    private static boolean hasEnough(List<ItemStack> inventory, ItemStack template, int count) {
        if (count <= 0) {
            return true;
        }
        if (template.isEmpty()) {
            return false;
        }
        long total = 0L;
        for (ItemStack stack : inventory) {
            if (!stack.isEmpty() && stack.matches(template)) {
                total += stack.count();
                if (total >= count) {
                    return true;
                }
            }
        }
        return false;
    }

    private void spawnDrops(List<ItemStack> drops) {
        if (drops.isEmpty() || world == null || merchant == null) {
            return;
        }
        Registry<dev.modvoxel.api.content.EntityType> types =
                world.registries().registry(Registries.ENTITY_TYPE);
        dev.modvoxel.api.content.EntityType itemType = null;
        for (ResourceLocation id : types.locations()) {
            if ("item".equals(id.path())) {
                itemType = types.get(id).orElse(null);
                break;
            }
        }
        if (itemType == null) {
            return;
        }
        var position = merchant.position().add(0.0, 1.0, 0.0);
        for (ItemStack stack : drops) {
            ItemDrops.spawn(world, itemType, position, stack,
                    ItemDrops.DEFAULT_PICKUP_DELAY_TICKS);
        }
    }
}

package dev.modvoxel.client.ui;

import dev.modvoxel.api.ResourceLocation;
import dev.modvoxel.api.content.EntityType;
import dev.modvoxel.api.content.Item;
import dev.modvoxel.api.content.ItemStack;
import dev.modvoxel.api.math.Vec3;
import dev.modvoxel.api.registry.Registries;
import dev.modvoxel.client.BundledModsFixture;
import dev.modvoxel.engine.entity.Entity;
import dev.modvoxel.engine.inventory.Inventory;
import dev.modvoxel.engine.trade.MerchantData;
import dev.modvoxel.engine.trade.TradeOffer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.modvoxel.client.ui.UiTestSupport.clickNode;
import static dev.modvoxel.client.ui.UiTestSupport.draw;
import static dev.modvoxel.client.ui.UiTestSupport.host;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradeUiTest {

    @Test
    void localTradeModelPagingSelectionBulkAndScreenWorkEndToEnd() {
        try (BundledModsFixture fixture = BundledModsFixture.open("trade-ui-", 29L)) {
            var runtime = fixture.runtime();
            var world = runtime.world();
            var items = runtime.registries().registry(Registries.ITEM);
            Item wheat = items.getOrThrow(ResourceLocation.parse("modvoxel.farming:wheat"));
            Item emerald = items.getOrThrow(ResourceLocation.parse("modvoxel.minerals:emerald"));
            EntityType villagerType = runtime.registries().registry(Registries.ENTITY_TYPE)
                    .getOrThrow(ResourceLocation.parse("modvoxel.base:villager"));
            Entity villager = world.spawnEntity(villagerType, new Vec3(4.5, 40.0, 4.5)).orElseThrow();
            MerchantData data = MerchantData.of(villager);
            data.setProfession(ResourceLocation.parse("modvoxel.base:farmer"));
            data.setLevel(2);
            data.setXp(25);
            data.setReputation(20);
            List<TradeOffer> offers = new ArrayList<>();
            for (int index = 0; index < 6; index++) {
                offers.add(new TradeOffer(
                        ItemStack.of(wheat, 2 + index), ItemStack.EMPTY,
                        ItemStack.of(emerald, 1), 2, 0, 2, 0.0, 0));
            }
            data.setOffers(offers, runtime.registries());

            Inventory player = new Inventory(36);
            player.setStack(0, ItemStack.of(wheat, 64));
            TradeModel model = TradeModel.local(world, villager, player, items);
            assertEquals("farmer", model.profession().path());
            assertEquals(2, model.level());
            assertEquals(6, model.offers().size());
            assertEquals(2, model.pageCount(4));
            assertEquals(List.of(0, 1, 2, 3), model.pageIndices(0, 4));
            assertEquals(List.of(4, 5), model.pageIndices(1, 4));
            assertTrue(model.isTradable(0));
            assertEquals(1, model.offers().get(0).costA(),
                    "reputation 20 must discount a 2-wheat offer down to 1");

            TradeScreen screen = new TradeScreen(model, null, null);
            UiHost uiHost = host(1280, 720);
            uiHost.pushImmediate(screen);
            assertTrue(draw(uiHost, 1280, 720).solid().vertexCount() > 100);
            assertTrue(uiHost.accessibilityTree().stream().anyMatch(node -> node.id().equals("trade.confirm")));
            assertTrue(uiHost.accessibilityTree().stream().anyMatch(node -> node.id().equals("trade.offer.0")));
            assertTrue(uiHost.accessibilityTree().stream().anyMatch(node -> node.id().equals("trade.next")));
            clickNode(uiHost, "trade.next");
            draw(uiHost, 1280, 720);
            assertEquals(1, screen.page());
            assertTrue(uiHost.accessibilityTree().stream().anyMatch(node -> node.id().equals("trade.offer.4")));
            clickNode(uiHost, "trade.previous");
            draw(uiHost, 1280, 720);
            assertEquals(0, screen.page());

            clickNode(uiHost, "trade.mode");
            draw(uiHost, 1280, 720);
            assertTrue(screen.bulk());
            clickNode(uiHost, "trade.offer.1");
            draw(uiHost, 1280, 720);
            assertEquals(1, model.selectedIndex());
            clickNode(uiHost, "trade.confirm");
            draw(uiHost, 1280, 720);
            assertEquals(2, model.offers().get(1).uses(),
                    "bulk confirm must execute up to the offer's remaining uses");
            assertTrue(model.offers().get(1).outOfStock());
            assertEquals(62, playerSnapshotCount(player, wheat));
            assertEquals(2, playerSnapshotCount(player, emerald));
        }
    }

    @Test
    void remoteTradeModelTracksServerSnapshotAffordabilityAndHandlerCalls() {
        try (BundledModsFixture fixture = BundledModsFixture.open("trade-remote-", 31L)) {
            var runtime = fixture.runtime();
            var items = runtime.registries().registry(Registries.ITEM);
            Item wheat = items.getOrThrow(ResourceLocation.parse("modvoxel.farming:wheat"));
            Item emerald = items.getOrThrow(ResourceLocation.parse("modvoxel.minerals:emerald"));
            TradeModel.Offer tradable = new TradeModel.Offer(
                    ItemStack.of(wheat, 2), 2, ItemStack.EMPTY, 0, ItemStack.of(emerald, 1),
                    2, 0, 2, false);
            TradeModel.Offer exhausted = new TradeModel.Offer(
                    ItemStack.of(wheat, 1), 1, ItemStack.EMPTY, 0, ItemStack.of(emerald, 1),
                    1, 1, 1, true);
            AtomicInteger selected = new AtomicInteger(-1);
            AtomicInteger traded = new AtomicInteger(-1);
            AtomicInteger closed = new AtomicInteger();
            TradeModel.Handler handler = new TradeModel.Handler() {
                @Override
                public void selectOffer(int index) {
                    selected.set(index);
                }

                @Override
                public void trade(int index, boolean bulk) {
                    traded.set(index);
                }

                @Override
                public void close() {
                    closed.incrementAndGet();
                }
            };
            List<ItemStack> inventory = new ArrayList<>(java.util.Collections.nCopies(36, ItemStack.EMPTY));
            inventory.set(0, ItemStack.of(wheat, 2));
            TradeModel model = TradeModel.remote(
                    ResourceLocation.parse("modvoxel.base:farmer"), 1, 0, 0, 4L,
                    List.of(tradable, exhausted), 0, inventory, items, handler);
            assertTrue(model.isTradable(0));
            assertFalse(model.isTradable(1), "exhausted offer must not be tradable");
            assertTrue(model.selectOffer(0));
            assertEquals(0, selected.get());
            assertTrue(model.confirmSelected(false));
            assertEquals(0, traded.get());
            model.setRejection("not enough items");
            assertEquals("not enough items", model.lastRejection());
            model.close();
            assertEquals(1, closed.get());
            model.updatePlayerInventory(List.of());
            assertFalse(model.isTradable(0), "empty inventory must make offer unaffordable");
        }
    }

    private static int playerSnapshotCount(Inventory inventory, Item item) {
        int count = 0;
        for (int slot = 0; slot < inventory.size(); slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty() && stack.item() == item) {
                count += stack.count();
            }
        }
        return count;
    }
}

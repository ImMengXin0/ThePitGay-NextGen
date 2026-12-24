package net.mizukilab.pit.data.operator;

import cn.charlotte.pit.ThePit;
import cn.charlotte.pit.data.PlayerInvBackup;
import cn.charlotte.pit.data.PlayerProfile;
import cn.charlotte.pit.data.sub.PlayerInv;
import cn.charlotte.pit.data.sub.PlayerWarehouse;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.ReplaceOptions;
import net.mizukilab.pit.PaperTestBootstrap;
import net.mizukilab.pit.database.MongoDB;
import net.mizukilab.pit.listener.WarehouseListener;
import org.bson.*;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.conversions.Bson;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.inventory.CraftInventoryCustom;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.*;
import org.junit.*;
import org.mockito.MockedStatic;
import org.mongojack.JacksonMongoCollection;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class StorageSaveIntegrationTest {
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ThePit> pit;
    private Player player;
    private PlayerProfile profile;
    private ProfileOperator profiles;
    private PackedOperator operator;
    private final ItemStack[] items = new ItemStack[41];
    private final List<RawBsonDocument> writes = new ArrayList<>();
    private final List<RawBsonDocument> backups = new ArrayList<>();
    private Runnable beforeProfileWrite = () -> {};

    @Before public void setup() {
        bukkit = PaperTestBootstrap.mockBukkit();
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
        bukkit.when(() -> Bukkit.createInventory(any(), anyInt(), anyString())).thenAnswer(call ->
                new CraftInventoryCustom((InventoryHolder) call.getArgument(0), (int) call.getArgument(1), (String) call.getArgument(2)));
        pit = mockStatic(ThePit.class);
        var plugin = mock(ThePit.class);
        when(plugin.getLogger()).thenReturn(mock(java.util.logging.Logger.class));
        pit.when(ThePit::getInstance).thenReturn(plugin);
        MongoDB mongo = mock(MongoDB.class);
        when(plugin.getMongoDB()).thenReturn(mongo);
        var players = collection(PlayerProfile.class, writes);
        var inv = collection(PlayerInvBackup.class, backups);
        when(mongo.getProfileCollection()).thenReturn(players);
        when(mongo.getInvCollection()).thenReturn(inv);
        profiles = new ProfileOperator(plugin);
        when(plugin.getProfileOperator()).thenReturn(profiles);
        UUID id = UUID.randomUUID();
        player = mock(Player.class);
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
        when(player.getName()).thenReturn("Tester");
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(true);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.getContents()).thenAnswer(call -> items.clone());
        when(inventory.getArmorContents()).thenReturn(new ItemStack[4]);
        profile = new PlayerProfile(id, "Tester");
        profile.setLoaded(true);
        profile.setLogin(true);
        operator = new PackedOperator(plugin);
        operator.policy = mock(ExecutionPolicy.class);
        operator.lastBoundPlayer = player;
        operator.profile = profile;
        profiles.operators.put(id, operator);
    }

    @After public void cleanup() {
        if (pit != null) pit.close();
        if (bukkit != null) bukkit.close();
    }

    // Use the production MongoJack registry and replace only the network transport.
    @SuppressWarnings("unchecked")
    private <T> JacksonMongoCollection<T> collection(Class<T> type, List<RawBsonDocument> log) {
        MongoCollection<T> base = mock(MongoCollection.class);
        var registry = new AtomicReference<>(MongoClientSettings.getDefaultCodecRegistry());
        when(base.withDocumentClass(type)).thenReturn(base);
        when(base.getCodecRegistry()).thenAnswer(call -> registry.get());
        when(base.withCodecRegistry(any(CodecRegistry.class))).thenAnswer(call -> {
            registry.set(call.getArgument(0));
            return base;
        });
        var typed = JacksonMongoCollection.builder().build(base, type, UuidRepresentation.JAVA_LEGACY);
        MongoCollection<RawBsonDocument> raw = mock(MongoCollection.class);
        when(base.withDocumentClass(RawBsonDocument.class)).thenReturn(raw);
        doAnswer(call -> {
            if (log == writes) beforeProfileWrite.run();
            RawBsonDocument document = call.getArgument(1);
            var wire = new RawBsonDocument(document, registry.get().get(RawBsonDocument.class));
            String key = type == PlayerProfile.class ? "uuid" : "backupUuid";
            var query = call.<Bson>getArgument(0).toBsonDocument(BsonDocument.class, registry.get());
            assertEquals(wire.getString(key), query.getString(key));
            assertTrue(call.<ReplaceOptions>getArgument(2).isUpsert());
            log.add(wire);
            return null;
        }).when(raw).replaceOne(any(Bson.class), any(RawBsonDocument.class), any(ReplaceOptions.class));
        return typed;
    }

    private void closeWarehouse() {
        var view = mock(InventoryView.class);
        when(view.getPlayer()).thenReturn(player);
        when(view.getTopInventory()).thenReturn(profile.getWarehouse().getWarehouse(1));
        new WarehouseListener().onInventoryClose(new InventoryCloseEvent(view));
    }

    private void moveGold(int inBackpack) {
        items[0] = new ItemStack(Material.GOLD_INGOT, inBackpack);
        profile.getWarehouse().getWarehouse(1).setItem(0, new ItemStack(Material.GOLD_INGOT, 40 - inBackpack));
    }

    private void assertGold(int expected) {
        assertNull(operator.throwable);
        assertEquals(1, writes.size());
        assertEquals(1, backups.size());
        var doc = writes.getFirst();
        assertEquals(profile.getUuid(), doc.getString("uuid").getValue());
        assertFalse(doc.containsKey("_id"));
        assertFalse(doc.containsKey("formattedName"));
        assertFalse(doc.containsKey("formattedNameWithRoman"));
        var backpack = doc.getDocument("inventory");
        assertEquals(backpack, backups.getFirst().getDocument("inv"));
        var saved = PlayerInv.deserialization(backpack.getString("inv").getValue());
        assertEquals(expected, saved.getContents()[0].getAmount());
        var storage = PlayerWarehouse.deserialization(doc.getDocument("warehouse").getString("content").getValue());
        assertEquals(40 - expected, storage.getWarehouse(1).getItem(0).getAmount());
    }

    @Test public void closeDefersBothWritesAndCapturesBothSidesAtOnce() {
        moveGold(17);
        closeWarehouse();
        assertTrue("inventory close performed synchronous writes", backups.isEmpty() && writes.isEmpty());
        assertFalse(operator.quitFlag || operator.fireExit);
        moveGold(4);
        operator.drainTasksOnCurrentThread();
        assertGold(17);
    }

    @Test public void autosaveUsesTheSameInstantForBackpackAndWarehouse() {
        moveGold(28);
        profiles.doSaveProfiles();
        assertTrue(backups.isEmpty() && writes.isEmpty());
        moveGold(3);
        operator.drainTasksOnCurrentThread();
        assertGold(28);
    }

    @Test public void blockHeadKeepsTheEntryInventoryThroughAutosaveAndDisconnect() {
        moveGold(12);
        var event = new net.mizukilab.pit.events.impl.major.BlockHeadEvent();
        event.newdata(player);
        assertTrue(profile.isTempInvUsing());
        items[0].setAmount(2);
        profiles.doSaveProfiles();
        operator.drainTasksOnCurrentThread();
        assertGold(12);
        event.onQuit(new org.bukkit.event.player.PlayerQuitEvent(player, (String) null));
        assertFalse(profile.isTempInvUsing());
        verify(player.getInventory()).setContents(argThat(saved -> saved[0].getAmount() == 12));
    }

    @Test public void cancelledSpireTeleportRestoresTheKitImmediately() {
        var world = mock(org.bukkit.World.class);
        when(player.getWorld()).thenReturn(world);
        var center = new org.bukkit.Location(world, 10, 60, 20);
        var config = mock(net.mizukilab.pit.config.PitWorldConfig.class);
        when(config.getPortalPosA()).thenReturn(center);
        when(config.getPortalPosB()).thenReturn(center);
        when(config.getSpireFloorLoc()).thenReturn(List.of(center));
        when(ThePit.getInstance().getPitConfig()).thenReturn(config);
        var scheduler = mock(org.bukkit.scheduler.BukkitScheduler.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        moveGold(13);
        var event = new net.mizukilab.pit.events.impl.major.SpireEvent();
        event.setActive(true);
        event.onJoinArea(new org.bukkit.event.entity.EntityPortalEnterEvent(player, center, org.bukkit.PortalType.ENDER));
        var task = org.mockito.ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLater(any(), task.capture(), eq(0L));
        try (var reset = mockStatic(net.mizukilab.pit.util.PlayerUtil.class);
             var swords = mockConstruction(net.mizukilab.pit.item.type.SpireSword.class)) {
            task.getValue().run();
        }
        verify(player).teleport(any(org.bukkit.Location.class));
        assertFalse(profile.isTempInvUsing());
        verify(player.getInventory()).setContents(argThat(saved -> saved[0].getAmount() == 13));
    }

    @Test public void temporaryKitCannotEnterPermanentStorage() {
        assertTrue(profile.beginEventInventory(player));
        var view = mock(InventoryView.class);
        when(view.getPlayer()).thenReturn(player);
        when(view.getTopInventory()).thenReturn(profile.getWarehouse().getWarehouse(1));
        var event = new org.bukkit.event.inventory.InventoryOpenEvent(view);
        new WarehouseListener().onInventoryOpen(event);
        assertTrue(event.isCancelled());
        profile.getEnderChest().openEnderChest(player);
        verify(player, never()).openInventory(any(Inventory.class));
    }

    @Test public void finalSaveSupersedesAnyQueuedWarehouseClose() {
        moveGold(12);
        closeWarehouse();
        moveGold(30);
        profile.save(player);
        operator.drainTasksOnCurrentThread();
        assertGold(30);
    }

    @Test public void rapidClosesCoalesceAndQuitStillWritesTheLastState() {
        moveGold(17);
        closeWarehouse();
        moveGold(15);
        closeWarehouse();
        assertEquals(1, operator.operations.size());
        moveGold(3);
        profile.setInventory(PlayerInv.fromPlayerInventory(player.getInventory()));
        operator.save(true, true);
        operator.drainTasksOnCurrentThread();
        assertGold(3);
    }

    @Test public void retryReusesTheBackupKeyAndDoesNotReadTheLiveInventoryAgain() {
        moveGold(7);
        closeWarehouse();
        beforeProfileWrite = () -> { throw new IllegalStateException("simulated failure"); };
        operator.drainTasksOnCurrentThread();
        assertTrue(writes.isEmpty());
        assertTrue(operator.hasAnyOperation());
        assertTrue(operator.nextSaveAttemptAt > 0);
        var backup = backups.removeFirst();
        moveGold(9);
        beforeProfileWrite = () -> {};
        operator.nextSaveAttemptAt = 0;
        operator.drainTasksOnCurrentThread();
        assertGold(7);
        assertEquals(backup, backups.getFirst());
    }

    @Test public void replacedProfileCannotWriteItsPendingSnapshot() {
        moveGold(15);
        closeWarehouse();
        operator.profile = new PlayerProfile(profile.getPlayerUuid(), "Replacement");
        operator.profile.setLoaded(true);
        operator.drainTasksOnCurrentThread();
        assertTrue(writes.isEmpty() && backups.isEmpty());
    }

    @Test public void shutdownImmediatelyAfterARetryDoesNotSkipTheQuitSave() throws Exception {
        moveGold(17);
        closeWarehouse();
        beforeProfileWrite = () -> { throw new IllegalStateException("simulated failure"); };
        operator.drainTasksOnCurrentThread();
        assertTrue(operator.nextSaveAttemptAt > 0);
        backups.clear();
        beforeProfileWrite = () -> {};
        moveGold(6);
        profile.setInventory(PlayerInv.fromPlayerInventory(player.getInventory()));
        operator.save(true, true);
        profiles.close();
        assertGold(6);
    }

    @Test public void slowDatabaseDoesNotBlockTheNextCloseOrReorderWrites() throws Exception {
        moveGold(32);
        closeWarehouse();
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        beforeProfileWrite = () -> {
            started.countDown();
            try {
                assertTrue("close blocked on the previous database write", release.await(5, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        };
        var worker = CompletableFuture.runAsync(operator::drainTasksOnCurrentThread);
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS));
            moveGold(19);
            closeWarehouse();
            moveGold(16);
            closeWarehouse();
            moveGold(5);
        } finally {
            release.countDown();
            worker.get(10, TimeUnit.SECONDS);
        }
        assertEquals(2, writes.size());
        assertEquals(2, backups.size());
        assertEquals(32, PlayerInv.deserialization(writes.removeFirst().getDocument("inventory")
                .getString("inv").getValue()).getContents()[0].getAmount());
        backups.removeFirst();
        assertGold(16);
    }
}

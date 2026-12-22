package net.mizukilab.pit.listener;

import cn.charlotte.pit.ThePit;
import cn.charlotte.pit.api.PitInternalHook;
import cn.charlotte.pit.data.PlayerProfile;
import cn.charlotte.pit.data.sub.PlayerInv;
import cn.charlotte.pit.data.sub.PlayerOption;
import cn.charlotte.pit.event.ItemLiveDropEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Abilities;
import net.mizukilab.pit.PaperTestBootstrap;
import net.mizukilab.pit.enchantment.EnchantmentFactor;
import net.mizukilab.pit.enchantment.type.ragerare.Regularity;
import net.mizukilab.pit.enchantment.type.rare.BillionaireEnchant;
import net.mizukilab.pit.item.factory.ItemFactory;
import net.mizukilab.pit.item.type.*;
import net.mizukilab.pit.item.type.mythic.MythicLeggingsItem;
import net.mizukilab.pit.item.type.mythic.MythicSwordItem;
import net.mizukilab.pit.util.PlayerUtil;
import net.mizukilab.pit.util.item.ItemBuilder;
import net.mizukilab.pit.util.item.ItemUtil;
import org.bukkit.*;
import org.bukkit.craftbukkit.inventory.CraftInventoryPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.*;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Paper's real indexed player inventory, including armor, offhand and persisted snapshots. */
public class DeathInventoryIntegrationTest {
    private interface Fighter extends Player { @Override double getHealth(); }
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ThePit> pit;
    private MockedStatic<PlayerProfile> profiles;
    private MockedStatic<PlayerUtil> players;
    private final PitInternalHook previousApi = ThePit.api;
    private final CombatListener previousCombat = CombatListener.INSTANCE;
    private final ThePit plugin = mock(ThePit.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private final World arena = mock(World.class);
    private final Regularity regularity = new Regularity();
    private final BillionaireEnchant billionaire = new BillionaireEnchant();
    private final ItemFactory items = new ItemFactory();
    private CraftInventoryPlayer inventory;
    private Fighter victim;
    private PlayerProfile profile;
    private CombatListener combat;

    @Before public void setup() {
        bukkit = PaperTestBootstrap.mockBukkit();
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(org.bukkit.plugin.PluginManager.class));
        pit = mockStatic(ThePit.class);
        pit.when(ThePit::getInstance).thenReturn(plugin);
        ThePit.api = mock(PitInternalHook.class);
        pit.when(ThePit::getApi).thenReturn(ThePit.api);
        when(ThePit.api.getWatermark()).thenReturn("test");
        EnchantmentFactor enchants = new EnchantmentFactor();
        enchants.registerEnchantment(regularity);
        enchants.registerEnchantment(billionaire);
        when(plugin.getEnchantmentFactor()).thenReturn(enchants);
        when(plugin.getItemFactory()).thenReturn(items);
        try (var warehouses = mockConstruction(cn.charlotte.pit.data.sub.PlayerWarehouse.class);
             var enderChests = mockConstruction(cn.charlotte.pit.data.sub.PlayerEnderChest.class)) {
            profiles = mockStatic(PlayerProfile.class);
        }
        players = mockStatic(PlayerUtil.class);
        ServerPlayer human = mock(ServerPlayer.class);
        when(human.getAbilities()).thenReturn(new Abilities());
        var container = new net.minecraft.world.entity.player.Inventory(human, new EntityEquipment());
        when(human.getInventory()).thenReturn(container);
        inventory = new CraftInventoryPlayer(container);
        victim = fighter(inventory);
        profile = PlayerProfile.getPlayerProfileByUuid(victim.getUniqueId());
        when(profile.getDamageMap()).thenReturn(new HashMap<>());
        when(profile.getChosePerk()).thenReturn(new HashMap<>());
        when(profile.getPlayerOption()).thenReturn(new PlayerOption());
        combat = new CombatListener();
    }

    private Fighter fighter(PlayerInventory inv) {
        Fighter player = mock(Fighter.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(player.isOnline()).thenReturn(true);
        when(player.getHealth()).thenReturn(20D);
        when(player.getWorld()).thenReturn(arena);
        when(player.getInventory()).thenReturn(inv);
        PlayerProfile loaded = mock(PlayerProfile.class);
        when(loaded.isInArena()).thenReturn(true);
        profiles.when(() -> PlayerProfile.getPlayerProfileByUuid(id)).thenReturn(loaded);
        return player;
    }

    @After public void cleanup() {
        CombatListener.INSTANCE = previousCombat;
        ThePit.api = previousApi;
        if (players != null) players.close();
        if (profiles != null) profiles.close();
        if (pit != null) pit.close();
        if (bukkit != null) bukkit.close();
    }

    private ItemStack sword(int lives) {
        var sword = new MythicSwordItem();
        sword.setUuid(UUID.randomUUID());
        sword.setMaxLive(20);
        sword.setLive(lives);
        sword.getEnchantments().put(billionaire, 2);
        return sword.toItemStack();
    }

    private static int lives(ItemStack stack) {
        return ItemUtil.getExtra(stack).getIntOr("live", -1);
    }

    private PlayerDeathEvent death() {
        PlayerDeathEvent event = mock(PlayerDeathEvent.class);
        when(event.getEntity()).thenReturn(victim);
        return event;
    }

    @Test public void ordinaryDeathChargesEachEquippedAndCarriedItemOnceAndSavesTheResult() {
        inventory.setHelmet(new AngelHelmet().toItemStack());
        inventory.setChestplate(new AngelChestplate().toItemStack());
        inventory.setBoots(new AngelBoots().toItemStack());
        var pants = new MythicLeggingsItem();
        pants.setUuid(UUID.randomUUID());
        pants.setLive(2);
        pants.setMaxLive(20);
        pants.getEnchantments().put(regularity, 3);
        inventory.setLeggings(pants.toItemStack());
        inventory.setItem(0, sword(12));
        inventory.setItem(12, sword(1));
        inventory.setItemInOffHand(sword(6));
        inventory.setItem(19, new ItemBuilder(Material.APPLE).internalName("lost").deathDrop(true).build());
        combat.onKilled(death());
        combat.handlePlayerDeath(victim, null, true); // same death, extension fallback
        assertEquals(99, lives(inventory.getHelmet()));
        assertEquals(99, lives(inventory.getChestplate()));
        assertEquals(99, lives(inventory.getBoots()));
        assertEquals(1, lives(inventory.getLeggings()));
        assertEquals(pants.getUuid(), ItemUtil.getUUIDObj(inventory.getLeggings()));
        assertEquals(11, lives(inventory.getItem(0)));
        assertEquals(5, lives(inventory.getItemInOffHand()));
        assertNull(inventory.getItem(12));
        assertNull(inventory.getItem(19));
        var saved = ArgumentCaptor.forClass(PlayerInv.class);
        verify(profile).setInventory(saved.capture());
        assertEquals(1, lives(saved.getValue().getLeggings()));
        assertEquals(11, lives(saved.getValue().getContents()[0]));
        verify(profile).setDeaths(1);
    }

    @Test public void lethalRegularityHitAndDuplicateBukkitDeathSettleExactlyOnce() {
        Fighter attacker = fighter(mock(PlayerInventory.class));
        ItemStack leggings = new ItemStack(Material.LEATHER_LEGGINGS);
        when(attacker.getInventory().getLeggings()).thenReturn(leggings);
        when(ThePit.api.getItemEnchantLevel(leggings, "regularity")).thenReturn(3);
        inventory.setLeggings(new AngelLeggings().toItemStack());
        inventory.setItem(4, sword(8));
        when(victim.getHealth()).thenReturn(0.5D);
        doAnswer(call -> {
            assertTrue(Regularity.isFollowUp(attacker, victim));
            assertTrue((double) call.getArgument(0) >= victim.getHealth());
            combat.handlePlayerDeath(victim, attacker, true); // instant respawn path
            combat.onKilled(death());
            return null;
        }).when(victim).damage(anyDouble(), eq(attacker));
        regularity.damage(new EntityDamageByEntityEvent(attacker, victim,
                EntityDamageEvent.DamageCause.ENTITY_ATTACK, 1D));
        var task = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTaskLater(eq(plugin), task.capture(), eq(5L));
        task.getValue().run();
        verify(profile).setDeaths(1);
        assertEquals(99, lives(inventory.getLeggings()));
        assertEquals(7, lives(inventory.getItem(4)));
    }

    @Test public void protectionIsPerDeathAndLuckyArmorDoesNotExposeLaterSlots() {
        ItemStack feathers = FunkyFeather.toItemStack();
        feathers.setAmount(2);
        inventory.setItem(0, feathers);
        inventory.setItem(1, new LuckyChestplate().toItemStack());
        inventory.setItem(2, sword(7));
        inventory.setLeggings(new AngelLeggings().toItemStack());
        assertTrue(CombatListener.settleDeathInventory(inventory, new ItemLiveDropEvent(0)));
        assertEquals(1, inventory.getItem(0).getAmount());
        assertEquals(9, lives(inventory.getItem(1)));
        assertEquals(7, lives(inventory.getItem(2)));
        assertEquals(100, lives(inventory.getLeggings()));
        var sanctuary = new ItemLiveDropEvent(0);
        sanctuary.setCancelled(true);
        assertTrue(CombatListener.settleDeathInventory(inventory, sanctuary));
        assertEquals(1, inventory.getItem(0).getAmount());
        assertEquals(9, lives(inventory.getItem(1)));
    }

    @Test public void staleCacheCannotUndoRepairsOrChargeACopyForAnotherSlot() {
        ItemStack original = sword(4);
        items.getIMythicItem(original);
        ItemStack repaired = original.clone();
        var extra = ItemUtil.getExtra(repaired);
        extra.putInt("live", 18);
        ItemUtil.setExtra(repaired, extra);
        inventory.setItem(0, repaired);
        inventory.setItem(1, original);
        inventory.setHelmet(new ItemStack(Material.IRON_HELMET));
        assertFalse(CombatListener.settleDeathInventory(inventory, new ItemLiveDropEvent(0)));
        assertEquals(17, lives(inventory.getItem(0)));
        assertEquals(3, lives(inventory.getItem(1)));
        assertEquals(Material.IRON_HELMET, inventory.getHelmet().getType());
    }
}

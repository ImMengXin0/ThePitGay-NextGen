package net.mizukilab.pit.item;

import cn.charlotte.pit.ThePit;
import cn.charlotte.pit.api.PitInternalHook;
import cn.charlotte.pit.data.PlayerProfile;
import cn.charlotte.pit.event.PitKillEvent;
import cn.charlotte.pit.data.sub.PlayerEnderChest;
import cn.charlotte.pit.data.sub.PlayerWarehouse;
import cn.charlotte.pit.data.sub.PlayerInv;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.Bootstrap;
import net.mizukilab.pit.command.PitCommands;
import net.mizukilab.pit.config.PitWorldConfig;
import net.mizukilab.pit.enchantment.EnchantmentFactor;
import net.mizukilab.pit.enchantment.UnknownEnchantment;
import net.mizukilab.pit.enchantment.param.item.WeaponOnly;
import net.mizukilab.pit.enchantment.rarity.EnchantmentRarity;
import net.mizukilab.pit.item.factory.ItemFactory;
import net.mizukilab.pit.impl.PitInternalImpl;
import net.mizukilab.pit.item.type.*;
import net.mizukilab.pit.item.type.mythic.*;
import net.mizukilab.pit.util.PublicUtil;
import net.mizukilab.pit.util.Utils;
import net.mizukilab.pit.util.inventory.InventoryUtil;
import net.mizukilab.pit.util.item.ItemBuilder;
import net.mizukilab.pit.util.item.ItemUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.craftbukkit.inventory.CraftInventoryCustom;
import org.bukkit.craftbukkit.inventory.CraftItemFactory;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.*;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.io.PrintStream;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Actual 1.8 item NBT, inventory click events, command handlers and disk serialization. */
public class ItemRepairRenameIntegrationTest {
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ThePit> pit;
    private MockedConstruction<PlayerWarehouse> warehouses;
    private MockedConstruction<PlayerEnderChest> enderChests;
    private PitInternalHook previousApi;
    private ThePit plugin;
    private ItemFactory factory;
    private Player player;
    private PlayerInventory inventory;
    private ItemStack[] contents;
    private ItemStack cursor;
    private InventoryView view;
    private final MythicRepairKit kit = new MythicRepairKit();

    @BeforeClass
    public static void registerVanillaItems() {
        PrintStream out = System.out, err = System.err;
        try (var attributes = mockConstruction(AttributeModifier.class)) { net.mizukilab.pit.PaperTestBootstrap.initialize(); }
        finally { System.setOut(out); System.setErr(err); }
    }

    @Before
    public void setUp() {
        warehouses = mockConstruction(PlayerWarehouse.class);
        enderChests = mockConstruction(PlayerEnderChest.class);
        bukkit = net.mizukilab.pit.PaperTestBootstrap.mockBukkit();
        bukkit.when(Bukkit::getItemFactory).thenReturn(CraftItemFactory.instance());
        bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
        bukkit.when(Bukkit::getServer).thenReturn(mock(Server.class, RETURNS_DEEP_STUBS));
        pit = mockStatic(ThePit.class);
        plugin = mock(ThePit.class);
        pit.when(ThePit::getInstance).thenReturn(plugin);
        when(plugin.getPitConfig()).thenReturn(mock(PitWorldConfig.class));
        when(plugin.getEnchantmentFactor()).thenReturn(new EnchantmentFactor());
        previousApi = ThePit.api;
        ThePit.api = mock(PitInternalHook.class);
        pit.when(ThePit::getApi).thenReturn(ThePit.api);
        when(ThePit.api.getWatermark()).thenReturn("test");
        freshFactory();
        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.hasPermission(anyString())).thenReturn(true);
        inventory = mock(PlayerInventory.class);
        when(inventory.getSize()).thenReturn(36);
        when(inventory.getHeldItemSlot()).thenReturn(2);
        when(player.getInventory()).thenReturn(inventory);
        contents = new ItemStack[40];
        when(inventory.getItem(anyInt())).thenAnswer(call -> contents[(int) call.getArgument(0)]);
        doAnswer(call -> { contents[(int) call.getArgument(0)] = call.getArgument(1); return null; })
                .when(inventory).setItem(anyInt(), nullable(ItemStack.class));
        when(player.getItemInHand()).thenAnswer(call -> contents[2]);
        when(inventory.getItemInMainHand()).thenAnswer(call -> contents[2]);
        doAnswer(call -> { contents[2] = call.getArgument(0); return null; })
                .when(inventory).setItemInMainHand(nullable(ItemStack.class));
        doAnswer(call -> { contents[2] = call.getArgument(0); return null; })
                .when(player).setItemInHand(nullable(ItemStack.class));
        when(player.getItemOnCursor()).thenAnswer(call -> cursor);
        doAnswer(call -> { cursor = call.getArgument(0); return null; })
                .when(player).setItemOnCursor(nullable(ItemStack.class));
        view = viewOf(new CraftInventoryCustom(player, InventoryType.CRAFTING));
        when(player.getOpenInventory()).thenAnswer(call -> view);
    }

    @After
    public void close() {
        ThePit.api = previousApi;
        pit.close();
        bukkit.close();
        enderChests.close();
        warehouses.close();
    }

    private void freshFactory() {
        factory = new ItemFactory();
        when(plugin.getItemFactory()).thenReturn(factory);
    }

    private InventoryView viewOf(Inventory top) {
        return new org.bukkit.craftbukkit.inventory.CraftAbstractInventoryView() {
            @Override public org.bukkit.inventory.MenuType getMenuType() { return null; }
            @Override public String getTitle() { return "Test"; }
            @Override public String getOriginalTitle() { return getTitle(); }
            @Override public void setTitle(String title) { }
            @Override public Inventory getTopInventory() { return top; }
            @Override public Inventory getBottomInventory() { return inventory; }
            @Override public HumanEntity getPlayer() { return player; }
            @Override public InventoryType getType() { return top.getType(); }
        };
    }

    private ItemStack weapon(IMythicItem type) {
        type.setUuid(UUID.randomUUID());
        type.setVersion(PublicUtil.itemVersion);
        type.setLive(7);
        type.setMaxLive(30);
        type.setColor(MythicColor.RED);
        // Include a real identity so these tests also exercise the UUID cache.
        return edit(type.toItemStack(), tag -> ItemUtil.setUUIDObj(tag.getCompoundOrEmpty("extra"), type.getUuid()));
    }

    @WeaponOnly
    public static class RegisteredSwordEnchant extends UnknownEnchantment {
        private final EnchantmentRarity rarity;
        public RegisteredSwordEnchant(String id, EnchantmentRarity rarity) {
            super(id);
            this.rarity = rarity;
        }
        @Override public EnchantmentRarity getRarity() { return rarity; }
    }

    private void defeatWithJewel() {
        try (var profiles = mockStatic(PlayerProfile.class)) {
            var profile = mock(PlayerProfile.class);
            when(profile.getFormattedName()).thenReturn("Tester");
            profiles.when(() -> PlayerProfile.getPlayerProfileByUuid(player.getUniqueId())).thenReturn(profile);
            when(player.getName()).thenReturn("Tester");
            when(plugin.getSoundFactory()).thenReturn(mock(net.mizukilab.pit.util.sound.SoundFactory.class));
            when(inventory.getItemInMainHand()).thenAnswer(call -> contents[2]);
            new JewelSword().onKill(new PitKillEvent(player, mock(Player.class), 0, 0));
        }
    }

    @Test public void jewelPromotionUsesRegisteredInstancesAndPreservesTheSwordsColor() {
        var factor = plugin.getEnchantmentFactor();
        factor.registerEnchantment(new RegisteredSwordEnchant("jewel_normal", EnchantmentRarity.NORMAL));
        factor.registerEnchantment(new RegisteredSwordEnchant("jewel_rare", EnchantmentRarity.RARE));
        var sword = new JewelSword();
        sword.setKilled(116);
        contents[2] = weapon(sword);
        defeatWithJewel();
        var promoted = new MythicSwordItem();
        promoted.loadFromItemStack(contents[2]);
        assertEquals("mythic_sword", ItemUtil.getInternalName(contents[2]));
        assertEquals(1, promoted.getTier());
        assertEquals(MythicColor.RED, promoted.getColor());
        assertEquals(sword.getUuid(), promoted.getUuid());
        assertEquals(1, promoted.getEnchantments().size());
        assertEquals(Integer.valueOf(3), promoted.getEnchantments().values().iterator().next());
    }

    @Test public void emptySwordPoolKeepsTheOriginalItemAndProgressForRetry() {
        var sword = new JewelSword();
        sword.setKilled(116);
        contents[2] = weapon(sword);
        var original = contents[2].clone();
        defeatWithJewel();
        assertEquals(original, contents[2]);
        verify(player).sendMessage(contains("附魔"));
    }

    @net.mizukilab.pit.enchantment.param.item.ArmorOnly
    public static class RegisteredArmorEnchant extends RegisteredSwordEnchant {
        RegisteredArmorEnchant(String id, EnchantmentRarity rarity) { super(id, rarity); }
    }

    @Test public void hiddenGemsTriggersOnThe117thKillAndResetsOnDeath() {
        var gems = new net.mizukilab.pit.enchantment.type.sewer_rare.HiddenGemsEnchant();
        var factor = plugin.getEnchantmentFactor();
        factor.registerEnchantment(new RegisteredArmorEnchant("armor_normal", EnchantmentRarity.NORMAL));
        factor.registerEnchantment(new RegisteredArmorEnchant("armor_rare", EnchantmentRarity.RARE));
        when(player.getName()).thenReturn("GemsTester");
        when(plugin.getSoundFactory()).thenReturn(mock(net.mizukilab.pit.util.sound.SoundFactory.class));
        var pants = new MythicLeggingsItem();
        pants.getEnchantments().put(gems, 1);
        when(inventory.getLeggings()).thenReturn(weapon(pants));
        var other = mock(Player.class);
        var coins = new com.google.common.util.concurrent.AtomicDouble();
        var exp = new com.google.common.util.concurrent.AtomicDouble();
        gems.handlePlayerKilled(1, player, other, coins, exp);
        gems.handlePlayerBeKilledByEntity(1, player, other, coins, exp);
        for (int i = 1; i <= 116; i++) gems.handlePlayerKilled(1, player, other, coins, exp);
        verify(inventory, never()).setLeggings(any());
        gems.handlePlayerKilled(1, player, other, coins, exp);
        var result = org.mockito.ArgumentCaptor.forClass(ItemStack.class);
        verify(inventory).setLeggings(result.capture());
        var restored = new MythicLeggingsItem();
        restored.loadFromItemStack(result.getValue());
        assertEquals(1, restored.getTier());
        assertEquals(1, restored.getEnchantments().size());
        assertEquals(3, restored.getEnchantments().values().iterator().nextInt());
        assertTrue(gems.getText(1, player).contains("0&7/"));
    }

    private ItemStack kits(int count) {
        ItemStack result = MythicRepairKit.toItemStack0();
        result.setAmount(count);
        return result;
    }

    private InventoryClickEvent click(int slot, ClickType type) {
        int raw = view.getType() == InventoryType.CRAFTING ? (slot < 9 ? slot + 36 : slot)
                : view.getTopInventory().getSize() + (slot < 9 ? slot + 27 : slot - 9);
        InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER,
                raw, type, InventoryAction.SWAP_WITH_CURSOR);
        assertEquals(slot, event.getSlot());
        return event;
    }

    private static ItemStack edit(ItemStack original, Consumer<CompoundTag> action) {
        var nms = CraftItemStack.asNMSCopy(original);
        var custom = cn.mythicland.framework.bukkit.item.PaperItemData.custom(nms);
        action.accept(custom);
        cn.mythicland.framework.bukkit.item.PaperItemData.custom(nms, custom);
        return CraftItemStack.asBukkitCopy(nms);
    }

    private static void assertLife(ItemStack stack, int life) {
        assertEquals(life, ItemUtil.getExtra(stack).getIntOr("live", 0));
    }

    @Test
    public void heldSwordAndBowRepairToFullLife() {
        for (IMythicItem type : List.of(new MythicSwordItem(), new MythicBowItem())) {
            contents[2] = weapon(type);
            contents[12] = kits(1);
            InventoryClickEvent event = click(12, ClickType.RIGHT);
            kit.onInventoryClick(event);
            assertTrue(event.isCancelled());
            assertLife(contents[2], 30);
            assertTrue(contents[12] == null || contents[12].getType() == Material.AIR);
        }
    }

    @Test
    public void cursorKitRepairsClickedWeaponAndConsumesOnlyOne() {
        cursor = kits(3);
        contents[12] = weapon(new MythicSwordItem());
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertLife(contents[12], 30);
        assertEquals(2, cursor.getAmount());
    }

    @Test
    public void cursorWeaponRepairsWithoutTouchingHeldWeapon() {
        cursor = weapon(new MythicBowItem());
        contents[2] = weapon(new MythicSwordItem());
        contents[12] = kits(2);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertLife(cursor, 30);
        assertLife(contents[2], 7);
        assertEquals(1, contents[12].getAmount());
    }

    @Test
    public void stackedKitsConsumeOneAndRepeatClickOnFullWeaponConsumesNone() {
        contents[2] = weapon(new MythicSwordItem());
        contents[12] = kits(5);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertEquals(4, contents[12].getAmount());
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertEquals(4, contents[12].getAmount());
    }

    @Test
    public void repairPreservesAllExtraAndRootTagsAndOtherLore() {
        ItemStack original = edit(weapon(new MythicSwordItem()), tag -> {
            tag.putString("extension-root", "preserve");
            CompoundTag extra = tag.getCompoundOrEmpty("extra");
            extra.putString("extension-data", "preserve");
            extra.putString("customName", "§b测试武器");
            extra.putBoolean("forceCanTrade", false);
            ListTag ench = new ListTag();
            ench.add(StringTag.valueOf("extension_enchant_not_registered:3"));
            extra.put("ench", ench);
        });
        var meta = original.getItemMeta();
        meta.setDisplayName("§b测试武器");
        meta.setLore(List.of("§7生命: §c7§7/30§a ♦§6 ᥀", "§d扩展插件的描述"));
        original.setItemMeta(meta);
        contents[2] = original;
        contents[12] = kits(1);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        CompoundTag expected = (CompoundTag) cn.mythicland.framework.bukkit.item.PaperItemData.custom(Utils.toNMStackQuick(original)).copy();
        CompoundTag actual = (CompoundTag) cn.mythicland.framework.bukkit.item.PaperItemData.custom(Utils.toNMStackQuick(contents[2])).copy();
        actual.getCompoundOrEmpty("extra").putInt("live", 7);
        assertEquals(original.getItemMeta().getDisplayName(), contents[2].getItemMeta().getDisplayName());
        assertEquals(expected, actual);
        assertEquals(List.of("§7生命: §a30§7/30§a ♦§6 ᥀", "§d扩展插件的描述"),
                contents[2].getItemMeta().getLore());
        assertLife(original, 7);
    }

    @Test
    public void numericLegacyLifeTagsAreAccepted() {
        contents[2] = edit(weapon(new MythicSwordItem()), tag -> {
            tag.getCompoundOrEmpty("extra").putShort("maxLive", (short) 30);
            tag.getCompoundOrEmpty("extra").putByte("live", (byte) 7);
        });
        contents[12] = kits(1);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertLife(contents[2], 30);
    }

    @Test
    public void cancelledClicksAndMenusCannotConsumeOrRepair() {
        contents[2] = weapon(new MythicSwordItem());
        contents[12] = kits(2);
        InventoryClickEvent cancelled = click(12, ClickType.RIGHT);
        cancelled.setCancelled(true);
        kit.onInventoryClick(cancelled);
        assertLife(contents[2], 7);
        assertEquals(2, contents[12].getAmount());
        view = viewOf(new CraftInventoryCustom(player, 27, "交易"));
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertLife(contents[2], 7);
        assertEquals(2, contents[12].getAmount());
    }

    @Test
    public void leftShiftNumberDropAndDoubleClicksDoNotRepair() {
        contents[2] = weapon(new MythicSwordItem());
        contents[12] = kits(2);
        for (ClickType type : List.of(ClickType.LEFT, ClickType.SHIFT_RIGHT, ClickType.SHIFT_LEFT,
                ClickType.NUMBER_KEY, ClickType.DROP, ClickType.CONTROL_DROP, ClickType.DOUBLE_CLICK)) {
            kit.onInventoryClick(click(12, type));
            assertLife(contents[2], 7);
            assertEquals(2, contents[12].getAmount());
        }
    }

    @Test
    public void invalidFullAndStackedWeaponsDoNotConsumeKits() {
        ItemStack base = weapon(new MythicSwordItem());
        ItemStack stacked = base.clone();
        stacked.setAmount(2);
        for (ItemStack invalid : List.of(new ItemStack(Material.GOLDEN_SWORD), weapon(new LuckyChestplate()),
                new ItemBuilder(base.clone()).maxLive(0).build(),
                new ItemBuilder(base.clone()).live(30).build(), stacked)) {
            freshFactory();
            contents[2] = invalid;
            contents[12] = kits(2);
            kit.onInventoryClick(click(12, ClickType.RIGHT));
            assertEquals(2, contents[12].getAmount());
            assertEquals(invalid, contents[2]);
        }
    }

    @Test
    public void repairReadsActualNbtAndInvalidatesOldCache() {
        contents[2] = weapon(new MythicSwordItem());
        IMythicItem cached = factory.getIMythicItem(contents[2]);
        cached.setLive(29);
        contents[12] = kits(1);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertEquals(30, factory.getIMythicItem(contents[2]).getLive());
        assertNotSame(cached, factory.getIMythicItem(contents[2]));
    }

    @Test
    public void allMythicNamesSurviveSerializationAndFreshFactory() {
        PitCommands commands = new PitCommands();
        for (IMythicItem type : List.of(new MythicSwordItem(), new MythicBowItem(), new MythicLeggingsItem(),
                new AngelChestplate(), new AngelHelmet(), new AngelLeggings(), new AngelBoots(),
                new ArmageddonBoots(), new GoldenHelmet(), new LuckyChestplate(), new JewelSword(), new MagicFishingRod())) {
            contents[2] = weapon(type);
            assertEquals("§a已重命名", commands.rename(player, "&b重启后保留"));
            assertEquals(type.getInternalName(), "§b重启后保留", contents[2].getItemMeta().getDisplayName());
            contents[2] = InventoryUtil.deserializeItemStack(InventoryUtil.serializeItemStack(contents[2]));
            freshFactory(); // There is no surviving Java object after a restart.
            IMythicItem loaded = factory.getIMythicItem(contents[2]);
            assertEquals(type.getInternalName(), "§b重启后保留", loaded.getCustomName());
            contents[2] = loaded.toItemStack();
            assertEquals(type.getInternalName(), "§b重启后保留", contents[2].getItemMeta().getDisplayName());
            assertEquals("§b重启后保留", ItemUtil.getItemStringData(contents[2], "customName"));
            assertEquals(0, Utils.getMythicItem0(contents[2]).getForceCanTrade());
            assertEquals("§a成功取消重命名!", commands.unRename(player));
            freshFactory();
            assertNull(factory.getIMythicItem(contents[2]).getCustomName());
            assertEquals(-1, factory.getIMythicItem(contents[2]).getForceCanTrade());
        }
    }

    @Test
    public void renameAndUnrenamePreserveExtensionDataAndClearStaleCache() {
        contents[2] = new ItemBuilder(weapon(new MythicSwordItem())).changeNbt("extension-data", "keep").build();
        ItemStack original = contents[2];
        String originalNbt = cn.mythicland.framework.bukkit.item.PaperItemData.custom(Utils.toNMStackQuick(original)).toString();
        PitCommands commands = new PitCommands();
        assertEquals("§a已重命名", commands.rename(player, "&b新名字"));
        assertEquals(originalNbt, cn.mythicland.framework.bukkit.item.PaperItemData.custom(Utils.toNMStackQuick(original)).toString());
        assertEquals("keep", ItemUtil.getItemStringData(contents[2], "extension-data"));
        ItemStack renamed = contents[2];
        assertEquals("§a成功取消重命名!", commands.unRename(player));
        assertEquals("§b新名字", ItemUtil.getItemStringData(renamed, "customName"));
        assertEquals("keep", ItemUtil.getItemStringData(contents[2], "extension-data"));
        assertNull(ItemUtil.getItemStringData(contents[2], "customName"));
        freshFactory();
        assertNull(factory.getIMythicItem(contents[2]).getCustomName());
        assertNotEquals("§b新名字", factory.getIMythicItem(contents[2]).toItemStack().getItemMeta().getDisplayName());
    }

    @Test
    public void loadingUnrenamedNbtClearsNamesAndTradeFlagsOnReusedObjects() {
        for (IMythicItem type : List.of(new MythicSwordItem(), new AngelChestplate(), new ArmageddonBoots(),
                new GoldenHelmet(), new LuckyChestplate())) {
            ItemStack plain = weapon(type);
            type.setCustomName("旧名称");
            type.setForceCanTrade(0);
            type.loadFromItemStack(plain);
            assertNull(type.getInternalName(), type.getCustomName());
            assertEquals(type.getInternalName(), -1, type.getForceCanTrade());
        }
    }

    @Test
    public void fullSavedBackpackAndArmorKeepNamesWhenReformattedAfterRestart() throws Exception {
        when(ThePit.api.reformatPitItem(nullable(ItemStack.class)))
                .thenAnswer(call -> PitInternalImpl.INSTANCE.reformatPitItem(call.getArgument(0)));
        ItemStack[] storage = new ItemStack[36], armor = new ItemStack[4];
        List<IMythicItem> types = List.of(new MythicSwordItem(), new MythicBowItem(), new MythicLeggingsItem(),
                new AngelBoots(), new AngelLeggings(), new AngelChestplate(), new AngelHelmet());
        for (int i = 0; i < types.size(); i++) {
            contents[2] = weapon(types.get(i));
            assertEquals("§a已重命名", new PitCommands().rename(player, "&b测试 §c名字 " + i));
            if (i < 3) storage[i] = contents[2];
            else armor[i - 3] = contents[2];
        }
        ObjectMapper mapper = new ObjectMapper();
        String saved = mapper.writeValueAsString(new PlayerInv(storage, armor));
        freshFactory();
        PlayerInv restored = mapper.readValue(saved, PlayerInv.class);
        assertNotNull(restored);
        for (int i = 0; i < types.size(); i++) {
            ItemStack stack = i < 3 ? restored.getContents()[i] : restored.getArmorContents()[i - 3];
            assertNotNull(types.get(i).getInternalName(), stack);
            assertEquals("§b测试 §c名字 " + i, stack.getItemMeta().getDisplayName());
            assertEquals("§b测试 §c名字 " + i, Utils.getMythicItem0(stack).getCustomName());
        }
    }

    @Test
    public void storedCustomNamesRestoreStaleDisplayNamesAfterReload() {
        for (IMythicItem type : List.of(new MythicSwordItem(), new MythicBowItem(), new AngelBoots(),
                new ArmageddonBoots(), new GoldenHelmet(), new LuckyChestplate())) {
            ItemStack legacy = new ItemBuilder(weapon(type)).name(type.getItemDisplayName())
                    .customName("§d旧版本名字").forceCanTrade(false).build();
            IMythicItem reloaded = Utils.getMythicItem0(legacy);
            assertEquals(type.getInternalName(), "§d旧版本名字", reloaded.getCustomName());
            ItemStack rewritten = reloaded.toItemStack();
            assertEquals("§d旧版本名字", ItemUtil.getItemStringData(rewritten, "customName"));
            assertEquals("§d旧版本名字", rewritten.getItemMeta().getDisplayName());
        }
    }

    @Test
    public void repairingRenamedWeaponKeepsNameAfterDiskRoundTrip() {
        contents[2] = weapon(new MythicBowItem());
        assertEquals("§a已重命名", new PitCommands().rename(player, "&d修复后保留"));
        contents[12] = kits(1);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        freshFactory();
        ItemStack saved = InventoryUtil.deserializeItemStack(InventoryUtil.serializeItemStack(contents[2]));
        ItemStack rebuilt = factory.getIMythicItem(saved).toItemStack();
        assertLife(rebuilt, 30);
        assertEquals("§d修复后保留", rebuilt.getItemMeta().getDisplayName());
    }

    @Test
    public void invalidNamesAndUnauthorizedColorsDoNotModifyItem() {
        contents[2] = weapon(new MythicSwordItem());
        ItemStack original = contents[2].clone();
        PitCommands commands = new PitCommands();
        assertEquals("§c不可以这样哦!", commands.rename(player, "&a  "));
        when(player.hasPermission("pit.rename-color")).thenReturn(false);
        for (String name : List.of("&b彩色", "§b彩色", "   ")) {
            assertTrue(commands.rename(player, name).startsWith("§c"));
            assertEquals(original, contents[2]);
        }
        assertEquals("§a已重命名", commands.rename(player, "普通名字"));
        freshFactory();
        assertEquals("普通名字", factory.getIMythicItem(contents[2]).getCustomName());
    }

    @Test
    public void nonKitCursorCannotAccidentallyRepairHeldWeapon() {
        cursor = new ItemStack(Material.STONE);
        contents[2] = weapon(new MythicSwordItem());
        contents[12] = kits(3);
        kit.onInventoryClick(click(12, ClickType.RIGHT));
        assertLife(contents[2], 7);
        assertEquals(3, contents[12].getAmount());
        assertEquals(Material.STONE, cursor.getType());
    }
}

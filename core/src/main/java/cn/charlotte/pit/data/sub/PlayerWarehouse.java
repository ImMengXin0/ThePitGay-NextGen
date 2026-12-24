 package cn.charlotte.pit.data.sub;

import cn.charlotte.pit.data.deserializer.WarehouseDeserializer;
import cn.charlotte.pit.data.serializer.WarehouseSerializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import net.mizukilab.pit.util.inventory.InventoryUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 玩家仓库数据类
 * @Author: Araykal
 * @Date: 2025/6/21
 */
@JsonSerialize(using = WarehouseSerializer.class)
@JsonDeserialize(using = WarehouseDeserializer.class)
public class PlayerWarehouse {
    private static final NamespacedKey PLACEHOLDER = new NamespacedKey("thepitultimate", "warehouse_placeholder");

    public static final class WarehouseHolder implements InventoryHolder {
        private final PlayerWarehouse owner;
        private final int id;
        WarehouseHolder(PlayerWarehouse owner, int id) { this.owner = owner; this.id = id; }
        public PlayerWarehouse getOwner() { return owner; }
        @Override public Inventory getInventory() { return owner.getWarehouse(id); }
    }

    private Map<Integer, Inventory> warehouses;
    private Map<Integer, Inventory> snapshot;
    public PlayerWarehouse() {
        warehouses = new HashMap<>();
        for (int i = 1; i <= 10; i++) {
            Inventory inv = Bukkit.createInventory(new WarehouseHolder(this, i), 45, "寄存箱 #" + i);
            // 用黑色玻璃板填充所有空格子
            fillEmptySlots(inv);
            warehouses.put(i, inv);
        }
    }
    public void snapshot(){
        snapshot = new HashMap<>();
        warehouses.forEach((key, value) -> {
            Inventory inventory = Bukkit.createInventory(null, value.getSize(), "寄存箱 #" + key);
            inventory.setContents(cloneContents(value));
            snapshot.put(key, inventory);
        });
    }
    public void rollback(){
        Map<Integer,Inventory> snapshot0 = this.snapshot;
        if(snapshot0 != null){;
            snapshot0.forEach((i,a) -> {
                warehouses.get(i).setContents(cloneContents(a));
            });
        }
    }
    public void unsnapshot(){
        this.snapshot = null;
    }

    public static PlayerWarehouse deserialization(String string) {
        PlayerWarehouse warehouse = new PlayerWarehouse();

        if (string != null && !string.isEmpty()) {
            String[] warehouseData = string.split("\\|");
            for (int i = 0; i < warehouseData.length; i++) {
                if (warehouseData[i].isEmpty()) continue;
                ItemStack[] items = InventoryUtil.stringToItems(warehouseData[i]);
                if (items == null) continue;
                Inventory inv = warehouse.warehouses.get(i + 1);
                int capacity = inv == null ? 0 : inv.getSize();
                // Older saves may pad a page with empty slots. Never truncate actual items.
                for (int slot = capacity; slot < items.length; slot++) {
                    if (items[slot] != null && !isBarrierPlaceholder(items[slot])) {
                        throw new IllegalArgumentException("Warehouse item outside capacity: page " + (i + 1) + ", slot " + slot);
                    }
                }
                if (inv != null) {
                    inv.setContents(java.util.Arrays.copyOf(items, capacity));
                    warehouse.fillEmptySlots(inv);
                }
            }
        }

        return warehouse;
    }

    public Inventory getWarehouse(int warehouseId) {
        if (warehouseId < 1 || warehouseId > 10) {
            throw new IndexOutOfBoundsException("The warehouse index should be from 1 to 10");
        }
        return warehouses.get(warehouseId);
    }
    public String serialize() {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 10; i++) {
            Inventory inv = warehouses.get(i);
            // 过滤掉屏障方块，只保存真实物品
            ItemStack[] contents = inv.getContents();
            ItemStack[] realItems = new ItemStack[contents.length];
            for (int j = 0; j < contents.length; j++) {
                ItemStack item = contents[j];
                if (item != null && !item.getType().isAir() && !isBarrierPlaceholder(item)) {
                    realItems[j] = item;
                }
            }
            String warehouseData = InventoryUtil.itemsToString(realItems);
            sb.append(warehouseData);
            if (i < 10) {
                sb.append("|");
            }
        }
        return sb.toString();
    }

    public int getItemCount(int warehouseId) {
        Inventory inv = getWarehouse(warehouseId);
        int count = 0;
        for (ItemStack item : inv.getContents()) {
            if (item != null && !item.getType().isAir() && !isBarrierPlaceholder(item)) {
                count++;
            }
        }
        return count;
    }

    public boolean isEmpty(int warehouseId) {
        return getItemCount(warehouseId) == 0;
    }

    public static ItemStack createBarrierPlaceholder() {
        ItemStack glass = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.setDisplayName("§7储存格");
        meta.getPersistentDataContainer().set(PLACEHOLDER, PersistentDataType.BYTE, (byte) 1);
        glass.setItemMeta(meta);
        return glass;
    }

    private void fillEmptySlots(Inventory inventory) {
        ItemStack barrier = createBarrierPlaceholder();
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (item == null || item.getType().isAir() || isBarrierPlaceholder(item)) {
                inventory.setItem(i, barrier.clone());
            }
        }
    }
    public static boolean isBarrierPlaceholder(ItemStack item) {
        if (item == null || (item.getType() != Material.WHITE_STAINED_GLASS_PANE
                && item.getType() != Material.BLACK_STAINED_GLASS_PANE)) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta != null && (meta.getPersistentDataContainer().has(PLACEHOLDER, PersistentDataType.BYTE)
                || "§7储存格".equals(meta.getDisplayName()) && !meta.hasLore() && !meta.hasEnchants()
                && meta.getPersistentDataContainer().isEmpty());
    }

    private static ItemStack[] cloneContents(Inventory inventory) {
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) if (contents[i] != null) contents[i] = contents[i].clone();
        return contents;
    }

    public Map<Integer, Inventory> getWarehouses() {
        return warehouses;
    }

    public void setWarehouses(Map<Integer, Inventory> warehouses) {
        this.warehouses = warehouses;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlayerWarehouse)) return false;
        PlayerWarehouse that = (PlayerWarehouse) o;
        return Objects.equals(warehouses, that.warehouses);
    }

    @Override
    public int hashCode() {
        return Objects.hash(warehouses);
    }

    @Override
    public String toString() {
        return "PlayerWarehouse{warehouses=" + warehouses + "}";
    }
}

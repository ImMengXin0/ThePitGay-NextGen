package net.mizukilab.pit.listener;
import cn.charlotte.pit.data.sub.PlayerEnderChest;
import net.mizukilab.pit.util.item.ItemUtil;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.Material;
import org.junit.Test;
import org.mockito.MockedStatic;
import java.util.Set;
import static org.mockito.Mockito.*;

public class EnderChestSafetyTest {
    private Inventory chestInventory() {
        Inventory inventory = mock(Inventory.class);
        var chest = mock(PlayerEnderChest.class);
        when(inventory.getHolder(false)).thenReturn(chest);
        when(chest.getInventory()).thenReturn(inventory);
        when(inventory.getSize()).thenReturn(54);
        return inventory;
    }

    @Test public void sameTitleDoesNotClaimOtherPluginsInventories() throws Exception {
        var view = mock(InventoryView.class);
        var inventory = mock(Inventory.class);
        when(view.getTopInventory()).thenReturn(inventory);
        when(view.getTitle()).thenReturn("末影箱");
        when(inventory.getSize()).thenReturn(54);
        var click = mock(InventoryClickEvent.class);
        when(click.getView()).thenReturn(view);
        when(click.getClick()).thenReturn(ClickType.NUMBER_KEY);
        new EnderChestListener().onInvClick(click);
        verify(click, never()).setCancelled(true);
        var drag = mock(InventoryDragEvent.class);
        when(drag.getView()).thenReturn(view);
        when(drag.getRawSlots()).thenReturn(Set.of(0));
        when(drag.getOldCursor()).thenReturn(new ItemStack(Material.PAPER));
        dispatch(drag);
        verify(drag, never()).setCancelled(true);
    }

    @Test public void offhandFollowupDoesNotCloseTheChestOpenedByTheMainHand() {
        var event = mock(PlayerInteractEvent.class);
        var player = mock(Player.class);
        var block = mock(Block.class);
        var view = mock(InventoryView.class);
        when(player.getOpenInventory()).thenReturn(view);
        when(view.getTitle()).thenReturn("末影箱");
        when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        when(event.getHand()).thenReturn(EquipmentSlot.OFF_HAND);
        when(event.getPlayer()).thenReturn(player);
        when(event.getClickedBlock()).thenReturn(block);
        when(block.getType()).thenReturn(Material.ENDER_CHEST);
        var listener = new EnderChestListener();
        listener.onInteract(event);
        verify(event).setCancelled(true);
        verify(player, never()).closeInventory();
        clearInvocations(event);
        when(block.getType()).thenReturn(Material.STONE);
        when(event.getHand()).thenReturn(EquipmentSlot.HAND);
        listener.onInteract(event);
        verify(player, never()).closeInventory();
        verify(event, never()).setCancelled(true);
    }
    // Dispatch through Bukkit annotation discovery, allowing the pre-fix listener with no drag handler.
    private void dispatch(InventoryDragEvent event) throws Exception {
        EnderChestListener listener=new EnderChestListener();
        for(var method:EnderChestListener.class.getDeclaredMethods())
            if(method.isAnnotationPresent(org.bukkit.event.EventHandler.class) && method.getParameterCount()==1
                    && method.getParameterTypes()[0]==InventoryDragEvent.class)method.invoke(listener,event);
    }
    @Test public void forbiddenCursorAndLockedSlotsCannotBeBypassedUsingDrag() throws Exception {
        try(MockedStatic<ItemUtil> items=mockStatic(ItemUtil.class)) {
            Inventory inventory = chestInventory();
            InventoryView view=mock(InventoryView.class); when(view.getTopInventory()).thenReturn(inventory); when(view.getTitle()).thenReturn("末影箱");
            InventoryDragEvent drag=mock(InventoryDragEvent.class); when(drag.getView()).thenReturn(view); when(drag.getInventory()).thenReturn(inventory);
            when(drag.getRawSlots()).thenReturn(Set.of(1)); ItemStack cursor=mock(ItemStack.class); when(cursor.getType()).thenReturn(Material.PAPER);
            when(drag.getOldCursor()).thenReturn(cursor); dispatch(drag); verify(drag).setCancelled(true);
            items.when(() -> ItemUtil.canSaveEnderChest(cursor)).thenReturn(true); clearInvocations(drag);
            ItemStack locked=mock(ItemStack.class); when(inventory.getItem(1)).thenReturn(locked);
            items.when(() -> ItemUtil.getInternalName(locked)).thenReturn("not_unlock_slot");
            dispatch(drag); verify(drag).setCancelled(true);
            when(inventory.getItem(1)).thenReturn(null); clearInvocations(drag); dispatch(drag); verify(drag,never()).setCancelled(true);
            when(drag.getRawSlots()).thenReturn(Set.of(55)); items.when(() -> ItemUtil.canSaveEnderChest(cursor)).thenReturn(false);
            dispatch(drag); verify(drag,never()).setCancelled(true);
        }
    }
    @Test public void outsideClickWithNullCursorDoesNotThrow() {
        InventoryClickEvent click=mock(InventoryClickEvent.class); Inventory inventory = chestInventory();
        InventoryView view=mock(InventoryView.class); when(click.getView()).thenReturn(view); when(view.getTitle()).thenReturn("末影箱");
        when(click.getInventory()).thenReturn(inventory);
        when(view.getTopInventory()).thenReturn(inventory);
        when(click.getClick()).thenReturn(ClickType.LEFT); when(click.getAction()).thenReturn(InventoryAction.NOTHING);
        new EnderChestListener().onInvClick(click);
    }
}

package net.mizukilab.pit.util.chat;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.key.Key;
import net.mizukilab.pit.PaperTestBootstrap;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.Test;
import static org.junit.Assert.*;

public class ItemShowcaseTest {
    @Test public void hoverContainsRealSwordNameLoreAndVanillaEnchantment() {
        PaperTestBootstrap.initialize();
        var item = new ItemStack(Material.GOLDEN_SWORD);
        item.editMeta(m -> { m.displayName(Component.text("不朽的 神话之剑")); m.lore(List.of(Component.text("狂暴连击 III"))); });
        item.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, 3);
        var hover = ItemShowcase.message("玩家", item).hoverEvent();
        assertEquals(HoverEvent.Action.SHOW_ITEM, hover.action());
        var payload = (HoverEvent.ShowItem) hover.value();
        assertEquals(item.asHoverEvent().value(), payload);
        for (String key : List.of("custom_name", "lore", "enchantments")) assertTrue(key, payload.dataComponents().containsKey(Key.key("minecraft", key)));
    }
}

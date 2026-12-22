package net.mizukilab.pit.util.chat;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.key.Key;
import net.mizukilab.pit.PaperTestBootstrap;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.Test;
import static org.junit.Assert.*;

public class ItemShowcaseTest {
    @Test public void allItemAnnouncementsPreserveSwordNameLoreAndVanillaEnchantment() {
        PaperTestBootstrap.initialize();
        var item = new ItemStack(Material.GOLDEN_SWORD);
        item.editMeta(m -> { m.displayName(Component.text("不朽的 神话之剑")); m.lore(List.of(Component.text("狂暴连击 III"))); });
        item.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.SHARPNESS, 3);
        assertPreview(item, ItemShowcase.message("玩家", item), "物品展示! 玩家 正在展示物品: ");
        assertPreview(item, ItemShowcase.mythicWell("玩家", item), "稀有附魔! 玩家 在神话之井中获得了稀有物品: ");
        assertPreview(item, ItemShowcase.hiddenJewel("玩家", item), "稀有附魔! 玩家 通过 隐藏的宝石 附魔晋升出物品: ");
    }

    private static void assertPreview(ItemStack item, Component message, String prefix) {
        assertEquals(prefix + "不朽的 神话之剑 [查看]", PlainTextComponentSerializer.plainText().serialize(message));
        var hover = message.hoverEvent();
        assertNotNull(hover);
        assertEquals(HoverEvent.Action.SHOW_ITEM, hover.action());
        var payload = (HoverEvent.ShowItem) hover.value();
        assertEquals(item.asHoverEvent().value(), payload);
        for (String key : List.of("custom_name", "lore", "enchantments")) assertTrue(key, payload.dataComponents().containsKey(Key.key("minecraft", key)));
    }
}

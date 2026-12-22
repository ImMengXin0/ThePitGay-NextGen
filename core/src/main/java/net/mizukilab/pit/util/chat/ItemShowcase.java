package net.mizukilab.pit.util.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.inventory.ItemStack;

public final class ItemShowcase {
    private ItemShowcase() { }

    public static Component message(String sender, ItemStack item) {
        return withItem("&a&l物品展示! &7" + sender + " &7正在展示物品: &f", item);
    }

    public static Component mythicWell(String sender, ItemStack item) {
        return withItem("&d&l稀有附魔! &7" + sender + " &7在神话之井中获得了稀有物品: ", item);
    }

    public static Component hiddenJewel(String sender, ItemStack item) {
        return withItem("&d&l稀有附魔! &7" + sender + " &7通过 &9隐藏的宝石 &7附魔晋升出物品: ", item);
    }

    private static Component withItem(String prefix, ItemStack item) {
        // Keep Paper's item components intact through delivery, including lore and custom data.
        return LegacyComponentSerializer.legacySection().deserialize(CC.translate(prefix))
                .append(item.effectiveName())
                .append(Component.text(" [查看]", NamedTextColor.YELLOW))
                .hoverEvent(item.asHoverEvent());
    }
}

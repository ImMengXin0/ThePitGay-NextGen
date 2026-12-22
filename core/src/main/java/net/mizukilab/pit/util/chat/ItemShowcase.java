package net.mizukilab.pit.util.chat;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.inventory.ItemStack;

public final class ItemShowcase {
    private ItemShowcase() { }
    public static Component message(String sender, ItemStack item) {
        return LegacyComponentSerializer.legacySection().deserialize(CC.translate("&a&l物品展示! &7" + sender + " &7正在展示物品: &f"))
                .append(item.effectiveName()).append(Component.text(" [查看]", NamedTextColor.YELLOW)).hoverEvent(item.asHoverEvent());
    }
}

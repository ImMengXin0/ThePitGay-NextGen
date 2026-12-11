package cn.mythicland.framework.bukkit.message;

import org.bukkit.entity.Player;

public final class BukkitTitleSender {
    public void send(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if (player == null) return;
        player.sendTitle(title == null ? null : CC.translate(title),
                subtitle == null ? null : CC.translate(subtitle), fadeIn, stay, fadeOut);
    }
}

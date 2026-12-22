package net.mizukilab.pit.util.nametag;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.entity.Player;

@Getter
@Setter
public class BufferedNametag {

    private String groupName, prefix, suffix;
    private boolean friendlyInvis;
    private Player player;
    @Setter(AccessLevel.NONE)
    private NamedTextColor nameColor;

    public BufferedNametag(String groupName, String prefix, String suffix, boolean friendlyInvis, Player player) {
        this.groupName = groupName;
        setPrefix(prefix);
        this.suffix = suffix;
        this.friendlyInvis = friendlyInvis;
        this.player = player;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
        if (prefix == null || prefix.indexOf('§') < 0) {
            nameColor = null;
            return;
        }
        // Sample the style of the first name character, including a colour code after the last visible bracket.
        var parts = TextComponent.fromLegacyText(prefix + "X");
        var color = parts[parts.length - 1].getColor().getColor();
        nameColor = NamedTextColor.nearestTo(TextColor.color(color.getRGB()));
    }
}

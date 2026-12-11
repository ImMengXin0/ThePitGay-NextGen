package net.mizukilab.pit.util.chat;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import java.util.regex.Pattern;

/** Expand display templates with the subject player. Never pass commands or chat input here. */
public final class DisplayText {
    private static final Pattern VARIABLE = Pattern.compile("%[A-Za-z0-9.-]+_[^%\\r\\n]*%");
    private DisplayText() { }

    public static String expand(Player subject, String template) {
        if (template == null) return "";
        if (subject == null || template.indexOf('%') < 0 || !VARIABLE.matcher(template).find()
                || !Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) return template;
        return PlaceholderAPI.setPlaceholders(subject, template);
    }

    public static String render(Player subject, String template) {
        return CC.translate(expand(subject, template));
    }
}

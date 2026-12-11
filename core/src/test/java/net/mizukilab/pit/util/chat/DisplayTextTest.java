package net.mizukilab.pit.util.chat;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class DisplayTextTest {
    @Test public void endpointsFormatsAndLiteralTextSurviveRendering() {
        String style = "&l<gradient:#fe5555:#5555fe>天地人</gradient> &7Fish & Chips";
        String text = CC.translate(style);
        assertEquals("天地人 Fish & Chips", CC.stripColor(text));
        assertTrue(text.contains("§x"));
        assertTrue(text.contains("§l"));
        assertEquals(CC.translate("<#fe5555>A").replace("§r", ""), CC.translate("&#fe5555A"));
        assertEquals(CC.translate("&#fe5555A"), CC.translate("§x§f§e§5§5§5§5A"));
        assertTrue(text.contains("§x§5§5§5§5§f§e"));
        assertEquals("A & B", CC.translate("A & B"));
        assertTrue(CC.translate("<click:run_command:'/a'>plain</click>").contains("<click:"));
    }
    @Test public void resolvesBackendResponseBeforeRenderingAndKeepsChatInputLiteral() {
        Player sender = mock(Player.class);
        try (var b = mockStatic(Bukkit.class); var papi = mockStatic(PlaceholderAPI.class)) {
            var plugins = mock(org.bukkit.plugin.PluginManager.class);
            b.when(Bukkit::getPluginManager).thenReturn(plugins);
            when(plugins.isPluginEnabled("PlaceholderAPI")).thenReturn(true);
            papi.when(() -> PlaceholderAPI.setPlaceholders(eq(sender), anyString())).thenAnswer(call ->
                    ((String)call.getArgument(1)).replace("%nick_name%", "<gradient:#fe5555:#5555fe>昔涟</gradient>")
                            .replace("%mistralprofile_prefix%", "&b100% "));
            String body = "<&a>😀%nick_name%";
            var result = ConfigChatFormat.render(sender, "%mistralprofile_prefix%%nick_name%: <gradient:#fe5555:#5555fe>%2$s</gradient> 50%%", body);
            assertEquals("100% 昔涟: " + body + " 50%", CC.stripColor(String.format(result.format(), "real", result.message())));
            assertNotEquals(body, result.message());
            var escaped = ConfigChatFormat.render(sender, "%%nick_name%% %nick_name%: %2$s", "text");
            assertEquals("%nick_name% 昔涟: text", CC.stripColor(String.format(escaped.format(), "real", escaped.message())));
            when(sender.getDisplayName()).thenReturn("A%B");
            var named = ConfigChatFormat.render(sender, "<gradient:#fe5555:#5555fe>%s</gradient>: %s", "body");
            assertEquals("A%B: body", CC.stripColor(String.format(named.format(), "unused", named.message())));
            when(plugins.isPluginEnabled("PlaceholderAPI")).thenReturn(false);
            var missing = ConfigChatFormat.render(sender, "%nick_name% %1$s: %2$s 100%", "body");
            assertEquals("%nick_name% Alex: body 100%", String.format(missing.format(), "Alex", missing.message()));
        }
    }
}

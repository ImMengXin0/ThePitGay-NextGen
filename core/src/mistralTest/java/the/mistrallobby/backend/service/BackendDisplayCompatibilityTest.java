package the.mistrallobby.backend.service;

import java.util.UUID;
import me.clip.placeholderapi.PlaceholderAPIPlugin;
import me.clip.placeholderapi.expansion.manager.LocalExpansionManager;
import net.mizukilab.pit.PaperTestBootstrap;
import net.mizukilab.pit.util.chat.CC;
import net.mizukilab.pit.util.chat.DisplayText;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.Test;
import the.mistrallobby.backend.config.BackendConfig;
import the.mistrallobby.backend.hook.BackendExpansion;
import the.mistrallobby.network.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Runs through real PAPI parsing, both backend expansions and their cached profile formatter. */
public class BackendDisplayCompatibilityTest extends net.mizukilab.pit.BukkitDataTestSupport {
    @Test public void networkNickPrefixSuffixAndExpiryUseTheSubjectProfile() {
        try (var bukkit = PaperTestBootstrap.mockBukkit(); var api = mockStatic(PlaceholderAPIPlugin.class)) {
            var plugins = mock(PluginManager.class);
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            when(plugins.isPluginEnabled("PlaceholderAPI")).thenReturn(true);
            var papi = mock(PlaceholderAPIPlugin.class);
            api.when(PlaceholderAPIPlugin::getInstance).thenReturn(papi);
            var registry = mock(LocalExpansionManager.class);
            when(papi.getLocalExpansionManager()).thenReturn(registry);
            var config = mock(BackendConfig.class);
            when(config.enabled()).thenReturn(true); when(config.colorCode()).thenReturn('&');
            var store = mock(ProfileStore.class);
            when(store.isReady()).thenReturn(true);
            var runtime = new BackendRuntime(config, store);
            for (String id : new String[]{"nick", "mistralprofile"}) {
                when(registry.getExpansion(id)).thenReturn(new BackendExpansion(id, "test", () -> runtime));
            }
            var player = mock(Player.class); UUID uuid = UUID.randomUUID();
            when(player.getName()).thenReturn("Account"); when(player.getUniqueId()).thenReturn(uuid);
            when(store.get(uuid)).thenReturn(new NetworkProfile(uuid,
                    new CosmeticValue("Old", "<gradient:#13cafd:#fe13ba>昔涟</gradient>", Long.MAX_VALUE),
                    new CosmeticValue("&#12abcdVIP", null, 0), new CosmeticValue("称号", null, 0)));
            String text = DisplayText.render(player, "%nick_prefix%%mistralprofile_name%%nick_suffix% %nick_nick_temporary%");
            assertEquals("VIP 昔涟[称号] true", CC.stripColor(text));
            assertTrue(text.contains("§x§1§2§a§b§c§d"));
            assertTrue(text.contains("§x§f§e§1§3§b§a"));
            when(store.isReady()).thenReturn(false);
            assertEquals("Account", DisplayText.render(player, "%mistralprofile_display%"));
        }
    }
}

package net.mizukilab.pit.util.nametag;

import cn.charlotte.pit.data.PlayerProfile;
import me.clip.placeholderapi.PlaceholderAPI;
import net.minecraft.ChatFormatting;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.mizukilab.pit.BukkitDataTestSupport;
import net.mizukilab.pit.PaperTestBootstrap;
import net.mizukilab.pit.config.TabConfiguration;
import net.mizukilab.pit.nametag.PlayerNameFormat;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.scoreboard.CraftScoreboard;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.Test;

import java.util.List;
import java.util.UUID;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class NametagTeamColorTest extends BukkitDataTestSupport {
    @Test public void placeholderPrefixSetsAndUpdatesNativeTeamColor() throws Exception {
        var config = TabConfiguration.INSTANCE;
        String oldPrefix = config.getNametagPrefix(), oldSuffix = config.getNametagSuffix();
        boolean oldEnabled = config.getNametagEnabled(), oldList = config.getPlayerListEnabled();
        try (var bukkit = PaperTestBootstrap.mockBukkit(); var papi = mockStatic(PlaceholderAPI.class)) {
            config.setNametagEnabled(true);
            config.setPlayerListEnabled(false);
            config.setNametagPrefix("%pit_level_tag_roman% %luckperms_prefix% ");
            config.setNametagSuffix(" %luckperms_suffix%");
            var plugins = mock(PluginManager.class);
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            when(plugins.isPluginEnabled("PlaceholderAPI")).thenReturn(true);
            bukkit.when(Bukkit::isPrimaryThread).thenReturn(true);
            Player viewer = mock(Player.class), target = mock(Player.class);
            when(target.getName()).thenReturn("Target");
            UUID viewerId = UUID.randomUUID(), targetId = UUID.randomUUID();
            when(viewer.getUniqueId()).thenReturn(viewerId);
            when(target.getUniqueId()).thenReturn(targetId);
            when(viewer.isOnline()).thenReturn(true);
            bukkit.when(() -> Bukkit.getPlayer(viewerId)).thenReturn(viewer);
            var handle = new net.minecraft.world.scores.Scoreboard();
            var ctor = CraftScoreboard.class.getDeclaredConstructor(net.minecraft.world.scores.Scoreboard.class);
            ctor.setAccessible(true);
            when(viewer.getScoreboard()).thenReturn(ctor.newInstance(handle));
            var handler = mock(NametagHandler.class);
            when(handler.isHook()).thenReturn(true);
            when(handler.getAdapter()).thenReturn(mock(NametagAdapter.class));
            var board = new NametagBoard(viewer, handler);
            papi.when(() -> PlaceholderAPI.setPlaceholders(target, config.getNametagPrefix())).thenReturn("&8[&b120&8] &c[管理] ");
            papi.when(() -> PlaceholderAPI.setPlaceholders(target, config.getNametagSuffix())).thenReturn(" &6[LLL]");
            var profile = mock(PlayerProfile.class);
            var plate = PlayerNameFormat.apply("200", target, profile, "", "");
            board.update(List.of(plate));
            var team = handle.getPlayerTeam("200");
            var packet = ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, true);
            var properties = packet.getParameters().orElseThrow();
            assertTrue(packet.getPlayers().contains("Target"));
            assertEquals("[120] [管理] ", properties.getPlayerPrefix().getString());
            assertEquals(" [LLL]", properties.getPlayerSuffix().getString());
            assertEquals(ChatFormatting.RED, properties.getColor());
            plate.setPrefix("§c[管理] §x§5§5§5§5§f§e§l");
            board.update(List.of(plate));
            assertEquals(ChatFormatting.BLUE, ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, false).getParameters().orElseThrow().getColor());
            plate.setPrefix("plain ");
            board.update(List.of(plate));
            assertEquals(ChatFormatting.RESET, team.getColor());
        } finally {
            config.setNametagPrefix(oldPrefix); config.setNametagSuffix(oldSuffix);
            config.setPlayerListEnabled(oldList); config.setNametagEnabled(oldEnabled);
        }
    }
}

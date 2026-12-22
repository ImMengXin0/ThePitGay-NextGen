package net.mizukilab.pit.listener;

import cn.charlotte.pit.ThePit;
import net.mizukilab.pit.PaperTestBootstrap;
import net.mizukilab.pit.config.PitWorldConfig;
import net.mizukilab.pit.events.impl.major.SpireEvent;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PortalProtectionTest {
    private final ProtectListener protection = new ProtectListener();
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);
    private final Location from = new Location(world, 1, 64, 2);
    private final Location to = new Location(mock(World.class), 8, 65, 16);

    @Test public void blocksPortalContactsAndTransfersButKeepsOrdinaryTeleports() {
        for (PortalType type : List.of(PortalType.NETHER, PortalType.ENDER, PortalType.END_GATEWAY)) {
            for (var entity : List.of(player, mock(EnderPearl.class))) {
                var contact = new EntityPortalEnterEvent(entity, from, type);
                protection.onPortalContact(contact);
                assertTrue(contact.isCancelled());
            }
        }
        var transfer = new PlayerPortalEvent(player, from, to, TeleportCause.END_PORTAL);
        protection.onPortalEnter(transfer);
        assertTrue(transfer.isCancelled());
        for (var cause : TeleportCause.values()) {
            var event = new PlayerTeleportEvent(player, from, to, cause);
            protection.onPortalTeleport(event);
            assertEquals(cause.name(), cause == TeleportCause.NETHER_PORTAL || cause == TeleportCause.END_PORTAL
                    || cause == TeleportCause.END_GATEWAY, event.isCancelled());
        }
    }

    @Test public void endPortalFrameCannotConsumeAnEye() {
        Block frame = mock(Block.class);
        when(frame.getType()).thenReturn(Material.END_PORTAL_FRAME);
        var interaction = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
                new ItemStack(Material.ENDER_EYE), frame, BlockFace.UP);
        protection.onPlayerInteract(interaction);
        assertEquals(org.bukkit.event.Event.Result.DENY, interaction.useInteractedBlock());
        assertEquals(org.bukkit.event.Event.Result.DENY, interaction.useItemInHand());
    }

    @Test public void onlyConfiguredSpireBlocksCanQueueLocalAdmissionAndVanillaIsAlwaysCancelled() {
        try (var bukkit = PaperTestBootstrap.mockBukkit(); var pit = mockStatic(ThePit.class)) {
            var scheduler = mock(BukkitScheduler.class);
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            var plugin = mock(ThePit.class);
            pit.when(ThePit::getInstance).thenReturn(plugin);
            var map = mock(PitWorldConfig.class);
            when(plugin.getPitConfig()).thenReturn(map);
            when(map.getPortalPosA()).thenReturn(new Location(world, 1.7, 64.5, 2.8));
            when(map.getPortalPosB()).thenReturn(new Location(world, -2.1, 64.5, -1.2));
            SpireEvent spire = new SpireEvent();
            spire.onJoinArea(new EntityPortalEnterEvent(player, from, PortalType.ENDER));
            spire.setActive(true);
            for (var pos : List.of(new Location(world, 2, 64, 2), new Location(to.getWorld(), 1, 64, 2))) {
                var outside = new EntityPortalEnterEvent(player, pos, PortalType.ENDER);
                spire.onJoinArea(outside);
                protection.onPortalContact(outside);
                assertTrue(outside.isCancelled());
            }
            verifyNoInteractions(scheduler);
            var inside = new EntityPortalEnterEvent(player, from, PortalType.ENDER);
            spire.onJoinArea(inside);
            assertTrue(inside.isCancelled());
            verify(scheduler).runTaskLater(eq(plugin), any(Runnable.class), eq(0L));
        }
    }
}

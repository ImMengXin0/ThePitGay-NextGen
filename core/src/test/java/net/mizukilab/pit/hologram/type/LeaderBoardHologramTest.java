package net.mizukilab.pit.hologram.type;

import cn.charlotte.pit.data.LeaderBoardEntry;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.model.user.UserManager;
import org.junit.Test;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class LeaderBoardHologramTest {
    @Test public void rankedPlayerUsesOwnPrefixWhenLoadedOrAfterOfflineLookup() {
        UUID id = UUID.randomUUID();
        var entry = new LeaderBoardEntry("Account", id, 1, 0, 0);
        var board = new LeaderBoardHologram();
        try (var provider = mockStatic(LuckPermsProvider.class)) {
            var api = mock(LuckPerms.class);
            var users = mock(UserManager.class);
            provider.when(LuckPermsProvider::get).thenReturn(api);
            when(api.getUserManager()).thenReturn(users);
            var pending = new CompletableFuture<User>();
            when(users.loadUser(id)).thenReturn(pending);
            assertEquals("§fAccount", board.rankingName(entry));
            var user = mock(User.class, RETURNS_DEEP_STUBS);
            when(user.getCachedData().getMetaData().getPrefix()).thenReturn("&d[服主]  ");
            pending.complete(user);
            assertEquals("§f§d[服主] Account", board.rankingName(entry));
            verify(users, times(1)).loadUser(id);
            when(users.getUser(id)).thenReturn(user);
            when(user.getCachedData().getMetaData().getPrefix()).thenReturn("&#12abcd");
            assertEquals("§f§x§1§2§a§b§c§dAccount", board.rankingName(entry));
            when(user.getCachedData().getMetaData().getPrefix()).thenReturn(null);
            assertEquals("§fAccount", board.rankingName(entry));
        }
    }
}

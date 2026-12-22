package net.mizukilab.pit.hologram.type;

import cn.charlotte.pit.ThePit;
import cn.charlotte.pit.data.LeaderBoardEntry;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.mizukilab.pit.hologram.AbstractHologram;
import net.mizukilab.pit.util.chat.CC;
import net.mizukilab.pit.util.chat.StringUtil;
import net.mizukilab.pit.util.level.LevelUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Iterator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

/**
 * @Author: EmptyIrony
 * @Date: 2021/1/4 13:04
 */
public class LeaderBoardHologram extends AbstractHologram {

    @Override
    public String getInternalName() {
        return "leader_board_hologram";
    }

    @Override
    public List<String> getText(Player player) {
        var leaderBoardEntries = LeaderBoardEntry.getLeaderBoardEntries();
        int tick = Bukkit.getCurrentTick();
        if (leaderBoardEntries != cachedEntries) offlinePrefixes.clear();
        if (leaderBoardEntries != cachedEntries || tick - cachedTick >= loopTicks()) {
            cachedRows = publicRows(leaderBoardEntries);
            cachedEntries = leaderBoardEntries;
            cachedTick = tick;
        }
        List<String> hologramText = new ArrayList<>(cachedRows);
        LeaderBoardEntry entry = leaderBoardEntries
                .get(player.getUniqueId());
        if (entry != null) {
            double top = 100D * entry.getRank() / leaderBoardEntries.size();
            String formattedExp = totalExperience(entry);

            hologramText.add("");
            hologramText.add("&7你的经验值: &b" + formattedExp + " 经验值");
            hologramText.add("&7排名: " + "&e#" + entry.getRank() + " &7(前&e" + new DecimalFormat("0.0").format(top) + "%&7)");
        } else {
            hologramText.add("");
            hologramText.add("&7&o还没有你的排行数据,请等会再来...");
        }
        return hologramText;
    }

    // All viewers see the same top ten. Creation and refresh both run on the server thread.
    private Object2ObjectLinkedOpenHashMap<UUID, LeaderBoardEntry> cachedEntries;
    private int cachedTick;
    private List<String> cachedRows = List.of();

    private final Map<UUID, CompletableFuture<String>> offlinePrefixes = new HashMap<>();

    private List<String> publicRows(Object2ObjectLinkedOpenHashMap<UUID, LeaderBoardEntry> leaderBoardEntries) {
        List<String> rows = new ArrayList<>(13);
        rows.add("&b&l顶级活跃玩家");
        rows.add("&7天坑乱斗等级排名");
        rows.add("");
        Iterator<LeaderBoardEntry> iterator = leaderBoardEntries.values().iterator();
        for (int b = 0; b < 10; b++) {
            if (!iterator.hasNext()) {
                rows.add("&e" + (b + 1) + "&7. &7暂无");
            } else {
                LeaderBoardEntry entry = iterator.next();

                String levelTag = LevelUtil.getLevelTagWithRoman(entry.getPrestige(), entry.getExperience());
                String formattedExp = totalExperience(entry);

                rows.add("&e" + entry.getRank() + "&7." + " " + levelTag + " " + rankingName(entry) + " &7- &b" + formattedExp + " 经验值");
            }
        }

        return List.copyOf(rows);
    }

    private static String totalExperience(LeaderBoardEntry entry) {
        double experience = entry.getExperience();
        for (int i = 0; i < entry.getPrestige(); i++) experience += LevelUtil.getLevelTotalExperience(i, 120);
        return StringUtil.getFormatLong((long) experience);
    }

    String rankingName(LeaderBoardEntry entry) {
        String account = entry.getName();
        if (account == null || account.isBlank()) account = Bukkit.getOfflinePlayer(entry.getUuid()).getName();
        String prefix = CC.translate(rankPrefix(entry.getUuid())).strip();
        // The prestige bracket can end in dark grey or bold. Start the name with a clean colour.
        String separator = CC.stripColor(prefix).isBlank() ? "" : " ";
        return "§f" + prefix + separator + (account == null ? "???" : account);
    }

    private String rankPrefix(UUID rankedPlayer) {
        var users = LuckPermsProvider.get().getUserManager();
        User loaded = users.getUser(rankedPlayer);
        if (loaded != null) return loaded.getCachedData().getMetaData().getPrefix();
        // Share one async lookup per offline top-ten player until the ranking snapshot changes.
        return offlinePrefixes.computeIfAbsent(rankedPlayer, id -> users.loadUser(id)
                .thenApply(user -> user.getCachedData().getMetaData().getPrefix())
                .exceptionally(error -> {
                    ThePit.getInstance().getLogger().log(Level.WARNING, "Could not load leaderboard prefix for " + id, error);
                    return null;
                })).getNow(null);
    }

    @Override
    public boolean shouldLoop() {
        return true;
    }

    @Override
    public int loopTicks() {
        return 20;
    }

    @Override
    public double getHologramHighInterval() {
        return 0.3;
    }

    @Override
    public Location getLocation() {
        return ThePit.getInstance().getPitConfig().getLeaderBoardHologram();
    }
}

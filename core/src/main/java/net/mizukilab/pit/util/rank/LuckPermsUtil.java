package net.mizukilab.pit.util.rank;

import net.mizukilab.pit.util.chat.CC;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.group.GroupManager;
import net.luckperms.api.model.user.User;
import net.luckperms.api.model.user.UserManager;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class LuckPermsUtil {

    static LuckPerms luckPerms = LuckPermsProvider.get();
    static UserManager userManager = luckPerms.getUserManager();
    static GroupManager groupManager = luckPerms.getGroupManager();

    public LuckPermsUtil() {
    }

    public static String getPrefix(UUID uuid) {
        User user = getUser(uuid);
        if (user != null) {

            String prefix = user.getCachedData().getMetaData().getPrefix();
            return prefix != null ? CC.translate(prefix) + " " : "§7";
        }
        return "§7";
    }

    public static String getSuffix(UUID uuid) {
        User user = getUser(uuid);
        return user != null && user.getCachedData().getMetaData().getSuffix() != null ? " " + CC.translate(user.getCachedData().getMetaData().getSuffix()) : "§7";
    }

    public static User getUser(UUID uuid) {
        if (userManager == null) {
            return null;
        }

        if (userManager.isLoaded(uuid)) {
            return userManager.getUser(uuid);
        } else {
            CompletableFuture<User> userCompletableFuture = userManager.loadUser(uuid);
            return userCompletableFuture.join();
        }
    }

}

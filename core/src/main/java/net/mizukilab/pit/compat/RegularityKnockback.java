package net.mizukilab.pit.compat;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Only resolve the optional service's types when its plugin is present. */
public final class RegularityKnockback {
    private RegularityKnockback() { }
    public static void hit(Player attacker, Player victim, Runnable damage) {
        var plugins = Bukkit.getPluginManager();
        if (plugins != null && (plugins.isPluginEnabled("ModernKnockBack-SNAPSHOT") || plugins.isPluginEnabled("ModernKnockBack"))) {
            if (Provider.run(attacker, victim, damage)) return;
        }
        damage.run();
    }
    private static final class Provider {
        static boolean run(Player attacker, Player victim, Runnable damage) {
            var api = Bukkit.getServicesManager().load(cn.mx.modernkb.api.ModernKnockbackAPI.class);
            if (api == null) return false;
            api.withHitType(attacker, victim, cn.mx.modernkb.api.HitType.REGULARITY, damage);
            return true;
        }
    }
}

package net.mizukilab.pit.enchantment.type.ragerare

import cn.charlotte.pit.ThePit
import cn.charlotte.pit.data.PlayerProfile
import net.mizukilab.pit.enchantment.AbstractEnchantment
import net.mizukilab.pit.enchantment.param.item.ArmorOnly
import net.mizukilab.pit.enchantment.rarity.EnchantmentRarity
import net.mizukilab.pit.listener.CombatListener
import net.mizukilab.pit.parm.AutoRegister
import net.mizukilab.pit.util.PlayerUtil
import net.mizukilab.pit.util.cooldown.Cooldown
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.metadata.FixedMetadataValue

@AutoRegister
@ArmorOnly
class Regularity : AbstractEnchantment(), Listener {
    companion object {
        private val followUp = ThreadLocal<Pair<Player, Player>>()

        @JvmStatic
        fun isFollowUp(attacker: Player, victim: Entity): Boolean {
            val hit = followUp.get() ?: return false
            return hit.first === attacker && hit.second === victim
        }
    }

    override fun getEnchantName(): String {
        return "狂暴连击"
    }

    override fun getMaxEnchantLevel(): Int {
        return 3
    }

    override fun getNbtName(): String {
        return "regularity"
    }

    override fun getRarity(): EnchantmentRarity {
        return EnchantmentRarity.RAGE_RARE
    }

    override fun getCooldown(): Cooldown? {
        return null
    }

    override fun getUsefulnessLore(enchantLevel: Int): String {
        return "&7当近战伤害低于&c${a(enchantLevel)}❤ &7时/s&7, 将会自动再次攻击./s&7第二次攻击的伤害为第一次攻击的&c${
            b(
                enchantLevel
            )
        }%&7."
    }

    fun a(enchantLevel: Int): Double {
        return when (enchantLevel) {
            1 -> 1.1
            2 -> 1.3
            else -> 1.5
        }
    }

    fun b(enchantLevel: Int): Int {
        return when (enchantLevel) {
            1 -> 45
            2 -> 60
            else -> 75
        }
    }

    // RepairExTend captures this HIGH-phase reader so delayed hits exclude isolated Soul Eater damage.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun damage(event: EntityDamageByEntityEvent) {
        if (event.isCancelled || event.cause != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK) return
        val attacker = event.damager
        if (attacker !is Player) return

        val victim = event.entity
        if (victim !is Player || victim === attacker) return

        if (PlayerUtil.shouldIgnoreEnchant(attacker, victim)) {
            return
        }

        val level = ThePit.api.getItemEnchantLevel(attacker.inventory.leggings, "regularity")
        if (level < 1) return


        // Bukkit measures damage in health points; the description is in hearts.
        if (event.finalDamage > 0.0 && event.finalDamage < 2.0 * a(level)) {
            val metadata = victim.getMetadata("regularity_cooldown")
            metadata.firstOrNull()?.asLong()?.let {
                if (System.currentTimeMillis() < it) {
                    return
                }
            }

            if (!victim.isDead && !attacker.isDead) {
                val boost = b(level) * 0.01
                val world = victim.world
                val source = PlayerProfile.getPlayerProfileByUuid(attacker.uniqueId)
                val target = PlayerProfile.getPlayerProfileByUuid(victim.uniqueId)
                val sourceDeaths = source.deaths
                val targetDeaths = target.deaths

                Bukkit.getScheduler().runTaskLater(ThePit.getInstance(), Runnable {
                    // A real or instant respawn can finish before these five ticks expire.
                    if (event.isCancelled || attacker.world !== world || victim.world !== world
                        || !canContinue(attacker, source, sourceDeaths) || !canContinue(victim, target, targetDeaths)
                        || victim.noDamageTicks > victim.maximumNoDamageTicks) {
                        return@Runnable
                    }
                    val damage = event.damage * boost
                    if (!damage.isFinite() || damage <= 0.0) return@Runnable
                    victim.noDamageTicks = 0
                    // Scope the marker to synchronous damage dispatch, retaining nested stacked hits.
                    val previous = followUp.get()
                    followUp.set(attacker to victim)
                    try {
                        net.mizukilab.pit.compat.RegularityKnockback.hit(attacker, victim) {
                            victim.damage(damage, attacker)
                        }
                    } finally {
                        if (previous == null) followUp.remove() else followUp.set(previous)
                    }
                    victim.setMetadata(
                        "regularity_cooldown",
                        FixedMetadataValue(ThePit.getInstance(), System.currentTimeMillis() + 1000L + 2)
                    )
                }, 5L)
            }
        }
    }

    private fun canContinue(player: Player, profile: PlayerProfile, deaths: Int): Boolean =
        player.isOnline && !player.isDead && player.health > 0 && player.gameMode != GameMode.SPECTATOR
            && !CombatListener.isSuppressedDeath(player) && profile.deaths == deaths
            && (profile.isInArena || PlayerUtil.isNPC(player))
}

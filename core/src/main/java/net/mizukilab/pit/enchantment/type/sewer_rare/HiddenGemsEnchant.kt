package net.mizukilab.pit.enchantment.type.sewer_rare

import cn.charlotte.pit.ThePit
import com.google.common.util.concurrent.AtomicDouble
import net.mizukilab.pit.enchantment.AbstractEnchantment
import net.mizukilab.pit.enchantment.IActionDisplayEnchant
import net.mizukilab.pit.enchantment.param.event.PlayerOnly
import net.mizukilab.pit.enchantment.param.item.ArmorOnly
import net.mizukilab.pit.enchantment.rarity.EnchantmentRarity
import net.mizukilab.pit.item.MythicColor
import net.mizukilab.pit.item.type.mythic.MythicLeggingsItem
import net.mizukilab.pit.parm.listener.IPlayerBeKilledByEntity
import net.mizukilab.pit.parm.listener.IPlayerKilledEntity
import net.mizukilab.pit.util.chat.CC
import net.mizukilab.pit.util.cooldown.Cooldown
import net.mizukilab.pit.util.random.RandomUtil
import net.mizukilab.pit.util.toMythicItem
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import kotlin.random.Random

/**
 * @author Araykal
 * @since 2025/5/13
 */
@ArmorOnly
class HiddenGemsEnchant : AbstractEnchantment(), IPlayerKilledEntity, IPlayerBeKilledByEntity, IActionDisplayEnchant {
    private val kills: MutableMap<String, Int> = mutableMapOf()
    private val killThreshold = 117

    override fun getEnchantName(): String = "隐藏的宝石"
    override fun getMaxEnchantLevel(): Int = 1
    override fun getNbtName(): String = "hidden_gems_enchant"
    override fun getRarity(): EnchantmentRarity = EnchantmentRarity.SEWER_RARE
    override fun getCooldown(): Cooldown? = null

    override fun getUsefulnessLore(enchantLevel: Int): String {
        return "&7穿戴此下水道之甲, 连续击杀 &e$killThreshold &7名玩家/s&7将变为 &eI 阶 &7神话之甲, &7并随机带来一个 &cIII 级 &7附魔"
    }

    @PlayerOnly
    override fun handlePlayerKilled(
        enchantLevel: Int, myself: Player, target: Entity, coins: AtomicDouble, experience: AtomicDouble
    ) {
        val playerName = myself.name
        val currentKills = kills.getOrDefault(playerName, 0) + 1

        if (currentKills >= killThreshold) {
            val leggings = myself.inventory.leggings ?: return
            val item = leggings.toMythicItem() as? MythicLeggingsItem ?: return
            val candidates = ThePit.getInstance().enchantmentFactor.enchantments.filter {
                (it.rarity == EnchantmentRarity.RARE || it.rarity == EnchantmentRarity.NORMAL) &&
                    it.maxEnchantLevel >= 3 && it.canApply(leggings)
            }
            if (candidates.isEmpty()) {
                myself.sendMessage("§c暂无可用的三级护甲附魔，已保留原甲和进度，请稍后再试。")
                return
            }
            val rarity = if (RandomUtil.hasSuccessfullyByChance(0.2)) EnchantmentRarity.RARE else EnchantmentRarity.NORMAL
            val selected = candidates.filter { it.rarity == rarity }.ifEmpty { candidates }.random()
            item.apply {
                enchantments.clear()
                color = MythicColor.YELLOW
                maxLive = Random.nextInt(2, 5)
                live = maxLive
                enchantments[selected] = 3
                tier = 1
            }
            myself.inventory.leggings = item.toItemStack()
            kills.remove(playerName)
            myself.updateInventory()
            ThePit.getInstance().soundFactory.playSound("gems_sound", myself)
            myself.sendMessage(CC.translate("&d&l宝石! &7转换为&d神话之甲"))
            return
        }

        kills[playerName] = currentKills
        myself.sendMessage(CC.translate("&d&l宝石! &7击杀 &7(&e$currentKills&7/&c$killThreshold&7)"))
    }

    override fun handlePlayerBeKilledByEntity(
        enchantLevel: Int, myself: Player, target: Entity?, coins: AtomicDouble?, experience: AtomicDouble?
    ) {
        kills.remove(myself.name)
        myself.sendMessage(CC.translate("&d&l宝石! &7击杀清零 (&e0&7/&c$killThreshold&7)"))
    }

    override fun getText(level: Int, player: Player): String {
        val playerKills = kills.getOrDefault(player.name, 0)
        return if (playerKills >= killThreshold) "&dDone" else "&e${playerKills}&7/&c$killThreshold"
    }
}

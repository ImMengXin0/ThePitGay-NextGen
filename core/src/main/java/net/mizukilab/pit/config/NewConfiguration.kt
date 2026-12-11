package net.mizukilab.pit.config

import cn.charlotte.pit.ThePit
import net.mizukilab.pit.enchantment.type.rare.ThePunchEnchant
import net.mizukilab.pit.item.MythicColor
import net.mizukilab.pit.listener.CombatListener
import net.mizukilab.pit.menu.prestige.button.PrestigeStatusButton
import net.mizukilab.pit.util.level.LevelUtil
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import java.io.File
import java.util.*

object NewConfiguration {
    private var serverId = "null"
    var dynamicInvisible = false;
    var alwaysCheckNPC = false;
    var rapidEnchanting = false;
    var repairFeatures = false
    var epicTitleUpdateInterval = 10
    var epicEventTitleAnimation = listOf<String>()
    var watermarks = "&cThePitUltimate"
    var forbidEnchant = listOf("false");
    var vipPrice = 500
    var sewersSpawn = 60;
    var priceName = "点券"
    var lobbyCommand = "spb connect lobby"

    var dateFormat = "MM/dd HH:mm"

    var bountyTickInterval = 1;
    var luckGem = 0.30;
    var noobProtect = true
    var no1_8Effect = false
    var noobProtectLevel = 120
    var noobDamageBoost = 1.1
    var noobDamageReduce = 0.9

    var customChatFormatEnable = false
    var customChatFormat = "%pit_level_tag_roman% %s&f: %s"
    var alwaysT2Enchant = true
    var scoreboardShowtime = true
    private const val DEFAULT_SCOREBOARD_ANIMATION_INTERVAL_MS = 125
    var scoreboardAnimationInterval = DEFAULT_SCOREBOARD_ANIMATION_INTERVAL_MS
    var prestige = 35;

    var pitSupportPermission = "pit.vip"
    var scoreBoardAnimation = listOf<String>()

    var loadingBoardTips = listOf<String>()
    var removeSupportWhenNoPermission = false
    var maxLevel = 120
    val eventOnlineRequired = HashMap<String, Int>()


    val mythicMobs = HashMap<String, MythicMobsConf>()

    var kingsQuestsMarker: UUID = UUID.randomUUID()

    lateinit var config: YamlConfiguration

    private val rareRate = HashMap<Int, HashMap<MythicColor, MutableList<Rate>>>()

    private val mythicChance = ArrayList<Pair<String, Double>>()

    fun save() {
        config.save(File(ThePit.getInstance().dataFolder, "custom.yml"))
    }

    fun loadFile() {
        val file = File(ThePit.getInstance().dataFolder, "custom.yml")
        config = net.mizukilab.pit.util.configuration.ConfigFiles.load(ThePit.getInstance(), file, "custom.yml")
        if (net.mizukilab.pit.npc.BuiltinNpcSkins.migrateDefaults(config)) {
            config.save(file)
        }
    }

    fun cleanupConfig() {
        val validKeys = getAllValidKeys()
        val currentKeys = getAllCurrentKeys()
        val unusedKeys = currentKeys - validKeys
        val missingKeys = validKeys - currentKeys

        var hasChanges = false
        if (unusedKeys.isNotEmpty()) {
            println("发现 ${unusedKeys.size} 个无用的配置项，正在清理...")
            unusedKeys.forEach { key ->
                println("删除无用配置: $key")
                removeConfigKey(key)
                hasChanges = true
            }
        }

        if (missingKeys.isNotEmpty()) {
            println("发现 ${missingKeys.size} 个缺失的配置项，正在补全...")
            val allDefaults = defaults + generateRateDefaults()
            missingKeys.forEach { key ->
                val defaultValue = allDefaults[key]
                if (defaultValue != null) {
                    println("补全缺失配置: $key = $defaultValue")
                    config.set(key, defaultValue)
                    hasChanges = true
                }
            }
        }

        if (hasChanges) {
            save()
            println("配置文件清理完成！")
        } else {
            println("配置文件无需清理")
        }
    }

    private fun removeConfigKey(key: String) {
        val keys = key.split(".")
        var currentSection: org.bukkit.configuration.ConfigurationSection = config

        for (i in 0 until keys.size - 1) {
            val sectionKey = keys[i]
            if (currentSection.isConfigurationSection(sectionKey)) {
                currentSection = currentSection.getConfigurationSection(sectionKey)!!
            } else {
                return
            }
        }

        val finalKey = keys.last()
        currentSection.set(finalKey, null)

        cleanupEmptySections(keys.dropLast(1))
    }

    private fun cleanupEmptySections(keyPath: List<String>) {
        if (keyPath.isEmpty()) return
        for (depth in keyPath.size downTo 1) {
            val currentPath = keyPath.take(depth)
            val parentPath = currentPath.dropLast(1)
            val sectionName = currentPath.last()
            var parentSection: org.bukkit.configuration.ConfigurationSection = config
            for (pathPart in parentPath) {
                if (parentSection.isConfigurationSection(pathPart)) {
                    parentSection = parentSection.getConfigurationSection(pathPart)!!
                } else {
                    continue
                }
            }
            if (parentSection.isConfigurationSection(sectionName)) {
                val targetSection = parentSection.getConfigurationSection(sectionName)!!
                val allKeys = targetSection.getKeys(true)
                val isEmpty = allKeys.isEmpty() || allKeys.all { key ->
                    val value = targetSection.get(key)
                    value == null || (value is org.bukkit.configuration.ConfigurationSection && value.getKeys(true)
                        .isEmpty())
                }
                if (isEmpty) {
                    println("删除空配置节: ${currentPath.joinToString(".")}")
                    parentSection.set(sectionName, null)
                } else {
                    break
                }
            }
        }
    }

    private fun getAllValidKeys(): Set<String> {
        val allDefaults = defaults + generateRateDefaults()
        val dynamicKeys = getDynamicConfigKeys()
        return (allDefaults.keys + dynamicKeys).toSet()
    }


    private fun getDynamicConfigKeys(): Set<String> {
        return setOf(
            "kingsQuestsMarker"
        )
    }

    private fun getAllCurrentKeys(): Set<String> {
        val keys = mutableSetOf<String>()

        fun collectKeys(section: org.bukkit.configuration.ConfigurationSection, prefix: String = "") {
            for (key in section.getKeys(false)) {
                val fullKey = if (prefix.isEmpty()) key else "$prefix.$key"
                if (section.isConfigurationSection(key)) {
                    collectKeys(section.getConfigurationSection(key)!!, fullKey)
                } else {
                    keys.add(fullKey)
                }
            }
        }

        collectKeys(config)
        return keys
    }

    fun validateConfig(): ConfigValidationResult {
        val validKeys = getAllValidKeys()
        val currentKeys = getAllCurrentKeys()

        val unusedKeys = currentKeys - validKeys
        val missingKeys = validKeys - currentKeys

        return ConfigValidationResult(
            isValid = unusedKeys.isEmpty() && missingKeys.isEmpty(),
            unusedKeys = unusedKeys.toList(),
            missingKeys = missingKeys.toList(),
            totalKeys = currentKeys.size,
            validKeysCount = validKeys.size
        )
    }

    fun load() {
        refreshAndSave()
        // Unknown keys may belong to extensions or custom rate/MM groups. Preserve them.

        serverId = requireNotNull(config.getString("server-id")) { "Missing server-id" }
        rapidEnchanting = config.getBoolean("rapid-enchanting", false)
        repairFeatures = config.getBoolean("repair-features", false)
        luckGem = config.getDouble("luck-gem", 0.30)
        forbidEnchant = config.getStringList("forbidEnchant")

        vipPrice = config.getInt("vip-price", 500)
        sewersSpawn = config.getInt("sewers-spawn", 60)
        priceName = config.getString("price-name", "点券") ?: priceName
        lobbyCommand = config.getString("lobby-command", "hub") ?: lobbyCommand
        dynamicInvisible = config.getBoolean("dynamicInvisible",false)
        dateFormat = config.getString("dateFormat", "MM/dd HH:mm") ?: dateFormat
        alwaysT2Enchant = config.getBoolean("alwaysT2Enchant", false)
        noobProtect = config.getBoolean("noob-protect.enable")
        noobProtectLevel = config.getInt("noob-protect.level")
        noobDamageBoost = config.getDouble("noob-protect.damage_boost")
        noobDamageReduce = config.getDouble("noob-protect.damage_reduce")

        CombatListener.eventBoost = config.getDouble("boost")

        customChatFormatEnable = config.getBoolean("custom-chat-format.enable", false)
        customChatFormat = config.getString("custom-chat-format.format", "%pit_level_tag_roman% %s&f: %s") ?: customChatFormat

        PrestigeStatusButton.limit = config.getInt("highest-prestige")
        prestige = PrestigeStatusButton.limit;
        patchCaches()
        config.getConfigurationSection("event-online-required")?.let {
            it.getKeys(false).forEach { eventName ->
                eventOnlineRequired[eventName] = it.getInt(eventName)
            }
        }

        ThePunchEnchant.PUNCH_Y = config.getDouble("punch_y", 4.0)
        no1_8Effect = config.getBoolean("no1_8Effect",false)
        alwaysCheckNPC = config.getBoolean("alwaysCheckNPC",false);
        pitSupportPermission = config.getString("pitSupportPermission", pitSupportPermission) ?: pitSupportPermission
        removeSupportWhenNoPermission = config.getBoolean("removeSupportWhenNoPermission", false)

        scoreboardShowtime = config.getBoolean("scoreboard-showtime")
        scoreboardAnimationInterval = config.getInt("scoreboard-animation-interval", DEFAULT_SCOREBOARD_ANIMATION_INTERVAL_MS)

        mythicChance.clear()
        config.getConfigurationSection("mythicDropChance")!!.let {
            for (groupName in it.getKeys(false)) {
                val permission = it.getString("${groupName}.test")!!
                val chance = it.getDouble("${groupName}.value", 0.005)

                mythicChance.add(permission to chance)
            }
        }
        mythicChance.sortByDescending {
            it.second
        }

        if (config.getString("kingsQuestsMarker") != null) {
            kingsQuestsMarker = UUID.fromString(config.getString("kingsQuestsMarker"))
        } else {
            config.set("kingsQuestsMarker", kingsQuestsMarker.toString())
            save()
        }

        config.getConfigurationSection("mm-listener")?.let {
            for (mmid in it.getKeys(false)) {
                val xpRange = it.getString("$mmid.xp-provide")?.let { rangeString ->
                    val split = rangeString.split("-")
                    split.first().toInt()..split.last().toInt()
                } ?: continue
                val coinsRange = it.getString("$mmid.coins-provide")?.let { rangeString ->
                    val split = rangeString.split("-")
                    split.first().toInt()..split.last().toInt()
                } ?: continue

                mythicMobs[mmid] = MythicMobsConf(xpRange, coinsRange)
            }
        }

        rareRate.clear()
        val configurationSection = config.getConfigurationSection("rate") ?: config.createSection("rate")
        for (i in 1..3) {
            val configElf = configurationSection.getConfigurationSection(i.toString()) ?: configurationSection.createSection(i.toString())
            rareRate[i] = HashMap();
            rareRate[i]?.put(MythicColor.DARK, ArrayList<Rate>().apply {
                val darkRateSection = (configElf.getConfigurationSection("dark") ?: configElf.createSection("dark"))

                for (key in darkRateSection.getKeys(false)) {
                    val permission = darkRateSection.getString("${key}.test") ?: "pit.${key}"
                    val chance = darkRateSection.getDouble("${key}.value", 0.02)

                    this += Rate(permission, chance)
                }
            })

            rareRate[i]?.put(MythicColor.ORANGE, ArrayList<Rate>().apply {
                val normalSection = (configElf.getConfigurationSection("normal") ?: configElf.createSection("normal"))

                for (key in normalSection.getKeys(false)) {
                    val permission = normalSection.getString("${key}.test")
                    val chance = normalSection.getDouble("${key}.value")

                    if (permission == null) {
                        continue
                    }

                    this += Rate(permission, chance)
                }
            })

            rareRate[i]?.put(MythicColor.DARK_GREEN, ArrayList<Rate>().apply {
                val normalSection = (configElf.getConfigurationSection("sewers") ?: configElf.createSection("sewers"))

                for (key in normalSection.getKeys(false)) {
                    val permission = normalSection.getString("${key}.test")
                    val chance = normalSection.getDouble("${key}.value")

                    if (permission == null) {
                        continue
                    }

                    this += Rate(permission, chance)
                }
            })
            rareRate[i]?.put(MythicColor.RAGE, ArrayList<Rate>().apply {
                val rageSection = (configElf.getConfigurationSection("rage") ?: configElf.createSection("rage"))

                for (key in rageSection.getKeys(false)) {
                    val permission = rageSection.getString("${key}.test") ?: "pit.${key}"
                    val chance = rageSection.getDouble("${key}.value", 0.02)

                    this += Rate(permission, chance)
                }
            })
        }
        maxLevel = config.getInt("maxLevel", 120)
        scoreBoardAnimation = config.getList("scoreboard.animation", scoreBoardAnimation) as List<String>
        loadingBoardTips = config.getList("scoreboard.loading", loadingBoardTips) as List<String>
        bountyTickInterval = config.getInt("bounty.updateInterval", bountyTickInterval);
        watermarks = net.mizukilab.pit.util.chat.CC.translate(config.getString("water-marks", watermarks) ?: watermarks)
        epicEventTitleAnimation = config.getList("title.event.epic.animation", epicEventTitleAnimation) as List<String>

        epicTitleUpdateInterval = config.getInt("title.event.epic.interval", epicTitleUpdateInterval)
        if (serverId != "null") {
            ThePit.getInstance().serverId = serverId
        }
        val pitConfig = ThePit.getInstance().globalConfig
        pitConfig.maxLevel = maxLevel;
        pitConfig.animationForEpicEvent = epicEventTitleAnimation
        pitConfig.periodForEpicEvent = epicTitleUpdateInterval

    }

    fun patchCaches(): Unit {
        LevelUtil.dropCache();
    }

    fun Player.getMythicDropChance(): Double {
        if (mythicChance.isEmpty()) return 0.005
        for ((permission, chance) in mythicChance) {
            if (hasPermission(permission)) return chance
        }

        return 0.005
    }

    fun getChance(player: Player, color: MythicColor, level: Int): Double {
        val list = when (color) {
            MythicColor.DARK, MythicColor.RAGE, MythicColor.DARK_GREEN -> {
                rareRate[level]?.get(color)
            }

            else -> {
                rareRate[level]?.get(MythicColor.ORANGE)
            }
        }

        if (list.isNullOrEmpty()) {
            return 0.02
        }

        if (player.hasMetadata("lucky")) {
            return luckGem
        }

        return list.filter {
            player.hasPermission(it.permission)
        }.maxByOrNull {
            it.value
        }?.value ?: 0.005
    }

    private fun refreshAndSave() {
        defaults.forEach {
            if (config.get(it.key) == null) {
                config.set(it.key, it.value)
            }
        }

        config.save(File(ThePit.getInstance().dataFolder, "custom.yml"))
    }

    private data class Rate(
        val permission: String,
        val value: Double
    )

    class MythicMobsConf(
        val expRange: IntRange,
        val coinsRange: IntRange,
    )

    data class ConfigValidationResult(
        val isValid: Boolean,
        val unusedKeys: List<String>,
        val missingKeys: List<String>,
        val totalKeys: Int,
        val validKeysCount: Int
    ) {
        fun printReport() {
            println("配置文件状态: ${if (isValid) "✓ 正常" else "✗ 需要清理"}")
            println("当前配置项数量: $totalKeys")
            println("有效配置项数量: $validKeysCount")

            if (unusedKeys.isNotEmpty()) {
                println("\n无用的配置项 (${unusedKeys.size}个):")
                unusedKeys.forEach { println("  - $it") }
            }

            if (missingKeys.isNotEmpty()) {
                println("\n缺失的配置项 (${missingKeys.size}个):")
                missingKeys.forEach { println("  - $it") }
            }
            if (!isValid) {
                println("\n正在准备清理配置文件")
            }
        }
    }

    private val defaults = mapOf(
        "server-id" to "null",
        "rapid-enchanting" to rapidEnchanting,
        "repair-features" to repairFeatures,
        "water-marks" to watermarks,
        "luck-gem" to luckGem,
        "vip-price" to 500,
        "sewers-spawn" to sewersSpawn,
        "price-name" to "点券",
        "lobby-command" to "hub",

        "boost" to 2.0,

        "dateFormat" to "MM/dd HH:mm",
        "dynamicInvisible" to false,
        "pitSupportPermission" to pitSupportPermission,
        "removeSupportWhenNoPermission" to false,
        "no1_8Effect" to false,
        //皮肤相关
        // Skin/signature pairs are installed by loadFile migration. Never pair a custom
        // texture with a bundled signature when filling missing config keys.
        "not-netease-skins.GenesisAngel-signature" to "",
        "not-netease-skins.infinity_item-signature" to "",
        "infinity_item-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("infinity_item").value,
        "GenesisAngel-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("GenesisAngel").value,
        "not-netease-skins.GenesisDemon-signature" to "",
        "GenesisDemon-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("GenesisDemon").value,
        "not-netease-skins.keeper-signature" to "",
        "keeper-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("keeper").value,
        "not-netease-skins.mail-signature" to "",
        "mail-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("mail").value,
        "not-netease-skins.perk-signature" to "",
        "perk-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("perk").value,
        "not-netease-skins.prestige-signature" to "",
        "prestige-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("prestige").value,
        "not-netease-skins.quest-signature" to "",
        "quest-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("quest").value,
        "not-netease-skins.shop-signature" to "",
        "shop-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("shop").value,
        "not-netease-skins.status-signature" to "",
        "status-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("status").value,
        "not-netease-skins.warehouse_npc-signature" to "",
        "warehouse_npc-npc-skin" to net.mizukilab.pit.npc.BuiltinNpcSkins.get("warehouse_npc").value,
        "sewers-npc-skin" to "ewogICJ0aW1lc3RhbXAiIDogMTY0ODY3MjI4MTczMiwKICAicHJvZmlsZUlkIiA6ICI1MjhlYzVmMmEzZmM0MDA0YjYwY2IwOTA5Y2JiMjdjYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJQdWxpenppIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlL2MxNTIxYTAyNTY2ODgxYjIwNTA4Mzg5YjM4MmEzMDIzMWE4NDViYTc0OWEyN2QxNDQ5NTUyNzQ3NDgxY2Y4YjkiLAogICAgICAibWV0YWRhdGEiIDogewogICAgICAgICJtb2RlbCIgOiAic2xpbSIKICAgICAgfQogICAgfQogIH0KfQ==",
        //新手保护
        "noob-protect.enable" to true,
        "noob-protect.level" to 120,
        "noob-protect.damage_boost" to 1.1,
        "noob-protect.damage_reduce" to 0.9,
        "alwaysT2Enchant" to false,

        //mm兼容
        "mm-listener.mm_mob_a.xp-provide" to "10-100",
        "mm-listener.mm_mob_a.coins-provide" to "10-100",

        //自定义聊天格式
        "custom-chat-format.enable" to false,
        "custom-chat-format.format" to "%pit_genesis_tag%%pit_level_tag_roman% %s&f: %s",
        //一切NPC都要经过神秘的处理
        "alwaysCheckNPC" to false,
        //自定义活动人数需求
        "event-online-required.hunt" to 5,
        "event-online-required.dragon_egg" to 5,
        "event-online-required.respawn_family" to 5,
        "event-online-required.auction" to 10,
        "event-online-required.cake" to 10,
        "event-online-required.care_package" to 20,
        "event-online-required.everyone_bounty_event" to 10,
        "event-online-required.quick_math_event" to 5,
        "event-online-required.ham" to 20,
        "event-online-required.rage_pit" to 20,
        "event-online-required.red_vs_blue" to 20,
        "event-online-required.spire" to 20,
        "event-online-required.block_head" to 999,
        "event-online-required.squads" to 999,

        "highest-prestige" to 35,
        "title.event.epic.animation" to listOf(
            "&5&l大型事件! ",
            "&d&l大型事件! ",
        ),
        "title.event.epic.interval" to 10,
        "scoreboard.animation" to listOf(
            "&5&l神话天坑",
            "&f&l神&5&l话天坑",
            "&f&l神话&f&l天&5&l坑",
            "&f&l神话天&f&l坑",
            "&f&l神话天坑",
            "&5&l神话天坑",
            "&f&l神话天坑",
            "&5&l神话天坑",
            "&f&l神话天坑",
            "&5&l神话天坑",
            "&f&l神话天坑",
            "&5&l神话天坑",
            "&f&l神话天坑",
            "&5&l神话天坑",
            "&5&l神话天坑",
            "&5&l神话天坑",
            "&5&l神话天坑",
            "&5&l神话天坑",
            "&5&l神话天坑"
        ),
        "scoreboard.loading" to listOf(
            "", "&c正在加载档案...", "&c请稍等片刻...", "", "&c公告群: &exxxxxxx", "", "&cThePitUltimate"
        ),
        "scoreboard-showtime" to true,
        "forbidEnchant" to forbidEnchant,

        "bounty.updateInterval" to bountyTickInterval,

        "mythicDropChance.vip1.test" to "permission.vip1",
        "mythicDropChance.vip1.value" to 0.01,
        "mythicDropChance.vip2.test" to "permission.vip2",
        "mythicDropChance.vip2.value" to 0.02,

        "punch_y" to 4.0,
        "scoreboard-animation-interval" to DEFAULT_SCOREBOARD_ANIMATION_INTERVAL_MS,
    ) + generateRateDefaults()

    private fun generateRateDefaults(): Map<String, Any> {
        val rateDefaults = mutableMapOf<String, Any>()
        val rateTypes = listOf("dark", "normal", "rage", "sewers")
        val levels = listOf(1, 2, 3)
        val vipConfigs = mapOf(
            "vip1" to mapOf("test" to "pit.vip1", "value" to 0.08),
            "vip2" to mapOf("test" to "pit.vip2", "value" to 0.04),
            "default" to mapOf("value" to 0.02)
        )

        for (level in levels) {
            for (rateType in rateTypes) {
                for ((vipType, config) in vipConfigs) {
                    val baseKey = "rate.$level.$rateType.$vipType"
                    config.forEach { (configType, value) ->
                        val fullKey = "$baseKey.$configType"
                        if (isValidKey(fullKey)) {
                            rateDefaults[fullKey] = value
                        }
                    }
                }
            }
        }

        return rateDefaults
    }


    private fun isValidKey(key: String): Boolean {
        val invalidPatterns = listOf(
            "11l11llll1iili11",
            Regex("[0-9]+[il]+[0-9]+[il]+"),
            Regex("^[0-9il]+$")
        )

        val validPattern = Regex("^[a-zA-Z0-9._-]+$")

        if (!validPattern.matches(key)) {
            return false
        }
        for (pattern in invalidPatterns) {
            when (pattern) {
                is String -> if (key.contains(pattern)) return false
                is Regex -> if (pattern.containsMatchIn(key)) return false
            }
        }

        val expectedComponents = listOf("rate", "dark", "normal", "rage", "sewers", "vip1", "vip2", "default", "test", "value")
        val keyParts = key.split(".")

        if (!keyParts.any { part -> expectedComponents.contains(part) }) {
            return false
        }

        return true
    }
    fun getMaxScoreboardAnimationInterval(): Int {

        return scoreboardAnimationInterval.coerceIn(50, 500)
    }

}

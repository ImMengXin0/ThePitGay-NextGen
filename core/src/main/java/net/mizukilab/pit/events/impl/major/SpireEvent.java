package net.mizukilab.pit.events.impl.major;

import cn.charlotte.pit.ThePit;
import cn.charlotte.pit.data.PlayerProfile;
import cn.charlotte.pit.data.sub.PlayerInv;
import cn.charlotte.pit.event.PitKillEvent;
import cn.charlotte.pit.event.PitPlayerSpawnEvent;
import cn.charlotte.pit.events.*;
import cn.charlotte.pit.events.trigger.type.IEpicEvent;
import cn.charlotte.pit.events.trigger.type.addon.IPreparative;
import cn.charlotte.pit.events.trigger.type.addon.IScoreBoardInsert;
import cn.charlotte.pit.events.trigger.type.addon.ISortable;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.math.BlockVector3;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.world.block.BaseBlock;
import com.sk89q.worldedit.bukkit.BukkitWorld;
import com.sk89q.worldedit.function.mask.BlockMask;
import com.sk89q.worldedit.function.pattern.BlockPattern;
import com.sk89q.worldedit.regions.CuboidRegion;


import net.minecraft.util.Mth;
import net.mizukilab.pit.config.NewConfiguration;
import net.mizukilab.pit.item.type.SpireArmor;
import net.mizukilab.pit.item.type.SpireSword;
import net.mizukilab.pit.item.type.mythic.MythicLeggingsItem;
import net.mizukilab.pit.medal.impl.challenge.SpireFloorMedal;
import net.mizukilab.pit.handlers.PlayerMoveHandler;
import net.mizukilab.pit.util.PlayerUtil;
import net.mizukilab.pit.util.Utils;
import net.mizukilab.pit.util.chat.CC;
import net.mizukilab.pit.util.chat.TitleUtil;
import net.mizukilab.pit.util.cooldown.Cooldown;
import net.mizukilab.pit.util.inventory.InventoryUtil;
import net.mizukilab.pit.util.item.ItemBuilder;
import net.mizukilab.pit.util.random.RandomUtil;
import net.mizukilab.pit.util.time.TimeUtil;
import org.bukkit.*;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;

import java.io.InputStream;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @Author: EmptyIrony
 * @Date: 2021/3/21 11:02
 */
public class SpireEvent extends AbstractEvent implements IEpicEvent, Listener, IPreparative, ISortable, IScoreBoardInsert {

    private final Map<UUID, PlayerSpireData> dataMap;
    private final Map<UUID, Integer> rankMap = new HashMap<>();
    private final List<UUID> cooldownList = new ArrayList<>();
    private Cooldown timer;
    private BukkitRunnable runnable;
    private EditSession session;
    private EditSession teleport;
    private EditSession wall;

    public SpireEvent() {
        this.dataMap = new HashMap<>();
    }

    @Override
    public String getEventInternalName() {
        return "spire";
    }

    @Override
    public String getEventName() {
        return "&5&l尖塔夺魁";
    }

    @Override
    public int requireOnline() {
        return NewConfiguration.INSTANCE.getEventOnlineRequired().getOrDefault(getEventInternalName(), 10);
    }

    @Override
    public void onActive() {
        dataMap.clear(); rankMap.clear(); cooldownList.clear();
        this.timer = new Cooldown(5, TimeUnit.MINUTES);
        this.runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (timer.hasExpired()) {
                    cancel();
                    if (SpireEvent.this.equals(ThePit.getInstance().getEventFactory().getActiveEpicEvent())) {
                        {
                            ThePit.getInstance()
                                    .getEventFactory()
                                    .inactiveEvent(SpireEvent.this);
                        }
                    }
                    return;
                }
                ThePit.getInstance()
                        .getBossBar()
                        .getBossBar()
                        .setTitle(CC.translate("&5&l大型事件! &6&l" + getEventName() + " &7将在 &a" + TimeUtil.millisToTimer(timer.getRemaining()) + "&7 后结束!"));
                ThePit.getInstance()
                        .getBossBar()
                        .getBossBar()
                        .setProgress(timer.getRemaining() / (1000 * 60 * 5f));
                refreshCooldownPlayer();
            }
        };

        trackTask(this.runnable.runTaskTimer(ThePit.getInstance(), 20, 20));

        Bukkit.getPluginManager().registerEvents(this, ThePit.getInstance());

        for (Player player : Bukkit.getOnlinePlayers()) {
            player.setMaxHealth(player.getMaxHealth());
            player.setHealth(player.getMaxHealth());

            Location location = ThePit.getInstance().getPitConfig()
                    .getSpawnLocations()
                    .get(RandomUtil.random.nextInt(ThePit.getInstance().getPitConfig().getSpawnLocations().size()));
            player.teleport(location);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1, 0.5F);
        }

        cn.charlotte.pit.events.EventWorldEdits.build(this, () -> {


            final Location location = ThePit.getInstance().getPitConfig().getSpireLoc();

            final BukkitWorld world = new BukkitWorld(location.getWorld());

            BlockVector3 vector = BlockVector3.at(location.getX(), location.getY(), location.getZ());

            session = WorldEdit.getInstance().newEditSession(world);




            try (InputStream inputStream = ThePit.getInstance().getResource("spire.schematic")) {
                if (inputStream == null) throw new IllegalStateException("Missing spire.schematic");

                cn.charlotte.pit.events.EventWorldEdits.pasteLegacy(session, inputStream, vector);

                cn.charlotte.pit.events.EventWorldEdits.flush(session);

            } catch (Exception e) {
                throw new IllegalStateException("Could not build Spire", e);
            }

            Location middle = ThePit.getInstance().getPitConfig().getRagePitMiddle();
            BlockVector3 wallVec = BlockVector3.at(middle.getBlockX(), middle.getBlockY(), middle.getBlockZ());
            wall = WorldEdit.getInstance().newEditSession(world);
            wall.makeCylinder(wallVec, new BlockPattern(com.sk89q.worldedit.world.block.BlockTypes.GLASS.getDefaultState().toBaseBlock()), ThePit.getInstance().getPitConfig().getRagePitRadius(), ThePit.getInstance().getPitConfig().getRagePitHeight(), false);
            cn.charlotte.pit.events.EventWorldEdits.flush(wall);

            if (teleport == null) {
                teleport = WorldEdit.getInstance().newEditSession(world);

                Location portalA = ThePit.getInstance().getPitConfig().getPortalPosA();
                Location portalB = ThePit.getInstance().getPitConfig().getPortalPosB();
                BlockVector3 posA = BlockVector3.at(portalA.getBlockX(), portalA.getBlockY(), portalA.getBlockZ());
                BlockVector3 posB = BlockVector3.at(portalB.getBlockX(), portalB.getBlockY(), portalB.getBlockZ());

                teleport.replaceBlocks(new CuboidRegion(posA, posB), new BlockMask(teleport, com.sk89q.worldedit.world.block.BlockTypes.AIR.getDefaultState().toBaseBlock()), com.sk89q.worldedit.world.block.BlockTypes.END_PORTAL.getDefaultState().toBaseBlock());
                cn.charlotte.pit.events.EventWorldEdits.flush(teleport);
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onJoinArea(EntityPortalEnterEvent event) {
        if (!isActive() || event.getPortalType() != PortalType.ENDER || !(event.getEntity() instanceof Player player)) return;
        var config = ThePit.getInstance().getPitConfig();
        Location a = config.getPortalPosA(), b = config.getPortalPosB(), block = event.getLocation();
        if (a == null || b == null || a.getWorld() != block.getWorld() || b.getWorld() != block.getWorld()) return;
        // WorldEdit includes both corner blocks. Treat only this cuboid as the local Spire entrance.
        BoundingBox entrance = new BoundingBox(a.getBlockX(), a.getBlockY(), a.getBlockZ(),
                b.getBlockX(), b.getBlockY(), b.getBlockZ()).expandDirectional(1, 1, 1);
        if (!entrance.contains(block.getBlockX(), block.getBlockY(), block.getBlockZ())) return;
        event.setCancelled(true);
        // Finish the block collision before moving the player. Repeated contacts share the temp-inventory guard.
        runEventTask(() -> {
            if (!player.isOnline() || player.isDead() || player.getWorld() != block.getWorld()) return;
            PlayerProfile profile = PlayerProfile.getPlayerProfileByUuid(player.getUniqueId());
            if (!profile.isLoaded() || profile.isTempInvUsing()) return;
            PlayerSpireData data = dataMap.computeIfAbsent(player.getUniqueId(), id -> {
                PlayerSpireData created = new PlayerSpireData();
                created.uuid = id;
                created.name = player.getName();
                return created;
            });
            data.floor = 0;
            data.inArea = true;
            data.soul = 0;

            player.closeInventory();
            profile.setTempInvUsing(true);
            profile.setInventory(PlayerInv.fromPlayerInventory(player.getInventory()));
            profile.getEnderChest().snapshot();
            profile.getWarehouse().snapshot();

            if (!isActive() || !player.isOnline() || dataMap.get(player.getUniqueId()) != data) return;
            PlayerUtil.resetPlayer(player, true, true);
            this.giveInvSets(player);
            this.teleportPlayer(player, data);
        });
    }

    @EventHandler
    public void onSpawn(PitPlayerSpawnEvent event) {
        final PlayerSpireData data = dataMap.get(event.getPlayer().getUniqueId());
        if (data != null) {
            dataMap.remove(event.getPlayer().getUniqueId());
        }
        final PlayerProfile profile = PlayerProfile.getPlayerProfileByUuid(event.getPlayer().getUniqueId());


        if (data != null && profile.isLoaded() && profile.isTempInvUsing()) {
            profile.getInventory()
                    .applyItemToPlayer(event.getPlayer());
            profile.getEnderChest().rollback();
            profile.getWarehouse().rollback();
            profile.setTempInvUsing(false);
        }
    }

    private void giveInvSets(Player player) {
        final PlayerSpireData data = this.dataMap.get(player.getUniqueId());
        final int floor = data.floor;

        PlayerInventory inventory = player.getInventory();
        if (floor == 0) {
            final SpireSword sword = new SpireSword(Material.WOODEN_SWORD);
            inventory.addItem(sword.toItemStack());
        } else if (floor == 1 || floor == 2) {
            inventory.addItem(SpireArmor.toItemStack(Material.WOODEN_SWORD));
            inventory.setChestplate(SpireArmor.toItemStack(Material.LEATHER_CHESTPLATE));

            inventory.setLeggings(SpireArmor.toItemStack(Material.CHAINMAIL_LEGGINGS));
        } else if (floor == 3 || floor == 4 || floor == 5) {
            inventory.addItem(SpireArmor.toItemStack(Material.IRON_SWORD));

            inventory.setChestplate(SpireArmor.toItemStack(Material.IRON_CHESTPLATE));
            inventory.setLeggings(SpireArmor.toItemStack(Material.CHAINMAIL_LEGGINGS));
            inventory.setBoots(SpireArmor.toItemStack(Material.IRON_BOOTS));
        } else if (floor >= 6) {
            final SpireSword sword = new SpireSword(Material.DIAMOND_SWORD);
            inventory.addItem(sword.toItemStack());
            inventory.setChestplate(SpireArmor.toItemStack(Material.DIAMOND_CHESTPLATE));
            inventory.setLeggings(SpireArmor.toItemStack(Material.IRON_LEGGINGS));
            inventory.setBoots(SpireArmor.toItemStack(Material.DIAMOND_BOOTS));
        }

    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        final Player player = event.getPlayer();
        final PlayerSpireData data = dataMap.get(player.getUniqueId());
        if (data == null) {
            return;
        }
        PlayerProfile playerProfileByUuid = PlayerProfile.getPlayerProfileByUuid(player.getUniqueId());
        playerProfileByUuid.getEnderChest().rollback();
        playerProfileByUuid.getWarehouse().rollback();
        if(playerProfileByUuid.isLoaded()){
            playerProfileByUuid.getInventory().applyItemToPlayer(player);
            playerProfileByUuid.setTempInvUsing(false);
        }
        dataMap.remove(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player && event.getDamager() instanceof Player) {
            if (cooldownList.contains(event.getDamager().getUniqueId()) || cooldownList.contains(event.getEntity().getUniqueId())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onKill(PitKillEvent event) {
        try {
            final Player killer = event.getKiller();
            final PlayerSpireData data = dataMap.get(killer.getUniqueId());
            if (data == null) {
                return;
            }

            //floor up start
            if (data.floor == 5) {
                data.reachedSixFloor = true;
            }

            //玩家升级，给予新的物品以及传送至新的一层
            if (data.floor < 9) {
                data.lastFloorChange = System.currentTimeMillis();
                data.floor++;
            } else {
                new SpireFloorMedal().setProgress(PlayerProfile.getPlayerProfileByUuid(event.getKiller().getUniqueId()), 1);
            }
            data.soul = data.soul + this.getKillRewardSouls(data);
            data.kills++;
            TitleUtil.sendTitle(killer, CC.translate("&a击杀!"), this.getFloorColor(data.floor) + "第" + (data.floor + 1) + "层", 5, 20, 10);
            killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1, 1.5F);

            runEventTaskLater(() -> {
                if (!killer.isOnline() || dataMap.get(killer.getUniqueId()) != data) return;
                int amount = InventoryUtil.getAmountOfItem(killer, "broken_soul");

                this.handleUpdate(killer, data);

                if (amount < 2) {
                    amount++;
                }

                killer.getInventory().addItem(
                        new ItemBuilder(Material.MAGMA_CREAM)
                                .name("&b断裂的灵魂")
                                .lore(
                                        "&7事件物品",
                                        "",
                                        "&7使用后获得效果:",
                                        "&3抗性提升 II (0:03)",
                                        "&74&c❤&7 回复",
                                        "&73&6❤&7 伤害吸收")
                                .internalName("broken_soul")
                                .amount(amount)
                                .removeOnJoin(true)
                                .canDrop(false)
                                .canTrade(false)
                                .canSaveToEnderChest(false)
                                .build()
                );
            }, 1L);
            //floor up end

            LivingEntity target1 = event.getTarget();
            final Player target;
            final PlayerSpireData targetData;
            if (target1 instanceof Player) {
                target = (Player) event.getTarget();
                targetData = dataMap.get(target.getUniqueId());
                if (targetData == null) {
                    return;
                }
            } else {
                return;
            }


            targetData.soul = Math.max(0, targetData.soul - this.getDeadPunishmentSouls(targetData));
            targetData.floor = Math.max(0, targetData.floor - 1);
            targetData.lastFloorChange = System.currentTimeMillis();
            TitleUtil.sendTitle(target, CC.translate("&c被击杀"), this.getFloorColor(targetData.floor) + "第" + (targetData.floor + 1) + "层", 5, 10, 20);
            runEventTaskLater(() -> this.handleUpdate(target, targetData), 2L);

            refreshRank();
        } catch (Exception e) {
            CC.printErrorWithCode(event.getKiller(), e);
        }
    }

    private int getArenaOnline(int floor) {
        int online = 0;
        for (Map.Entry<UUID, PlayerSpireData> entry : this.dataMap.entrySet()) {
            final PlayerSpireData value = entry.getValue();
            if (value.inArea) {
                if (value.floor == floor) {
                    online++;
                }
            }
        }
        return online;
    }

    private void refreshRank() {
        final Map<UUID, Integer> map = new HashMap<>();

        final AtomicInteger rank = new AtomicInteger(this.dataMap.size());
        this.dataMap.values()
                .stream()
                .sorted(Comparator.comparingInt(data -> data.soul))
                .forEach(data -> map.put(data.uuid, rank.getAndDecrement()));

        this.rankMap.clear();
        this.rankMap.putAll(map);
    }

    private void teleportPlayer(Player player, PlayerSpireData data) {
        final List<Location> loc = ThePit.getInstance()
                .getPitConfig()
                .getSpireFloorLoc();

        final Location center = loc.get(data.floor);

        int radius = 32 - data.floor * 3;
        //x取值范围为[-radius,radius],但是因为要平方计算，所以只取正数
        int randomX = RandomUtil.random.nextInt(radius);
        //由x^2 + y^2 = r^2得
        //y^2 = r^2 - x^2
        //开根后得到y值
        double randomZ = Math.sqrt(radius * radius - randomX * randomX);
        //因x,y均为正，所以随机取负值
        if (RandomUtil.hasSuccessfullyByChance(0.5)) {
            randomX = -randomX;
        }
        if (RandomUtil.hasSuccessfullyByChance(0.5)) {
            randomZ = -randomZ;
        }
        //最后，换算成坐标
        final Location finalLocation = new Location(center.getWorld(), center.getX() + randomX, center.getY(), center.getZ() + randomZ);

        player.teleport(finalLocation);
    }

    private void handleUpdate(Player player, PlayerSpireData data) {
        if (!isActive() || !player.isOnline() || dataMap.get(player.getUniqueId()) != data) return;
        PlayerUtil.resetPlayer(player, true, true);
        this.giveInvSets(player);
        runEventTask(() -> {
            if (!player.isOnline() || dataMap.get(player.getUniqueId()) != data) return;
            this.teleportPlayer(player, data);

            if (data.floor >= 4) {
                if (this.getArenaOnline(data.floor) >= 2) {
                    this.cooldownList.add(player.getUniqueId());
//                    PlayerMoveHandler.getCantMoveList().add(player);
                }
            }
        });
    }

    private int getKillRewardSouls(PlayerSpireData data) {
        return switch (data.floor) {
            case 4, 5 -> 5;
            case 6 -> 8;
            case 7 -> 10;
            case 8 -> 25;
            default -> 1;
        };
    }

    private int getDeadPunishmentSouls(PlayerSpireData data) {
        return switch (data.floor) {
            case 4, 5 -> 3;
            case 6 -> 5;
            case 7 -> 6;
            case 8 -> 20;
            default -> 0;
        };
    }

    @Override
    public void onInactive() {
        {
            Bukkit.getOnlinePlayers().forEach(player -> {
                final PlayerProfile profile = PlayerProfile.getPlayerProfileByUuid(player.getUniqueId());
                if (dataMap.containsKey(player.getUniqueId()) && profile.isLoaded() && profile.isTempInvUsing()) {
                    profile.getInventory().applyItemToPlayer(player);
                    //?
                    profile.getEnderChest().rollback();
                    profile.getWarehouse().rollback();
                    profile.setTempInvUsing(false);
                }

                Location location = ThePit.getInstance().getPitConfig()
                        .getSpawnLocations()
                        .get(RandomUtil.random.nextInt(ThePit.getInstance().getPitConfig().getSpawnLocations().size()));

                player.teleport(location);
            });
        }

        HandlerList.unregisterAll(this);

        if (this.runnable != null) this.runnable.cancel();

        cn.charlotte.pit.events.EventWorldEdits.undo(() -> {
            if (teleport != null) { cn.charlotte.pit.events.EventWorldEdits.restore(teleport); teleport = null; }
            if (wall != null) { cn.charlotte.pit.events.EventWorldEdits.restore(wall); wall = null; }
            if (session != null) { cn.charlotte.pit.events.EventWorldEdits.restore(session); session = null; }
        });

        for (UUID uuid : cooldownList) PlayerMoveHandler.getCantMoveList().remove(Bukkit.getPlayer(uuid));
        cooldownList.clear();
        refreshRank();

        CC.boardCast(CC.CHAT_BAR);
        CC.boardCast("&6&l天坑事件结束: " + this.getEventName() + "&6&l!");

        for (Player player : Bukkit.getOnlinePlayers()) {
            final PlayerSpireData data = dataMap.get(player.getUniqueId());

            final int rank = rankMap.containsKey(player.getUniqueId()) ? rankMap.get(player.getUniqueId()) : -1;
            final PlayerProfile profile = PlayerProfile.getPlayerProfileByUuid(player.getUniqueId());
            if (data != null && profile.isLoaded()) {
                profile.getEnderChest().unsnapshot();
                profile.getWarehouse().unsnapshot();
            }
            if (isAborting() || !profile.isLoaded()) continue;
            double rewardCoins = 0;
            int rewardRenown = 0;
            if (rank > 0 && rank <= 3) {
                rewardCoins += 2000;
                rewardRenown += 2;
            } else if (rank > 0 && rank <= 20) {
                rewardCoins += 500;
                rewardRenown += 1;
            } else {
                rewardCoins += 100;
            }
            if (data != null && data.reachedSixFloor) {
                rewardRenown++;
            }
            if (ThePit.getInstance().getPitConfig().isGenesisEnable() && profile.getGenesisData().getTier() >= 5 && rewardRenown > 0) {
                rewardRenown++;
            }
            int enchantBoostLevel = Utils.getEnchantLevel(player.getInventory().getLeggings(), "Paparazzi");
            if (PlayerUtil.isVenom(player) || PlayerUtil.isEquippingSomber(player)) {
                enchantBoostLevel = 0;
            }
            if (data != null && enchantBoostLevel > 0) {
                rewardCoins += 0.5 * enchantBoostLevel * rewardCoins;
                rewardRenown += Mth.floor(0.5 * enchantBoostLevel * rewardRenown);
                MythicLeggingsItem mythicLeggings = new MythicLeggingsItem();
                mythicLeggings.loadFromItemStack(player.getInventory().getLeggings());
                if (mythicLeggings.isEnchanted()) {
                    if (mythicLeggings.getMaxLive() > 0 && mythicLeggings.getLive() <= 2) {
                        player.getInventory().setLeggings(new ItemStack(Material.AIR));
                    } else {
                        mythicLeggings.setLive(mythicLeggings.getLive() - 2);
                        player.getInventory().setLeggings(mythicLeggings.toItemStack());
                    }
                }
            }
            if (rank > 0 && PlayerUtil.isPlayerUnlockedPerk(player, "self_confidence")) {
                if (rank <= 5) {
                    rewardCoins += 5000;
                } else if (rank <= 10) {
                    rewardCoins += 2500;
                } else if (rank <= 15) {
                    rewardCoins += 1000;
                }
            }
            if (data == null) {
                rewardCoins = 100;
                rewardRenown = 0;
            }
            profile.grindCoins(rewardCoins);
            profile.setCoins(profile.getCoins() + rewardCoins);
            profile.setRenown(profile.getRenown() + rewardRenown);

            profile.kingsQuestsData.checkUpdate();
            if (profile.kingsQuestsData.getAccepted()) {
                if (!profile.kingsQuestsData.getCompleted()) {
                    profile.kingsQuestsData.setCollectedRenown(profile.kingsQuestsData.getCollectedRenown() + rewardRenown);
                }
            }

            player.sendMessage(CC.translate("&6你的奖励: &6+" + rewardCoins + "硬币 &e+" + rewardRenown + "声望"));
            if (rank > 0) {
                player.sendMessage(CC.translate("&6&l你: &7收集了总计 &b" + (data == null ? 0 : data.soul) + " &7的灵魂 (排名#" + rank + ")"));
            }
            if (data != null && data.reachedSixFloor) {
                player.sendMessage(CC.translate("&6&l额外奖励: &a&l成功! &7最高进入过第六层或更高!"));
            } else {
                player.sendMessage(CC.translate("&6&l额外奖励: &c&l失败! &7你没能进入过第六层!"));
            }
            if (rankMap.size() >= 3) {
                Map<Integer, Player> rankPlayerMap = new HashMap<>();
                for (Map.Entry<UUID, Integer> entry : rankMap.entrySet()) {
                    if (entry.getValue() <= 3) {
                        rankPlayerMap.put(entry.getValue(), Bukkit.getPlayer(entry.getKey()));
                    }
                }

                player.sendMessage(CC.translate("&6顶级玩家: "));
                for (int i = 1; i < 4; i++) {
                    final Player top = rankPlayerMap.get(i);
                    if (top != null && top.isOnline()) {
                        final PlayerSpireData spireData = dataMap.get(top.getUniqueId());
                        PlayerProfile topProfile = PlayerProfile.getPlayerProfileByUuid(top.getUniqueId());

                        player.sendMessage(CC.translate(" &e&l#" + (i) + " " + topProfile.getFormattedName() + " &7收集了 &b" + spireData.soul + "&b灵魂"));
                    }
                }
            }
        }
        CC.boardCast(CC.CHAT_BAR);
    }

    private void refreshCooldownPlayer() {
        final ArrayList<UUID> list = new ArrayList<>(cooldownList);
        final long now = System.currentTimeMillis();
        for (UUID uuid : list) {
            final Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                final PlayerSpireData data = dataMap.get(uuid);
                if (data != null) {
                    if (now - data.lastFloorChange >= 3 * 1000) {
                        cooldownList.remove(player.getUniqueId());
                        PlayerMoveHandler.getCantMoveList().remove(player);
                    } else {
                        //fixme: player still can move on here
                        final long lastTime = (3 * 1000 - (now - data.lastFloorChange)) / 1000;
                        TitleUtil.sendTitle(player, CC.translate("&a获得击杀"), this.getFloorColor(data.floor) + "第" + (data.floor + 1) + CC.translate("层&e(" + lastTime + ")"), 5, 20, 5);
                    }
                } else {
                    cooldownList.remove(player.getUniqueId());
                    PlayerMoveHandler.getCantMoveList().remove(player);
                }
            } else {
                cooldownList.remove(uuid);
                if (player != null) {
                    PlayerMoveHandler.getCantMoveList().remove(player);
                }
            }
        }
    }

    @Override
    public void onPreActive() {

    }

    public String getDisplayFloor(UUID uuid) {
        final PlayerSpireData data = this.dataMap.get(uuid);
        if (data == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(CC.translate("&" + this.getFloorColor(data.floor).getChar()));

        switch (data.floor) {
            case 0: {
                builder.append("壹");
                break;
            }
            case 1: {
                builder.append("贰");
                break;
            }
            case 2: {
                builder.append("叁");
                break;
            }
            case 3: {
                builder.append("肆");
                break;
            }
            case 4: {
                builder.append("伍");
                break;
            }
            case 5: {
                builder.append("陆");
                break;
            }
            case 6: {
                builder.append("柒");
                break;
            }
            case 7: {
                builder.append("捌");
                break;
            }
            case 8: {
                builder.append("玖");
                break;
            }
        }

        return builder.toString();
    }

    private ChatColor getFloorColor(int floor) {
        //todo: 根据地图颜色适配chat color;
        switch (floor) {

            case 0:
                return ChatColor.RED;
            case 1:
                return ChatColor.YELLOW;
            case 2:
                return ChatColor.GREEN;
            case 3:
                return ChatColor.AQUA;
            case 4:
                return ChatColor.BLUE;
            case 5:
                return ChatColor.DARK_PURPLE;
            case 6:
                return ChatColor.LIGHT_PURPLE;
            case 7:
                return ChatColor.WHITE;
            case 8:
                return ChatColor.GRAY;
            default: {
                return ChatColor.WHITE;
            }
        }
    }

    @Override
    public int getRank(Player player) {
        return this.rankMap.getOrDefault(player.getUniqueId(), -1);
    }

    @Override
    public List<String> insert(Player player) {
        List<String> line = new ArrayList<>();
        line.add("&f剩余时间: &a" + TimeUtil.millisToTimer(this.timer.getRemaining()));
        final PlayerSpireData data = this.dataMap.get(player.getUniqueId());
        if (data == null) {
            line.add("&f灵魂: &b0");
            return line;
        }


        line.add("&f楼层: " + this.getDisplayFloor(player.getUniqueId()));
        line.add("&f灵魂: &b" + data.soul + (this.getRank(player) > 0 ? " &7[&e#" + this.getRank(player) + "&7]" : ""));

        return line;
    }

    public static class PlayerSpireData {

        private UUID uuid;
        private String name;
        private int kills;
        private int soul;
        private long lastFloorChange;

        private boolean reachedSixFloor;

        private int floor;
        private boolean inArea;
    }
}

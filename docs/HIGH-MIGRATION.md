# ThePitGay-High 迁移报告

本分支已完成面向 **Paper/Purpur 1.21.11、Java 25** 的代码迁移，全部模块构建成功。NPC 使用 **FancyNpcs 2.9.2**，全息图使用 **FancyHolograms 2.10.1**；后者的插件入口要求 Java 25。本次按用户要求完成代码和自动化测试，**未启动 Minecraft 服务端**；上线前仍需完成下述实服验收。

分支：`ThePitGay-High`，基于 `nextgen` 提交 `51a9055`。本报告记录 2026-11-15 的本地验证结果。

## 已完成的迁移

- 全部四个模块改用 JDK 21 编译工具链、Gradle 8.14.3、Kotlin 2.1.20 和 Paper 1.21.11 开发包；运行和自动化测试使用 Java 25。不再依赖 1.8.8 服务端 JAR。旧实现归档在 `core/src/legacy/java/`，不参与编译和打包。
- 新增 `paper-platform` 模块，以类型化 API 接入 FancyNpcs 和 FancyHolograms。内置菜单 NPC 已迁移，包括昔涟玩家模型的寄存所 NPC 和蠹虫模型的下水道 NPC；支持个人文字、可见范围、世界和区块检查、交互、重载及关闭清理。
- 全息图改用 FancyHolograms，支持公开或私人可见、多行、个人渲染、触摸、附件、临时寿命及父子行清理。渲染工作转至主线程，关闭时统一回收对象。
- 原生战斗机器人迁移为现代 `ServerPlayer`，保留真实战斗实体及其独立连接、可见性和名牌处理。实际移动、碰撞和战斗效果仍需实服确认。
- 内嵌 MythicFramework Bukkit 层、物品 API、材料、声音、药水、粒子、BossBar、聊天、标题及数据包调用已迁移到现代 API。WorldEdit 7 活动地图操作改为主线程有序队列，包含撤销、任务代次检查和关闭清理。
- 告示牌输入增加会话及位置检查、重复提交抑制、主线程回调、超时和退出清理；删除每个 Pit 区块永久加票的逻辑，使区块能正常卸载；移除会删除世界内全部非玩家实体的旧 NPC 清理逻辑。
- Shadow 打包保留服务注册信息和需要重定位的框架库；Kotlin、MongoDB/MongoJack、Jackson、Jedis、Nashorn 等 21 个运行库使用产物 `plugin.yml` 的 Paper 原生 `libraries:` 下载机制，固定全部直接及传递依赖版本。首次启动联网下载到服务端根目录 `libraries/`，后续复用缓存。核心 JAR 不包含这些远程运行库、FancyNpcs、FancyHolograms、ProtocolLib 或 Minecraft 服务端类。
- 修复用户在 Leaf 1.21.11 上报告的名牌任务启动异常：使用 `BukkitRunnable.runTaskTimer` 注册任务，保留取消能力。MongoDB 客户端增加幂等关闭及初始化失败回收；停服时先停止调度、保存玩家数据并排空档案队列，再关闭数据库。其他资源清理失败会记录异常并继续，避免遗漏 MongoDB 监控线程。启动失败通过插件管理器禁用插件，并恢复原白名单状态。
- 修复用户所用 FancyNpcs `2.10.1-java21+2` 在缺少 `custom_model` 属性时的空键查询；兼容处理仅作用于核心创建的 NPC。显示成功后才记录可见状态，显示失败时清理部分状态并允许下一次刷新重试。
- 禁用已配置 Pit 世界的原版生物生成、玩家饱食与和平自然回血，保留 `CUSTOM` 插件实体和药水、金苹果、核心治疗。规则覆盖启动、后加载世界、配置重载和切图；原有世界启动处理也限制到 Pit 世界。
- 金锭改用当前地图和可配置范围，在竞技场高度上限以下检查地面、空气、安全区与世界边界，仅访问已加载区块。精确落点与零初始速度避免随机偏移；奖励在生成前设置，禁止奖励物品合并，每枚独立保留 20 秒，切图与关闭时回收。
- 初始出生迁移为 Paper `AsyncPlayerSpawnLocationEvent`，主线程发布脱离配置的快照供登录线程读取。对日志中没有堆栈的任务异常补充执行类名；未定位条目及第三方配置问题见 [日志审查](HIGH-LOG-2026-11-15.md)。
- 根据 spark 中无人在线仍持续扩张的区块统计，移除无界区块票，并避免历史全息图区块事件隐式加载其他区块。修复 MongoJack 读声望时误发同步奖励事件，以及失败读档的无尽等待；补充 NPC 主手 `INTERACT_AT` 右键路径。证据和重复实体存档的处理边界见 [TPS 与读档补丁](HIGH-SPARK-2026-11-15.md)。
- 根据 20:05 点击日志，定位 Fancy 启动后延迟加载会清空注册表，造成核心 NPC 仍显示但原生点击查找失败。监听 `NpcsLoadedEvent` 恢复核心持有的 NPC，并保留 ID、个人文字和可见策略。临时诊断已在本次后续更新中移除。回归改用真实 Fancy 管理器的加载和重载流程，普通右键与身体右键在清空后均进入实际天赋菜单。使用步骤和证据边界见 [NPC 点击排查](HIGH-NPC-CLICK-2026-11-15.md)。
- 修复落地箭无法拾取却反复往背包加箭：旧方法误把箭矢事件中的临时 Item 当作实际箭矢删除。现在由 Paper 完成入包与箭矢移除，保留默认箭标记、堆叠数量和拾取限制；使用真实 Paper 碰撞及物品容器验证。详见 [箭矢拾取补丁](HIGH-ARROW-PICKUP-2026-11-15.md)。
- 寄存所改用现代占位标记和容器归属校验，修复存取、计数与快照；TAB 玩家条目和头顶名牌分别支持格式配置与 PAPI；移除 NPC 临时诊断；配置缺失项补全同步 High 与 nextgen。详见 [寄存所与 TAB 更新](HIGH-STORAGE-TAB-2026-11-15.md)及[配置自动补全](CONFIG-UPDATES.md)。
- 去除核心 NPC 的 Fancy 冷却消息，保留桥接的静默去重；普通和不朽登峰造极掉落物取消每件不同的堆叠分隔标记，并在登录补给与打开容器时处理已有物品；默认护甲补给识别现代空气空槽，清理改用实际护甲槽位。详见 [NPC、掉落物与默认护甲补丁](HIGH-GAMEPLAY-2026-11-15.md)。

## 物品与历史数据

现代自定义物品信息使用 `CUSTOM_DATA`，按复制、修改、提交的顺序写入。新背包写入采用带版本的 PITI v2 格式和 Paper 完整物品字节；读取保留 PITI v1、旧 Bukkit 对象流及旧 Base64 压缩 NBT 的转换路径，旧数字物品 ID 通过目标版本 DataFixer 转换。

自动化测试覆盖旧 1.8 金剑的 UUID、自定义附魔、寿命、名称、Lore、原版附魔、不可破坏标记和耐久保留，以及 v1 到 v2 的再保存。玩家背包接受历史 36、40、41 槽与目标版本 43 槽布局；目标布局包含护甲、副手、身体护甲和鞍。恢复顺序已修正，防止旧 36 槽物品覆盖已恢复的护甲。

读取会拒绝重复或越界槽位、错误区段、截断或超长负载及损坏 JSON，避免返回部分背包或把解析失败吞为 `null`。这些检查验证了代表性历史样本，完整历史玩家库仍需在独立数据库副本上验收。现代物品成功保存后，回退 1.8 核心需要恢复迁移前备份。

## 构建和自动化测试

验证命令：

```powershell
.\gradlew.bat build --continue --console=plain
.\gradlew.bat :core:fancyNpcCompatibilityTest '-PfancyNpcsTestJar=D:/path/FancyNpcs-2.10.1-java21+2.jar'
```

结果：**BUILD SUCCESSFUL**。各模块 XML 报告汇总如下：

| 模块 | 测试总数 | 通过 | 跳过 | 失败或错误 |
| --- | ---: | ---: | ---: | ---: |
| core | 564 | 459 | 105 | 0 |
| mythic-framework-core | 22 | 22 | 0 | 0 |
| mythic-framework-bukkit | 7 | 7 | 0 | 0 |
| paper-platform | 6 | 6 | 0 | 0 |
| **合计** | **599** | **494** | **105** | **0** |

105 项外部扩展检查按用户要求暂不纳入本次验收；默认测试样本路径未配置，测试明确记录为跳过。核心弓连击等可独立运行的检查仍执行。历史 1.8 扩展中依赖旧 Bukkit/NMS 的代码需要单独迁移源码并重编译；这些跳过项不构成扩展兼容性证明。

测试初始化真实 Paper 注册表、物品容器和数据转换器，并验证现代 ProtocolLib 数据包；玩家连接、调度、数据库等边界使用模拟对象。新增回归包含物品迁移 7 项、全息图生命周期 5 项、告示牌生命周期 4 项，以及本次名牌调度和数据库生命周期 5 项。测试未开启游戏端口、加载运行世界或连接生产数据库。

此前世界规则补丁新增 16 项回归：地图世界与偏移坐标、屋顶排除、半砖碰撞高度、安全区与边界、液体与危险地面、负高度、未加载区块、独立寿命、切图和关闭清理、失效实体引用、生成失败提示限频、世界规则、生成原因、回血原因、奖励合并以及异步出生快照。其定向任务 27 项全部通过；完整构建统计已包含这些测试，未与定向运行重复计数。

NPC 另新增 5 项回归：人物、村民、蠹虫缺少可选属性时的显示更新，普通属性应用及清理，以及显示失败后的清理与重试。默认构建使用 FancyNpcs 2.9.2；额外使用本地 `2.10.1-java21+2` JAR 运行同组回归，5 项全部通过。测试调用两版真实的 `Npc_1_21_11.update()`，模拟实体、移动、元数据传输和玩家连接；尚未在用户实服复测。该本地变体的 SHA-256 为 `c95eabf27f721d076ff114aaea757d4d7b062949dc1d8cb21c8d61fc92c4a72a`，日志为 `audit/high-fancy-npc-2.10.1-regression.log`。

此前针对 spark、读档和点击新增 10 项 Java 回归，随后增加原生监听器到实际菜单及临时诊断的 6 项、Fancy 加载生命周期 4 项与箭矢拾取 9 项。本轮增加连续点击无冷却提示 1 项、登峰造极物品堆叠与历史标记处理 5 项、现代默认护甲补给 5 项，均已计入上述总数。本轮新增配置补全 4 项、寄存所 7 项、玩家条目与名牌格式 4 项，删除临时诊断 3 项，完整构建现为 599 项。用户版 Fancy 兼容任务现有 21 项显示和交互测试，全部通过，独立报告在 `core/build/reports/tests/fancyNpcCompatibilityTest/`，不重复加入完整构建总数。另有此前 4 项 Python 只读实体扫描工具测试，全部通过，单独统计；本轮未修改扫描工具。

另执行独立 `paperLibrarySmoke` 检查，使用目标 Paper 真实 `LibraryLoader` 从空缓存下载 21 个运行库，逐一比对构建时 SHA-256，并验证薄 JAR 类加载、Jackson JSON 和 Nashorn 脚本。随后切换离线会话验证缓存复用、JAR 未被重写，以及空缓存离线启动被拒绝。结果为 `core/build/paper-library-smoke/result.txt`；生产代码使用 Paper 原生加载器，不包含这项验证所用的反射设置。

最新完整构建和用户版 Fancy 兼容日志为 `audit/high-storage-tab-build.log`，本轮定向回归为 `audit/high-storage-tab-targeted.log`，前次 Paper 依赖下载验证日志为 `audit/high-paper-libraries-build.log`；运行库配置未变，本轮未重复联网缓存验证。HTML 报告在各模块 `build/reports/tests/test/`。这些构建输出不入库。GitHub Actions 工作流 `.github/workflows/high-build.yml` 在本分支推送及 PR 时使用 JDK 21 构建、Java 25 测试并保存 JAR、测试报告和依赖缓存验证结果；本地结果不代表远程 CI 已通过。

## 交付产物与依赖

- 核心 JAR：`core/build/libs/ThePitGay-High.jar`
- 插件版本：`5.0.0-HIGH-SNAPSHOT`
- 文件大小：`7,786,711` 字节
- SHA-256：`84af0f8abbe362ca6b4e421e0151e4ef91791484043418745116f7404b60223c`
- 映射命名空间：`mojang`

打包检查未发现对 `net/minecraft/server/v1_8_R3` 或 `org/bukkit/craftbukkit/v1_8_R3` 的类链接。历史 facade 的部分包名仍保留 `v1_8_R3`，其实现已迁移；这不表示旧 NMS 仍被打包。

运行需要 FancyNpcs、FancyHolograms、LuckPerms 和固定的 ProtocolLib **5.5.0-SNAPSHOT Spigot 发行包**。官方 ProtocolLib 5.4.0 的目标元数据处理未通过本次测试，因此仓库固定了支持目标版本的官方开发构建，并附来源、校验值及许可证。不能使用同一开发版中要求 API 26.3 的 Paper 发行包替换。

用户日志中的 MongoDB `zip file closed` 出现在名牌任务导致启用失败之后，符合插件类加载器关闭而监控线程仍存活的情况；该日志本身不能证明数据库地址有误或 JAR 损坏。本次修复已覆盖调度调用和资源回收回归，但尚未在用户的 Leaf 环境复测。更换核心时应完整停服后替换，再使用 Java 25 启动；不要热加载旧实例。

完整版本表、构建命令及扩展测试样本路径见 [构建与测试说明](BUILDING.md)，ProtocolLib 来源和安装要求见 [固定依赖说明](../vendor/dependencies/README.md)。服务端插件名称仍为 `ThePitUltimate`，以保留现有扩展的依赖名称。

## 尚待实服验收

本次没有接受 EULA，也没有启动测试服。以下范围尚未完成验证：

- Paper/Purpur 1.21.11 的启动、插件加载顺序和完整依赖组合。
- MongoDB、Redis 的实际读写，完整历史玩家库转换及恢复流程。
- 原生机器人的移动、碰撞、受击、攻击、跨世界和连接清理。
- 实际战斗平衡及现代原版机制。本次未新增完整的 1.8 战斗模拟，不能据此确认原有手感完全一致。
- WorldEdit 大地图、FAWE 使用场景及相关性能。
- Fancy 多人渲染、触摸、个人信息可见范围与重载行为。
- 已迁移 Addon、RepairExTend、NPCView 等外部扩展的完整集成。
- 多人 TPS、内存及 CPU 压力测试。

后续验收应使用独立目录、地图和配置副本、测试数据库及迁移前备份。本报告所确认的是代码迁移和自动化构建结果，实际运行验收完成后才能判断是否满足上线条件。

## ModernKnockBack Classic / 狂暴连击

要在 Classic 下得到狂暴连击的击退，请同时替换包含本次修复的 ThePit High 和 ModernKnockBack JAR，然后完整重启。ThePit 通过 Bukkit ServicesManager 在补击期间调用 `withHitType(..., REGULARITY, ...)`；未安装 ModernKnockBack 时仍走原生伤害流程。Classic 的普通攻击命中间隔无需修改。验证 III 级时，用穿有该附魔裤子的玩家近战造成低于 1.5 颗心且大于零的最终伤害，观察 5 tick 后的补击和位移；恰好 1.5 颗心不触发。

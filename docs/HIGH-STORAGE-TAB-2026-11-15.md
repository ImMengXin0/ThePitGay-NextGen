# 寄存所、TAB 玩家条目与名牌更新

> 本文记录 11 月版本。当前 High 的头顶名牌已独立到 `tag.yml`；以下旧 `nametag.*` 仅供首次迁移。当前写法见 [显示格式](DISPLAY-FORMATS.md)。

## 寄存所

旧实现仍使用 1.8 玻璃板损伤值 `15` 判断占位符。现代材料和物品组件不再按旧数据值区分颜色，这会影响空槽识别、计数和存取。

占位符改用黑色玻璃板与独立持久化标记，兼容旧白色/黑色储存格。占位符不计入物品数量、不写入实际物品存档。打开的容器通过 holder、档案归属和实际库存识别，避免其他插件的同名菜单被当作寄存箱。

左键或 Shift 点击物品存入/取出。转移依次填充兼容堆叠与空位，余量留在原槽位；背包仅使用 36 个存储格，保留物品寄存限制和其他监听器的取消状态。拖拽、数字键、双击收集、副手交换和丢弃操作被拦截。快照和恢复克隆物品，避免共享可变物品导致回滚失效。

7 项真实 Paper 库存回归覆盖旧占位迁移、存档往返、左右容器转移、满箱/满包余量、归属与标题校验、受限物品和取消事件，以及快照恢复。未连接实际玩家数据库。

寄存所 NPC 使用玩家模型，默认皮肤为《崩坏：星穹铁道》昔涟（Cyrene）的 Minecraft 同人皮肤，来源为 [MineSkin](https://mineskin.org/0961f7062f76400ba776649c38b37d40)。完整 Mojang 签名纹理内置于 JAR，启动无需访问皮肤查询接口。`custom.yml` 自动补齐 `warehouse_npc-npc-skin` 和 `not-netease-skins.warehouse_npc-signature`；管理员可成对替换这两个值。内置皮肤回归覆盖全部 11 组签名、升级补全和自定义覆盖。

## TAB 与 nametag 配置

编辑 `plugins/ThePitUltimate/tab.yml`，这是截图中玩家列表条目的格式设置。原有 `head`、`part`、`animation` 继续控制页眉页脚。

```yaml
player-list:
  enabled: true
  format: '{prefix}{name}{suffix} &8| &a%player_ping%ms'
nametag:
  enabled: true
  prefix: '{level} {rank-color}'
  suffix: ' &7%vault_prefix%{suffix}'
```

占位符：

| 变量 | 内容 |
| --- | --- |
| `{prefix}` | 原有等级/活动/连杀前缀 |
| `{suffix}` | 原有赞助星标、悬赏、活动后缀 |
| `{name}` | 昵称，未使用昵称时为玩家名 |
| `{level}` | 当前显示等级标签，尊重昵称等级 |
| `{rank-color}` | 玩家权限组颜色 |
| `%…%` | PlaceholderAPI 占位符，以被显示的玩家为对象 |

支持 `&` 颜色码，包括 PAPI 返回的颜色。PAPI 及所需扩展须已安装；没有 PAPI 时保留占位原文，其他格式照常更新。名牌由前缀、原版名字和后缀组成；TAB 条目使用完整自定义文本。默认格式保留活动、连杀和悬赏显示。

`/pit reload` 后格式在下一次名牌刷新（20 ticks）生效；旧版 16 字符前缀截断已移除。TAB 文本不变时不重复设置，保持每轮共享计算。`player-list.enabled` 与 `nametag.enabled` 可分别关闭；顶部 `enable` 控制原有页眉页脚任务。`tick`/`delay` 的调度间隔在完整重启后应用。

## NPC 调试和配置升级

已删除 `/pit npcdebug`、临时数据包观察器、`[NPC-CLICK]` 跟踪及对应测试。NPC 点击兼容修复和注册表恢复仍保留。

配置补全已补齐并同步到 nextgen，行为见 [配置自动补全](CONFIG-UPDATES.md)。本次运行自动化测试，没有接受 EULA 或启动 Minecraft 服务端。

## 构建验证

High 完整构建成功：599 项中 494 项通过，105 项外部扩展样本检查按此前约定跳过。用户 FancyNpcs 2.10.1 变体兼容任务 21 项全部通过。nextgen 的配置补全 4 项通过；完整构建在排除 79 个缺失外部样本方法后通过（其余 408 项中 383 项通过，25 项跳过）。缺失样本不构成扩展兼容性证明。

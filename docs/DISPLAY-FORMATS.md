# 显示文本、RGB 渐变和 MistralLobby 变量

显示给玩家的配置文本支持旧色码（`&a`、`&l`、`&r`）、RGB（`&#80dfff`、`<#80dfff>`、`&x&8&0&d&f&f&f`）和 MiniMessage 颜色、装饰、重置、渐变标签。例：`<gradient:#ff88bb:#88ddff>天坑乱斗</gradient>`；可以添加第三个颜色停靠点。颜色值建议用 YAML 单引号包住。High 在 1.21.11 输出 RGB；普通版在 1.8 上按最近原版 16 色显示，旧协议中的计分板和菜单栏位仍有长度限制。

## 在哪里填写

| 文件 | 生效位置 |
| --- | --- |
| `config.yml` | `server-name`（计分板）、`bot-name`（后备显示名） |
| `custom.yml` | `custom-chat-format.format`、`scoreboard.animation`、`scoreboard.loading`、`title.event.epic.animation`、`water-marks`、`price-name` |
| `tab.yml` | `head`、`part`、`animation.*`；High 的 `player-list.format` 设置 TAB 列表中每位玩家的名字。 |
| `tag.yml`（High） | 单独设置头顶队伍名牌：`enabled`、`tagprefix`、`tagsuffix`。 |

菜单名、物品名和 lore、标题、动作栏、Boss 栏及聊天提示通过同一套颜色规则显示。世界名、坐标、权限、命令、日期格式、数据库连接、皮肤签名等作为程序数据原样读取。

计分板标题每帧的最短间隔由 `custom.yml` 的顶层键 `scoreboard-animation-interval` 控制，默认 `125` 毫秒。到期后的首次服务器刷新切换一帧，卡顿时不会补跳。已有配置会保留原值；若此前是 `80`，改为 `125` 后执行 `/pit reload`。

## High 名牌和物品展示

首次创建 `tag.yml` 时会迁移旧版 `tab.yml` 中的 `nametag.enabled/prefix/suffix`，之后只读 `tag.yml`。头顶名字继承前缀末尾的颜色，RGB 会匹配最接近的原版队伍色。下方旧版 `nametag` 示例只用于首次迁移。

等级排行榜显示上榜玩家的 LuckPerms 前缀和账号名。`/show` 的悬浮提示保留物品的附魔、lore 和提示隐藏设置。

## MistralLobby

High 子服安装 PlaceholderAPI 和 `MistralLobbyBackend` 并完成后端资料同步；大厅本身启用昵称模块时也可提供相同变量。`%nick_name%` 是昵称，`%nick_prefix%` / `%nick_suffix%` 是前后缀，`%nick_display%` 是已拼好的显示名；`%mistralprofile_…%` 是后端提供的另一组名称。支持后端提供的其他字段，例如 `%nick_hasnick%` 和 `%nick_nick_temporary%`。普通版只能使用同服、兼容 1.8 的 PAPI 扩展提供的变量；目标为 1.21.11 的 MistralLobbyBackend 不可直接装到 1.8。

其他已在**当前服务器**注册的 PAPI 变量同样可用。例如，大厅奖励模块提供 `%mistralrewards_pending%`，跑酷模块提供 `%ajpk_stats_highscore%`；仅装昵称后端的子服不会因此获得大厅专属数据。

在 TAB 页眉页脚、计分板及聊天格式中使用 `%…%` 时，先按对应玩家展开变量，再渲染颜色。全服共享的 Boss 栏动画和写入物品的固定水印没有个人变量上下文。High 的 TAB 条目和名牌变量以**被显示的玩家**为准。`{name}` 优先使用 Pit 匿名名，其次是网络昵称，最后是真实账号名。若要保留游戏匿名效果，请用 `{name}`；显式填写 `%nick_realname%` 或其他扩展变量会显示该扩展返回的值。

`custom.yml` 示例（`%2$s` 是玩家发言正文，`%1$s` 是 Bukkit 显示名）：

```yaml
custom-chat-format:
  enable: true
  format: '%pit_level_tag_roman% %nick_display%&7: <gradient:#ff88bb:#88ddff>%2$s</gradient>'
```

High 的 `tab.yml` 示例：

```yaml
player-list:
  enabled: true
  format: '{prefix}%nick_prefix%{name}%nick_suffix%{suffix}'
nametag:
  enabled: true
  prefix: '{prefix}%nick_prefix%'
  suffix: '%nick_suffix%{suffix}'
```

由 ThePit 管理 TAB 玩家条目时，MistralLobbyBackend 保持 `display.player-list-name: false`；若由外部 TAB 插件管理，则关闭 ThePit 的 `player-list.enabled`。头顶名牌的原版名字位于前后缀之间。替换插件 JAR 后完整重启；之后可用 `/pit reload` 重读配置。

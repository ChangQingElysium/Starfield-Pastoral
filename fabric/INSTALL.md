# StardewCraft Fabric 1.21.1 候选测试包

适用于 StardewCraft v0.7.0。

## 安装

1. 准备现有的 Minecraft 1.21.1 测试实例，使用 Java 21 和 Fabric Loader 0.19.5。
2. 将本包 `mods/` 中三个 JAR 放入实例的 `mods/` 目录：StardewCraft、Fabric API 0.116.17+1.21.1、Forge Config API Port 21.1.6。
3. 从现有启动器进入该实例，先在测试存档验收资源、画面和操作。

Porting Lib 五个所需模块及 Maven 版本库已经内嵌。三个 JAR 的文件大小与 SHA-256 记录在 `SHA256-manifest.json`，用于核对下载与复制后的内容。

## 发布验证

可在该版本 GitHub Actions 的 `fabric-verification` 附件中核对平台测试、客户端 Mixin 转换及正式专服重开报告。Mixin 报告单列当前环境缺少的可选模组目标。专服检查经过启动、写入持久标记、保存停服和重开，并通过 RCON 读取同一标记。

共享 GameTest 的索引由源码生成，实际执行范围以该版本的测试报告为准。

## 本轮仍需验收

客户端完整资源烘焙、模型画面、HUD/GUI 在不同缩放下的交互，以及真实玩家联机操作。无窗口协议检查只证明已检查的握手和连接流程，不代表全部业务消息与菜单已经实测。

Jade、JEI、AppleSkin 属于可选集成，请使用对应 Fabric 版本。GeckoLib 钩子按官方 4.8.2 JAR 核对了映射，尚未在该组合中实测；Sodium、Iris、Continuity 和旧存档完整迁移也尚未取得运行验收。

工程、来源指纹、适配实现与详细证据保留在仓库 `fabric/`、`scripts/port/` 和 `docs/porting/`。本包为 Fabric 实验性候选；发布状态和干净检出验证结果见对应 GitHub Release 与 Actions。

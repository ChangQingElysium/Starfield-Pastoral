# 原版图块与场景资产对应

室内重置从[室内重置方法与莉亚小屋、柳巷二号实例](interior-remodel.md)进入。先核原图拼件和游戏现场，再按房间绑定三维位置与交互。

这是星露谷对照账本的地图入口。同一件东西的不同画法可以引用同一个对象；同一图块在不同场景的用途可以分别登记。

随包目录包含手工核实的拼件和从既有制作表导出的对应。`authoring` 表示有制作母本，`runtime_asset` 表示有正式资源。本机扫描生成核对表，记录各地图用格和具体缺口。[共享目录](../../src/main/resources/data/stardewcraft/source_tiles/catalog.json) · [查询脚本](../../tools/parity/query_source_tiles.py) · [本机核对表](map-tile-audit.md)

| 层 | 标识与职责 | 例子 |
| --- | --- | --- |
| 原版图像 | 原版内容路径和图集内部编号，格尺随源版本核对。 | Maps/Festivals 的 530 和 562 构成墓碑。TMX 的 firstgid 与图集别名随地图变化。 |
| 原版场景实例 | 地图、图层和格位。拼件相对于锚点，动画帧序、时长和 TileData 动作读取该地图的定义。 | 万灵节奇数年 (25,49) 是柜台中段，该格 Buildings 的动作是 Shop shop。 |
| 项目对应 | 对象键关联项目母本、正式资源或组合，已知的原版物品 ID 一并关联。 | 墓碑连到原版 (BC)47 和 stardewcraft:fair_grave_stone。柜台是摊位组件，屋顶和商店另有身份。 |

会场生成器和服务端可直接消费对象身份。花舞节生成器读取花桶、木桶和草地的身份，再用已核实的三维落点、朝向和通行范围组装场地。原版格位和 MC 世界坐标分别维护。开店、碰撞、时段与玩家奖励由各自系统负责，场景实例可引用已有定义。

## 使用

本机各窗口在主工作区读同一份目录。关联 Git 工作树可从根目录的 AGENTS.md 和 CLAUDE.md 找到 [共享入口](worktree.md)。在主工作区可按物件或图块查询。

    python3 tools/parity/query_source_tiles.py --target grave_stone --catalog-only
    python3 tools/parity/query_source_tiles.py --source Maps/Festivals:590 --map Town-Halloween2 --catalog-only

这两种查询只读随包目录，返回已登记的匹配规则和目标。查原版实际格位时再读取本地 TMX，使用 `--audit` 时读取本地 SQLite 核对结果。

    python3 tools/parity/query_source_tiles.py --target '(BC)47' --summary
    python3 tools/parity/query_source_tiles.py --target pierre_festival_counter --summary
    python3 tools/parity/query_source_tiles.py --at Town-Halloween 25 49
    python3 tools/parity/query_source_tiles.py --source Maps/Festivals:590 --map Town-Halloween2
    python3 tools/parity/query_source_tiles.py --source Maps/Mines/mine:138 --audit --map Mines/2
    python3 tools/parity/query_source_tiles.py --at Desert-Festival 5 28 --audit --summary

正查保留尚无人工对应的原始用格。反查按完整拼件找实例，任一片缺失便不计数。查一个格可以从任一拼片找回整体。多层出现的格保留图层。原始查询返回翻转标记，首批拼件只确认原朝向。地图动作查询当前读取点选格各图层的图块属性与该格原点的 TileData。地图覆盖区的启用条件、代码生成的物件、NPC 时刻和实际三维落点需另接来源。

## 已核对的例子

- 皮埃尔柜台的 107–110 和 139–142 两行组合出现在六个节日的十二张原版地图中。屋顶和货单可以随节日变化。
- 墓碑在万灵节出现 8 / 17 次，在偶数年展览会出现 4 次。这是源地图实例数量。
- 问号牌的 631 / 663 两格合为一块立牌。奇数年出现 1 次，偶数年 3 次。
- 洞口红眼共用一件美术。奇数年九处使用本图的 590 时序。偶数年两处使用本图的 590，另外四处从透明的 588 起步。只按第一帧找图会漏掉后四处。查 maze_eyes 可得到全部实例和时序。

## 接入其他来源

矿石已有 mine_node_sources/ordinary_stones.json 记录图集、原版 ID 与项目方块，地图交互已有 map_interactions 记录 Action 与三维触发点。后续可以直接读取这些表，通过同一个入口查询，由现有表继续维护规则。物品图标、NPC 图集、事件临时演员和建筑预制结构各自使用合适的原版标识，再关联到项目实现。

## 会场与常规地图如何使用

正式入口是 [随包目录](../../src/main/resources/data/stardewcraft/source_tiles/catalog.json)。`objects` 维护逐件核实的拼件。`generated_objects` 从项目 NPC 登记、城镇铺地、室内墙纸与地板、农场生态和沙漠会场制作表再生成。`target.state` 可以精确到共用方块的某个状态。拼件可以跨图层，原图的一格可以属于三维组合的一部分。海盗湾的盆脚、树干和树冠由原有聚会系统共同放置。

布置程序从 Sponge 结构的 `Metadata.StardewSourceBlocks` 读取方块身份，保留结构中的朝向和分块属性。`Metadata.StardewSourceStates` 绑定完整的调色板状态，优先于整方块绑定，适用于沙漠地表、赛道等共用方块。万灵节电视采用目录里的奇数年单点，`offset` 相对模板原点，`source_anchor` 为原版格位。模板会在和当前世界计算差异前解析映射。普通底图与节后回滚沿用既有机制。

现有结构重新导出后，可通过 `sync_venue_bindings.py --check` 验证绑定。只对原版对应有证据的构件登记。模板里其余建筑继续保留已搭好的方块。节日演员点位图读取同一目录的角色格和朝向。农场生态生成器也直接读取同一目录的 `families.farm_ecology`，运行 `python3 scripts/generate_farm_ecology_templates.py --check` 可比较八份正式产物。

## 重建与查询证据

在仓库根目录执行下列命令。本地扫描依赖完整原版资源、现有制作表、Pillow 与 nbtlib。正式运行所需的映射已随模组提供。

    .venv/bin/python tools/parity/source_tile_providers.py --check
    .venv/bin/python tools/parity/sync_venue_bindings.py --check
    ./gradlew runGameTestServer -PgameTestNamespaces=stardewcraft_source_tiles
    .venv/bin/python tools/parity/build_map_asset_audit.py --registry <本次测试游戏目录>/source-tile-block-ids.txt

去掉源表命令的 `--check` 会更新随包的派生对应。对资产的项目路径、用格分类和漏件可直接查询逐层 TSV 或 SQLite。按原版图集和局部编号查 `review`，查完整物件的实例用 `instances`；同像素候选见 `pixel_matches`，原版物品整图相同且在相对位置上完整拼合的候选见 `original_sprites`。矿层用料见 `mine_ground`，匹配时保留同一张原图在不同矿层主题中的实际材料。游戏注册表与结构文件的 SHA256 保存在 `evidence_files`。

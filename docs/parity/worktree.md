# StardewCraft 地图图块与资产映射

这个工作树与同一仓库的主工作区共用地图图块映射。地图、建筑、节日会场、场景道具和角色点位工作开始时，从当前磁盘读取映射。继续旧窗口里的任务也要查当前版本。

主工作区是 `git worktree list --porcelain` 输出的第一处 `worktree`。在主工作区阅读 [项目规则](../../AGENTS.md) 和 [映射用法](source-tiles.md)。版本分支上的方块是否已移植，以该分支实际注册和资源为准。原版素材、制作母本和本地核对结果均在主工作区维护。

在本机任一关联工作树中，可以按物件或原版格位查询。

```sh
main_workspace=$(git worktree list --porcelain | sed -n '1s/^worktree //p')
python3 "$main_workspace/tools/parity/query_source_tiles.py" --target grave_stone --catalog-only
python3 "$main_workspace/tools/parity/query_source_tiles.py" --at Town-Halloween 25 49 --audit --summary
```

用原版图集局部编号、地图、图层和完整拼件查已有身份。已有对应沿用对象键。发现缺件、错配或新用途时，更新主工作区的 `src/main/resources/data/stardewcraft/source_tiles/catalog.json` 或其现有派生来源，并留原版证据。放进游戏时按实际模板绑定三维落点和朝向，使用会场已有的对象或完整状态绑定。

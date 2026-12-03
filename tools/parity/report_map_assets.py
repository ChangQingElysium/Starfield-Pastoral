"""Classify source usages and compare occupied Sponge palette entries with the live block registry."""
import csv
import hashlib
from collections import Counter
from pathlib import Path

import nbtlib

from query_source_tiles import ROOT


def index_venues(db, registry):
    registry_ids = set(registry.read_text().splitlines())
    if 'minecraft:air' not in registry_ids or 'stardewcraft:fair_grave_stone' not in registry_ids:
        raise ValueError('Expected the Minecraft and StardewCraft block registries')
    db.execute('CREATE TABLE venue_blocks(schematic, state, source_object, cells, status, example_x, example_y, example_z)')
    db.execute('CREATE TABLE evidence_files(path, sha256)')
    db.execute('INSERT INTO evidence_files VALUES (?,?)', ('running Minecraft block registry',hashlib.sha256(registry.read_bytes()).hexdigest()))
    for path in sorted((ROOT/'src/main/resources/data/stardewcraft/structures/festivals').glob('*.schem')):
        tag = nbtlib.load(path)
        root = tag.get('Schematic',tag)
        blocks = root.get('Blocks',root)
        names = {int(n):s for s,n in blocks['Palette'].items()}
        w,h,d = (int(root[k]) for k in ('Width','Height','Length'))
        count = Counter()
        first = {}
        index = shift = number = 0
        for b in blocks.get('BlockData',blocks.get('Data')).tobytes():
            number |= (b & 127) << shift
            if b & 128:
                shift += 7
                if shift > 28:
                    raise ValueError(f'Invalid palette varint {path}')
                continue
            count[number] += 1
            first.setdefault(number,index)
            index += 1
            shift = number = 0
        if shift or index != w*h*d:
            raise ValueError(f'Invalid volume {path}')
        meta = root.get('Metadata',{})
        bindings = meta.get('StardewSourceBlocks',{})
        exact = meta.get('StardewSourceStates',{})
        for n,times in sorted(count.items()):
            state = names[n]
            block = state.partition('[')[0]
            key = str(exact.get(state, bindings.get(block,'')))
            status = '映射布置' if key else '直接方块' if block in registry_ids else '错配：注册表无此方块'
            i = first[n]
            db.execute('INSERT INTO venue_blocks VALUES (?,?,?,?,?,?,?,?)',
                       (path.stem,state,key,times,status,i%w,i//(w*d),i//w%d))
        db.execute('INSERT INTO evidence_files VALUES (?,?)',(path.relative_to(ROOT).as_posix(),hashlib.sha256(path.read_bytes()).hexdigest()))


def create_review_view(db):
    db.executescript("""
    CREATE INDEX mapped_by_use ON mapped_uses(map,layer,sheet,tile);
    CREATE INDEX tile_research ON source_notes(map,sheet,tile);
    CREATE VIEW review AS
    WITH mapped AS (
       SELECT m.map,m.layer,m.sheet,m.tile,group_concat(m.object) AS objects,
              group_concat(DISTINCT o.stage) AS stages
       FROM mapped_uses m JOIN objects o ON o.id=m.object GROUP BY 1,2,3,4
    ), pixel AS (SELECT sheet,tile,count(*) AS candidates FROM pixel_matches GROUP BY 1,2),
       subject AS (SELECT map,sheet,tile,group_concat(DISTINCT subject) AS subjects FROM source_notes GROUP BY 1,2,3)
    SELECT u.*,CASE
      WHEN u.reviewed>0 AND u.reviewed<u.uses THEN '部分格位已核'
      WHEN m.stages='authoring_draft' THEN '仅有白模，缺正式资产'
      WHEN m.stages='unbound_effect' THEN '缺已绑定的动态资产'
      WHEN m.stages='authoring' THEN '有母本，缺会场绑定'
      WHEN u.reviewed>0 THEN '可复用'
      WHEN u.layer IN ('Paths','Set-Up','MainEvent','Main-Event') THEN '控制格待核'
      WHEN a.tile IS NOT NULL THEN '动画用格待核'
      WHEN t.opaque_pixels=0 THEN '透明用格'
      WHEN u.layer='Back' AND EXISTS(SELECT 1 FROM mine_ground g WHERE g.map=u.map AND g.sheet=u.sheet AND g.tile=u.tile) THEN '有矿层实物采样'
      WHEN p.candidates IS NOT NULL THEN '有相同像素，待核用途'
      WHEN s.subjects IS NOT NULL THEN '已识别原物，待核项目对应'
      WHEN tprops.properties IS NOT NULL THEN '有原版属性，待核资产'
      ELSE '待确认对应' END AS status,m.objects,m.stages,s.subjects,tprops.properties AS source_properties,coalesce(p.candidates,0) AS pixel_candidates
    FROM usages u JOIN source_tile t USING(sheet,tile) LEFT JOIN mapped m USING(map,layer,sheet,tile)
    LEFT JOIN pixel p USING(sheet,tile) LEFT JOIN subject s USING(map,sheet,tile)
    LEFT JOIN tile_properties tprops USING(map,sheet,tile)
    LEFT JOIN animations a USING(map,sheet,tile);
    """)


def write_report(db, out):
    def export(name,sql):
        result = db.execute(sql)
        with (out/name).open('w',newline='',encoding='utf-8') as file:
            writer = csv.writer(file,delimiter='\t',lineterminator='\n')
            writer.writerow([field[0] for field in result.description])
            writer.writerows(result)
    export('map-tile-review.tsv','SELECT * FROM review ORDER BY map,layer,sheet,tile')
    export('map-tile-review-queue.tsv', """SELECT sheet,tile,status,sum(uses-reviewed) AS remaining_cells,
           count(DISTINCT map) AS map_count,min(map) AS example_map,min(source_properties) AS example_properties
           FROM review WHERE reviewed<uses GROUP BY sheet,tile,status ORDER BY remaining_cells DESC,sheet,tile""")
    export('venue-block-issues.tsv',"""SELECT schematic,state,cells,example_x,example_y,example_z,status FROM venue_blocks
                                      WHERE status LIKE '错配%' ORDER BY cells DESC,schematic,state""")
    export('mine-ground.tsv','SELECT * FROM mine_ground ORDER BY map,layout,sheet,tile,state')
    export('mapped-objects.tsv',"""SELECT o.*,count(i.object) AS map_instances,count(DISTINCT i.map) AS maps
                                  FROM objects o LEFT JOIN instances i ON i.object=o.id GROUP BY o.id ORDER BY o.stage,o.id""")
    maps, cells, known = db.execute('SELECT count(DISTINCT map),sum(uses),sum(reviewed) FROM usages').fetchone()
    sheets, tiles = db.execute('SELECT count(DISTINCT sheet),count(*) FROM source_tile').fetchone()
    assets = db.execute('SELECT count(*) FROM assets').fetchone()[0]
    report = ['# 原版地图与项目资产核对','',
              f'本次扫描 {maps} 张 TMX 地图、{sheets} 张实际用到的图集和 {tiles:,} 个图块编号（含动画帧）。共 {cells:,} 个非空图层格，其中 {known:,} 格已有可追溯的对象身份或缺口记录。项目侧索引收录 {assets:,} 个模型、母本、贴图、方块状态与结构文件。','',
              '逐图层清单收录 TMX 的每种实际用格。同一图块放在不同层或拼件里可以有不同结论。数量按非空图层格累计，前后景重叠时分别计数。','',
              '| 核对结果 | 地图／层／图块组合 | 实际用格 | 其中已核格 |','|---|---:|---:|---:|']
    for status,rows,uses,known in db.execute('SELECT status,count(*),sum(uses),sum(reviewed) FROM review GROUP BY status ORDER BY sum(uses) DESC'):
        report.append(f'| {status} | {rows:,} | {uses:,} | {known:,} |')
    n, maps, hashes, samples, diffs = db.execute('SELECT count(*),count(DISTINCT map),sum(source_hash_ok),sum(sampled_ground),sum(disagreements) FROM mine_layouts').fetchone()
    report += ['',f'{n} 个矿层模板引用 {maps} 张源图，{hashes} 个源文件摘要一致。按模板明确记录的站位从脚下一格读取到 {samples:,} 个地表样本。源图层编号与布局记录有 {diffs:,} 处差异，详见数据库 mine_source_differences。不同主题、脚下材料和作者复核状态分别保留。','',
               '[逐矿层实物用料及原版样本坐标](data/mine-ground.tsv)']
    report += ['','## 已知缺口','','| 资产 | 当前情况 | 原版实例 | 涉及地图 |','|---|---|---:|---|']
    for name,stage,n,maps in db.execute("""SELECT o.name,o.stage,count(*),group_concat(DISTINCT i.map) FROM objects o
                                     JOIN instances i ON o.id=i.object WHERE o.stage IN ('authoring','authoring_draft','unbound_effect') GROUP BY o.id"""):
        label = {'authoring':'有母本，缺会场绑定','authoring_draft':'只有白模','unbound_effect':'原图有四帧，目前缺对应效果'}[stage]
        report.append(f'| {name} | {label} | {n} | {maps} |')
    report += ['','## 结构文件里的失效方块','','下表只计算模板中实际占格、在本次游戏注册表中查不到的方块。示例坐标是模板局部坐标。完整清单保留属性和出现次数。','',
               '| 模板 | 失效格数 | 涉及方块 |','|---|---:|---|']
    for venue,n,blocks in db.execute("""SELECT schematic,sum(cells),group_concat(DISTINCT substr(state,1,instr(state||'[','[')-1))
                                        FROM venue_blocks WHERE status LIKE '错配%' GROUP BY schematic ORDER BY 2 DESC"""):
        report.append(f"| {venue} | {n:,} | {blocks.replace(',', '、')} |")
    report += ['','海盗湾的绿松石盆矮棕榈和酒红盆高棕榈都能追到原版家具整图。海盗聚会使用项目已有的同一场景方块，以盆色、树干和树冠状态拼合。普通家具表中缺少对应物品 ID，单看该表会漏掉这三处场景资产。']
    report += ['','## 会场已接入的用格','','| 模板 | 绑定的对象 | 结构内用格 |','|---|---:|---:|']
    for venue,objects,count in db.execute("SELECT schematic,count(DISTINCT source_object),sum(cells) FROM venue_blocks WHERE source_object!='' GROUP BY schematic"):
        report.append(f'| {venue} | {objects} | {count:,} |')
    report += ['','万灵节奇数年的电视另由目录中的单点放置定义接入。上表只数结构调色板绑定。','',
               '## 证据与检索','',
               '- [每张地图的逐层对照](data/map-tile-review.tsv)与[已核对象和目标路径](data/mapped-objects.tsv)。',
               '- [按未核用格次数排序的核对队列](data/map-tile-review-queue.tsv)，列出图集编号、出现次数、地图例子及原版属性。',
               '- [失效引用及首个坐标](data/venue-block-issues.tsv)。',
               '- [完整 SQLite 索引](data/map-assets.sqlite)保留资源路径、图像命中、复合图案、原版动画、地图动作及结构文件摘要。',
               '- 地图对象的源图和蒙版只用于本地核对。相同像素提供复用线索，绘制成不同像素的三维模型仍可由人工确认关联。',
               '- NPC 标记对应其人物母本，农场 Paths 用格参与生成生态密度，两类都不计入缺装饰。待确认格不自动替换。',
               '- 结构核对覆盖当前随包提供的节日模板。预生成世界中的手工建筑、玩家改建与动态脚本放置需要各自的源格和三维锚点。','']
    (out/'map-tile-audit.md').write_text('\n'.join(report))

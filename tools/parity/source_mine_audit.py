"""Join current mine metadata to native TMX and sample the floor block below each authored standing cell."""
import hashlib
import json
import xml.etree.ElementTree as ET
from bisect import bisect_right
from collections import Counter
from functools import lru_cache
from pathlib import Path

import nbtlib
from query_source_tiles import CONTENT, ID_MASK, ROOT, sheet_name


@lru_cache(maxsize=None)
def source(relative):
    path = CONTENT/relative
    data = path.read_bytes()
    root = ET.fromstring(data)
    sheets = sorted((int(t.get('firstgid')),sheet_name(path,t)) for t in root.findall('tileset'))
    firsts = [g for g,_ in sheets]
    layers = {}
    for layer in root.findall('layer'):
        cells = []
        for raw in map(int,layer.findtext('data').split(',')):
            gid = raw & ID_MASK
            if gid:
                start,sheet = sheets[bisect_right(firsts,gid)-1]
                cells.append((sheet,gid-start,raw!=gid))
            else:
                cells.append(('',-1,False))
        layers[layer.get('name')] = cells
    return hashlib.sha256(data).hexdigest(), int(root.get('width')),layers


def index_mines(db):
    data = ROOT/'src/main/resources/data/stardewcraft'
    db.executescript("""
       CREATE TABLE mine_layouts(layout,map,source_hash_ok,authored_status,source_cells,sampled_ground,disagreements);
       CREATE TABLE mine_ground(layout,map,sheet,tile,state,cells,example_x,example_y);
       CREATE TABLE mine_source_differences(layout,map,x,y,layer,recorded_tile,actual_sheet,actual_tile);
       CREATE INDEX mine_ground_by_source ON mine_ground(map,sheet,tile);
    """)
    for file in sorted((data/'mine_layouts').glob('*.json')):
        info = json.loads(file.read_text())
        name = Path(info['source']).relative_to('Maps').with_suffix('').as_posix()
        digest,width,layers = source(info['source'])
        diffs = []
        requested = {}
        for cell in info['cells']:
            x,y = cell['tile']
            index = y*width+x
            for layer,tile in cell['source_tiles'].items():
                if layer not in layers:
                    if tile is None or tile == -1:
                        continue
                    current = ('',-1,False)
                else:
                    current = layers[layer][index]
                if current[1] != (-1 if tile is None else tile):
                    diffs.append((file.stem,name,x,y,layer,tile,*current[:2]))
            sheet,tile,transformed = layers['Back'][index]
            if cell['ground_open'] and tile >= 0 and not transformed:
                bx,by,bz = cell['block']
                requested[bx,by-1,bz] = (sheet,tile,x,y)
        template = nbtlib.load(data/'structure/mine_layouts'/file.with_suffix('.nbt').name)
        states = []
        for state in template['palette']:
            props = sorted(state.get('Properties',{}).items())
            suffix = '['+','.join(f'{k}={v}' for k,v in props)+']' if props else ''
            states.append(str(state['Name'])+suffix)
        totals = Counter()
        examples = {}
        for entry in template['blocks']:
            mark = requested.get(tuple(entry['pos']))
            if mark is None:
                continue
            sheet,tile,x,y = mark
            key = sheet,tile,states[int(entry['state'])]
            totals[key] += 1
            examples.setdefault(key,(x,y))
        db.executemany('INSERT INTO mine_ground VALUES (?,?,?,?,?,?,?,?)',[
            (file.stem,name,*k,count,*examples[k]) for k,count in sorted(totals.items())])
        db.executemany('INSERT INTO mine_source_differences VALUES (?,?,?,?,?,?,?,?)',diffs)
        db.execute('INSERT INTO mine_layouts VALUES (?,?,?,?,?,?,?)',(file.stem,name,int(digest==info['source_sha256']),
                   info['status'],len(info['cells']),sum(totals.values()),len(diffs)))

"""Rebuild the local map/asset evidence index from original TMX and the working tree."""
import argparse
import hashlib
import json
import sqlite3
import xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from functools import lru_cache
from pathlib import Path
from tempfile import TemporaryDirectory

from PIL import Image

from query_source_tiles import CATALOG, CONTENT, CONTROL_LAYERS, ID_MASK, MAPS, ROOT, read_map, sheet_name
from source_tile_providers import ASSETS, load_objects
from source_mine_audit import index_mines
from report_map_assets import create_review_view, index_venues, write_report

OUT = ROOT/'docs/parity/data'
SCHEMA = """
CREATE TABLE source_tile(sheet TEXT,tile INTEGER,pixels TEXT,colors INTEGER,opaque_pixels INTEGER,PRIMARY KEY(sheet,tile));
CREATE TABLE usages(map TEXT,layer TEXT,sheet TEXT,tile INTEGER,uses INTEGER,transformed INTEGER,reviewed INTEGER DEFAULT 0,PRIMARY KEY(map,layer,sheet,tile));
CREATE TABLE tile_properties(map TEXT,sheet TEXT,tile INTEGER,properties TEXT);
CREATE TABLE animations(map TEXT,sheet TEXT,tile INTEGER,sequence TEXT);
CREATE TABLE assets(path TEXT PRIMARY KEY,kind TEXT);
CREATE TABLE pixel_matches(sheet TEXT,tile INTEGER,asset TEXT,u INTEGER,v INTEGER);
CREATE TABLE original_objects(id TEXT PRIMARY KEY,name TEXT,project_id TEXT,ledger_match TEXT);
CREATE TABLE original_sprites(map TEXT,x INTEGER,y INTEGER,id TEXT,parts INTEGER);
CREATE TABLE original_parts(sheet TEXT,tile INTEGER,id TEXT,dx INTEGER,dy INTEGER);
CREATE TABLE objects(id TEXT PRIMARY KEY,name TEXT,stage TEXT,target TEXT);
CREATE TABLE mapped_uses(map TEXT,layer TEXT,sheet TEXT,tile INTEGER,object TEXT,cells INTEGER);
CREATE TABLE instances(map TEXT,object TEXT,x INTEGER,y INTEGER,anchor_layer TEXT);
CREATE TABLE map_actions(map TEXT,layer TEXT,x INTEGER,y INTEGER,action TEXT);
CREATE TABLE source_notes(map TEXT,sheet TEXT,tile INTEGER,subject TEXT,reference TEXT);
"""


@lru_cache(maxsize=100)
def atlas(sheet):
    return Image.open(CONTENT/(sheet+'.png')).convert('RGBA')


def signature(im):
    # Invisible RGB channels vary between PNG encoders. Keep partial alpha intact.
    im = im.convert('RGBA')
    im.paste((0,0,0,0), mask=im.getchannel('A').point(lambda a: 255 if a == 0 else 0))
    colors = im.getcolors(256) or []
    opaque = sum(n for n,c in colors if c[3])
    return hashlib.sha256(im.tobytes()).hexdigest(), sum(1 for n,c in colors if c[3]), opaque


def map_index(db, objects):
    uses_by_digest = defaultdict(set)
    known = {}
    for file in sorted(MAPS.rglob('*.tmx')):
        name = file.relative_to(MAPS).with_suffix('').as_posix()
        root = ET.parse(file).getroot()
        table = {}
        for ts in root.findall('tileset'):
            sheet = sheet_name(file, ts)
            gid = int(ts.get('firstgid'))
            cols, ntiles = int(ts.get('columns')), int(ts.get('tilecount'))
            tw,th = int(ts.get('tilewidth')),int(ts.get('tileheight'))
            if (tw,th)!=(16,16) or int(ts.get('margin',0)) or int(ts.get('spacing',0)):
                raise ValueError(f'Unsupported source grid {name}: {sheet}')
            anim = {int(t.get('id')):[(int(f.get('tileid')),int(f.get('duration'))) for f in t.findall('animation/frame')]
                    for t in ts.findall('tile') if t.find('animation') is not None}
            for node in ts.findall('tile'):
                props={p.get('name'):p.get('value',p.text) for p in node.findall('properties/property')}
                if props:
                    db.execute('INSERT INTO tile_properties VALUES (?,?,?,?)',
                               (name,sheet,int(node.get('id')),json.dumps(props,ensure_ascii=False,sort_keys=True)))
            for local in range(ntiles):
                table[gid+local] = (sheet,local,cols,anim)
        animations = {}
        for layer in root.iter('layer'):
            data=layer.find('data')
            if data.get('encoding')!='csv' or data.get('compression'):
                raise ValueError(f'Unsupported TMX encoding {file}')
            counts=Counter(map(int,data.text.split(',')))
            counts.pop(0,None)
            totals=defaultdict(lambda:[0,0])
            for value,count in counts.items():
                sheet,n,cols,seq=table[value & ID_MASK]
                totals[sheet,n][0]+=count
                if value & ~ID_MASK: totals[sheet,n][1]+=count
                ids=[n]
                if n in seq:
                    animations[sheet,n]=seq[n]
                    ids.extend(f for f,_ in seq[n])
                for i in ids:
                    if (sheet,i) in known:continue
                    x=i%cols*16;y=i//cols*16
                    im=atlas(sheet)
                    if not (0<=x<=im.width-16 and 0<=y<=im.height-16):
                        raise ValueError(f'Outside source artwork {sheet} {i}')
                    digest,colors,visible=signature(im.crop((x,y,x+16,y+16)))
                    known[sheet,i]=digest
                    if colors>=2 and visible>=4:
                        uses_by_digest[digest].add((sheet,i))
                    db.execute('INSERT INTO source_tile VALUES (?,?,?,?,?)',(sheet,i,digest,colors,visible))
            db.executemany('INSERT INTO usages VALUES (?,?,?,?,?,?,0)',
                           [(name,layer.get('name'),s,n,c,t) for (s,n),(c,t) in totals.items()])
        db.executemany('INSERT INTO animations VALUES (?,?,?,?)',
                       [(name,s,n,json.dumps(seq)) for (s,n),seq in animations.items()])
        for group in root.iter('objectgroup'):
            for ob in group.findall("object[@name='TileData']"):
                for prop in ob.findall('properties/property'):
                    if prop.get('name') in ('Action','TouchAction'):
                        db.execute('INSERT INTO map_actions VALUES (?,?,?,?,?)',(name,group.get('name'),
                                  int(float(ob.get('x')))//16,int(float(ob.get('y')))//16,prop.get('value')))
        patterns=[(k,p) for k,o in objects.items() for p in o['patterns'] if name in p.get('maps',[name])]
        _, found, _=read_map(file,name,patterns,None,None)
        covered=set()
        by_object = defaultdict(set)
        for hit in found:
            db.execute('INSERT INTO instances VALUES (?,?,?,?,?)',(name,hit['object'],*hit['anchor'],hit['cells'][0]['layer']))
            parts = {(c['layer'],c['sheet'],c['tile'],c['x'],c['y']) for c in hit['cells']}
            covered.update(parts)
            by_object[hit['object']].update(parts)
        for obj, parts in by_object.items():
            db.executemany('INSERT INTO mapped_uses VALUES (?,?,?,?,?,?)',
                           [(name,l,s,n,obj,count) for (l,s,n),count in Counter(a[:3] for a in parts).items()])
        db.executemany('UPDATE usages SET reviewed=? WHERE map=? AND layer=? AND sheet=? AND tile=?',
                       [(c,name,l,s,n) for (l,s,n),c in Counter(a[:3] for a in covered).items()])
    return uses_by_digest


def project_index(db, fingerprints):
    roots={'blockstate':(ASSETS/'blockstates','*.json'),'model':(ASSETS/'models','*.json'),
           'monster':(ASSETS/'monster_native','*.json'),'native_model':(ASSETS/'native_models','*.json'),
           'authoring':(ROOT/'assets-src','*.bbmodel'),'workshop_model':(ROOT/'建模试作','*.bbmodel'),
           'vanilla_structure':(ROOT/'src/main/resources/data','*.nbt'),'structure':(ROOT/'src/main/resources/data','*.schem'),
           'texture':(ASSETS/'textures','*.png'),'geometry':(ASSETS/'geo','*.json')}
    for kind,(folder,pattern) in roots.items():
        for file in sorted(folder.rglob(pattern)):
            path=file.relative_to(ROOT).as_posix()
            db.execute('INSERT INTO assets VALUES (?,?)',(path,kind))
            if kind!='texture':continue
            with Image.open(file) as opened:
                if opened.width<16 or opened.height<16:continue
                im=opened.convert('RGBA')
            seen=set()
            for y in range(0,im.height-15,16):
                for x in range(0,im.width-15,16):
                    cell=im.crop((x,y,x+16,y+16))
                    if not cell.getbbox():continue
                    # Fast common case, normalize only when hidden RGB may matter.
                    raw=cell.tobytes()
                    digest=hashlib.sha256(raw).hexdigest()
                    if digest not in fingerprints and cell.getextrema()[3][0]==0:
                        cell.paste((0,0,0,0),mask=cell.getchannel('A').point(lambda a:255 if not a else 0))
                        digest=hashlib.sha256(cell.tobytes()).hexdigest()
                    if digest not in fingerprints or digest in seen:continue
                    seen.add(digest)
                    db.executemany('INSERT INTO pixel_matches VALUES (?,?,?,?,?)',
                                   [(s,n,path,x,y) for s,n in sorted(fingerprints[digest])])


def original_art():
    defaults={'bench':(2,2),'couch':(3,2),'armchair':(2,2),'dresser':(2,2),'long table':(5,3),
              'painting':(2,2),'lamp':(1,3),'bookcase':(2,3),'table':(2,3),'rug':(3,2),'fireplace':(2,5)}
    for table,prefix,default in [('Objects','O','Maps/springobjects'),('BigCraftables','BC','TileSheets/Craftables'),
                                 ('Furniture','F','TileSheets/furniture')]:
        for key,data in json.loads((CONTENT/'Data'/(table+'.json')).read_text()).items():
            if table=='Furniture':
                fields=data.split('/')
                name=fields[0];sheet=fields[9] if len(fields)>9 and fields[9] else default
                index=int(fields[8]) if len(fields)>8 and fields[8] not in ('','-1') else int(key) if key.isdigit() else -1
                w,h=defaults.get(fields[1].lower(),(1,2)) if fields[2]=='-1' else map(int,fields[2].split())
                stride=1
            else:
                name=data['Name'];sheet=data.get('Texture') or default;index=data['SpriteIndex']
                stride=2 if prefix=='BC' else 1
                w,h=1,stride
            if index<0:continue
            sheet=sheet.replace('\\','/')
            im=atlas(sheet)
            x=index%(im.width//16)*16;y=index//(im.width//16)*stride*16
            if x+w*16>im.width or y+h*16>im.height:continue
            parts={}
            for dy in range(h):
                for dx in range(w):
                    u=x+16*dx;v=y+16*dy;cell=im.crop((u,v,u+16,v+16))
                    digest,_,visible=signature(cell)
                    if visible:parts[dx,dy]=digest
            if parts:yield f'({prefix}){key}',name,parts


def compare_originals(db,fingerprints):
    ledger={v['key']:v for v in json.loads((OUT/'content.json').read_text()) if v['table'] in ('Objects','Furniture','BigCraftables')}
    patterns=defaultdict(list)
    for key,name,parts in original_art():
        link=ledger.get(key,{})
        db.execute('INSERT INTO original_objects VALUES (?,?,?,?)',(key,name,link.get('projectId'),link.get('match')))
        for (dx,dy),digest in parts.items():
            db.executemany('INSERT INTO original_parts VALUES (?,?,?,?,?)',[(s,n,key,dx,dy) for s,n in sorted(fingerprints.get(digest,()))])
        if all(h in fingerprints for h in parts.values()):
            anchor=min(parts,key=lambda p:len(fingerprints[parts[p]]))
            patterns[parts[anchor]].append((key,anchor,parts))
    # Require the entire original artwork in one local neighbourhood, even where it spans multiple visual layers.
    reverse={a:d for d,tiles in fingerprints.items() for a in tiles}
    for file in sorted(MAPS.rglob('*.tmx')):
        name=file.relative_to(MAPS).with_suffix('').as_posix();r=ET.parse(file).getroot()
        by_gid={}
        for ts in r.findall('tileset'):
            sheet=sheet_name(file, ts)
            first=int(ts.get('firstgid'))
            for n in range(int(ts.get('tilecount'))):
                if (sheet,n) in reverse:by_gid[first+n]=reverse[sheet,n]
        cells=defaultdict(set);anchors=set()
        for layer in r.iter('layer'):
            if layer.get('name') in CONTROL_LAYERS:continue
            w=int(layer.get('width'))
            for i,gid in enumerate(map(int,layer.findtext('data').split(','))):
                h=by_gid.get(gid)
                if h:
                    pos=i%w,i//w;cells[pos].add(h)
                    if h in patterns:anchors.add((pos,h))
        for ((x,y),digest) in sorted(anchors):
            for key,(ax,ay),parts in patterns[digest]:
                if all(v in cells.get((x+dx-ax,y+dy-ay),()) for (dx,dy),v in parts.items()):
                    db.execute('INSERT INTO original_sprites VALUES (?,?,?,?,?)',(name,x-ax,y-ay,key,len(parts)))


def research_notes(db):
    path=ROOT/'本地资料/节日研究/春15至17沙漠节/会场静态图块核对.json'
    if path.exists():
        data=json.loads(path.read_text())
        for subject,parts in data['festive'].items():
            db.executemany('INSERT INTO source_notes VALUES (?,?,?,?,?)',[('Desert-Festival','Maps/desert_festival_tilesheet',
                           r['id'],subject,path.relative_to(ROOT).as_posix()) for r in parts])


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--registry',type=Path,required=True,help='source-tile-block-ids.txt from the source tile GameTest')
    args = ap.parse_args()
    objects=load_objects(CATALOG)
    with TemporaryDirectory(dir=OUT) as tmp:
        dest=Path(tmp)/'map-assets.sqlite'
        with sqlite3.connect(dest) as db:
            db.executescript(SCHEMA)
            db.executemany('INSERT INTO objects VALUES (?,?,?,?)',[(k,o['name'],o['target']['stage'],o['target']['path']) for k,o in objects.items()])
            fp=map_index(db,objects)
            print('Scanned original maps',flush=True)
            project_index(db,fp)
            print('Compared project textures',flush=True)
            compare_originals(db,fp)
            research_notes(db)
            index_venues(db,args.registry)
            index_mines(db)
            db.executescript("""
                CREATE INDEX tile_props_by_map ON tile_properties(map,sheet,tile);
                CREATE INDEX asset_pixels ON pixel_matches(sheet,tile);
                CREATE INDEX object_tiles ON original_parts(sheet,tile);
                CREATE INDEX map_objects ON original_sprites(id,map);
                CREATE INDEX tile_uses ON usages(sheet,tile);
                CREATE INDEX known_instances ON instances(object,map);
            """)
            create_review_view(db)
            write_report(db,Path(tmp))
        for path in Path(tmp).iterdir():
            path.replace((OUT.parent if path.suffix == '.md' else OUT)/path.name)


if __name__=='__main__':
    main()

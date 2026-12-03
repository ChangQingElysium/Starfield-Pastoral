"""Adapters for source identities that already have an authoritative project table."""
import json
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / 'src/main/resources'
DATA = RES / 'data/stardewcraft'
ASSETS = RES / 'assets/stardewcraft'


def supplied(name, path, stage, sheet, tiles, layers=None, maps=None):
    pattern = {'sheet':sheet, 'parts':[{'dx':0,'dy':0,'tiles':tiles}]}
    if layers:
        pattern['layers'] = layers
    if maps:
        pattern['maps'] = maps
    return {'name':name, 'target':{'path':path.relative_to(ROOT).as_posix(),'stage':stage},'patterns':[pattern]}


def festival_actor_indices():
    characters = json.loads((ROOT/'源文件/Content/Data/Characters.json').read_text())
    registered = json.loads((ROOT/'assets-src/npc/models.json').read_text())
    for name, data in characters.items():
        index = data.get('FestivalVanillaActorIndex', -1)
        npc = name.lower()
        if index < 0 or npc not in registered:
            continue
        file = ROOT/'assets-src/npc'/registered[npc]/(npc+'.bbmodel')
        if file.is_file():
            yield 'actor_'+npc, supplied(name,file,'actor_model','Maps/characterSheet',
                    list(range(index*4,index*4+4)),['Set-Up','MainEvent','Main-Event'])


def farm_ecology_paths():
    sys.path.insert(0,str(ROOT/'scripts'))
    from generate_farm_ecology_templates import ECOLOGY_SOURCE, FARMS, TILE_KIND
    kinds = defaultdict(list)
    for tile, kind in TILE_KIND.items():
        kinds[kind].append(tile)
    for farm in FARMS:
        path = DATA/'farm_ecology'/(farm.output+'.json')
        for kind, cells in kinds.items():
            yield f'farm_{farm.output}_{kind}',supplied(kind,path,'ecology_profile',ECOLOGY_SOURCE['sheet'],cells,[ECOLOGY_SOURCE['layer']],[Path(farm.source).stem])


def town_paving_variants():
    d = json.loads((ASSETS/'town_paving_manifest.json').read_text())
    for i,tile in enumerate(d['source_tile_ids']):
        key = 'town_paving_'+d['variant_names'][i]
        obj = supplied(key,ASSETS/'blockstates/town_paving.json','runtime_asset','Maps/spring_town',[tile])
        obj['patterns']=[dict(obj['patterns'][0],sheet='Maps/'+season+'_town') for season in d['seasons']]
        obj['target']['ids']=['stardewcraft:town_paving']
        obj['target']['variant']=i
        yield key,obj


def desert_surfaces():
    workshops = ROOT / '建模试作/_Claude建模工作区/作品'
    floor = json.loads((workshops/'沙漠节会场地表/原版落位.json').read_text())
    track = json.loads((workshops/'沙漠节赛道/环道原生材质/铺面格.json').read_text())
    block = 'stardewcraft:desert_festival_scenery'
    states = json.loads((ASSETS/'blockstates/desert_festival_scenery.json').read_text())
    models = defaultdict(list)
    for entry in states['multipart']:
        for part in entry['when']['part'].split('|'):
            models[part].append(entry['apply'])
    single = defaultdict(list)
    for part, definitions in models.items():
        if len(definitions) == 1 and set(definitions[0]) == {'model'}:
            single[definitions[0]['model']].append(part)
    surfaces = defaultdict(lambda: defaultdict(set))
    for tile, row in floor.items():
        surfaces[row['model']][(('Back',int(tile)),)].update(map(tuple,row['sites']))
    for row in track:
        model = 'stardewcraft:block/desert_race/track/'+row['texture']
        parts = tuple((layer,tile) for layer,tile in row['source'])
        surfaces[model][parts].add((row['x'],row['y']))
    for model, groups in surfaces.items():
        path = ASSETS/'models'/(model.split(':')[1]+'.json')
        if not path.is_file():
            raise ValueError('Missing authored desert surface '+model)
        key = 'desert_'+('track_' if '/track/' in model else '')+path.stem
        target = {'path':path.relative_to(ROOT).as_posix(),'ids':[model],'stage':'runtime_asset'}
        # Packed multi-model states or alternate physical parts must retain their other functions.
        if len(single[model]) == 1:
            target['block'] = block
            target['state'] = block+'[part='+single[model][0]+']'
        patterns = []
        for pieces, anchors in groups.items():
            patterns.append({'maps':['Desert-Festival'],'sheet':'Maps/desert_festival_tilesheet',
                             'anchors':[list(pos) for pos in sorted(anchors)],'parts':[
                                 {'dx':0,'dy':0,'tiles':[n],'layers':[layer]} for layer,n in pieces]})
        yield key, {'name':key,'patterns':patterns,'target':target}


def interior_finishes():
    # DecoratableLocation.UpdateWallpaper / GetFlooringIndex and DecorationStyleRegistry.
    # Project wallpaper segment zero is at the bottom; source atlas row zero is the top.
    sheet = 'Maps/walls_and_floors'
    for style in range(112):
        block = 'wallpaper_'+str(style)
        path = ASSETS/'blockstates'/(block+'.json')
        variants = json.loads(path.read_text(encoding='utf-8-sig'))['variants']
        for row in range(3):
            segment = 2-row
            state = f'segment={segment}'
            tile = style//16*48+style%16+row*16
            obj = supplied(f'墙纸 {style} 第 {row+1} 行',path,'runtime_asset',sheet,[tile])
            obj['target'].update(block='stardewcraft:'+block,state=f'stardewcraft:{block}[{state}]',
                                 ids=[variants[state]['model']])
            yield f'{block}_segment_{segment}',obj
    path = ASSETS/'blockstates/flooring_block.json'
    variants = json.loads(path.read_text(encoding='utf-8-sig'))['variants']
    for style in range(56):
        for part in range(4):
            tile = 336+style//8*32+style%8*2+part//2*16+part%2
            state = f'part={part},style={style}'
            obj = supplied(f'室内地板 {style} 拼片 {part}',path,'runtime_asset',sheet,[tile])
            obj['target'].update(block='stardewcraft:flooring_block',state=f'stardewcraft:flooring_block[{state}]',
                                 ids=[variants[state]['model']],style_id=str(style))
            yield f'flooring_{style}_part_{part}',obj


def generate(catalog):
    data=json.loads(catalog.read_text())
    objects=dict(data['objects'])
    providers={f.__name__:f for f in (festival_actor_indices,farm_ecology_paths,town_paving_variants,desert_surfaces,interior_finishes)}
    for provider in data.get('providers',[]):
        for key,obj in providers[provider]():
            if key in objects:
                raise ValueError('Duplicate source identity '+key)
            objects[key]=obj
    return objects


def load_objects(catalog):
    data = json.loads(catalog.read_text())
    return {**data['objects'], **data.get('generated_objects', {})}


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description='Refresh derived source identities from their project authoring tables.')
    parser.add_argument('--check',action='store_true')
    args = parser.parse_args()
    file = DATA/'source_tiles/catalog.json'
    data = json.loads(file.read_text())
    derived = {k:v for k,v in generate(file).items() if k not in data['objects']}
    if args.check:
        if derived != data.get('generated_objects'):
            raise SystemExit('The shipped source tile mappings need regeneration.')
    else:
        data['generated_objects'] = derived
        # The machine-generated section can contain hundreds of explicit anchor coordinates.
        authored = {k:v for k,v in data.items() if k != 'generated_objects'}
        body = json.dumps(authored,ensure_ascii=False,indent=2).rstrip()[:-1].rstrip()
        rows = [json.dumps(k)+': '+json.dumps(v,ensure_ascii=False,separators=(',',':')) for k,v in derived.items()]
        file.write_text(body+',\n  "generated_objects": {\n    '+',\n    '.join(rows)+'\n  }\n}\n')

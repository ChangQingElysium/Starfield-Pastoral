"""Local blockstate and baked Java model library for the review panel."""
from functools import lru_cache
import json
from pathlib import Path
import re
import zipfile

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets'
NS = 'stardewcraft'
PREFIX = NS + ':'
VALID = re.compile(r'^[a-z0-9_.-]+:[a-z0-9_./-]+$')


def identifier(value):
    value = value if ':' in value else 'minecraft:' + value
    if not VALID.fullmatch(value) or any(x in ('', '.', '..') for x in value.split(':')[1].split('/')):
        raise ValueError('无效资源编号')
    return value


class Library:
    def __init__(self):
        self.roots = [ASSETS, ROOT / 'src/generated/resources/assets', ROOT / 'build/generated/native-furniture/assets']
        self.layouts = json.loads(Path(__file__).with_name('cells.json').read_bytes())
        self.geo = {}
        for path in (ASSETS/NS/'geo/block').rglob('*.geo.json'):
            stem = path.name.removesuffix('.geo.json')
            texture = path.relative_to(ASSETS/NS/'geo').as_posix().removesuffix('.geo.json')
            if (ASSETS/NS/'textures'/(texture+'.png')).is_file():
                self.geo['block/'+stem] = (path, PREFIX+texture)
        self.helpers = set()
        self.geo['block/wooden_chest'] = self.geo['block/wooden_chest_default']
        jars = sorted((ROOT / 'build/moddev/artifacts').glob('*client-extra*resources.jar'))
        self.vanilla = zipfile.ZipFile(jars[-1]) if jars else None
        self.rows = {}
        self.native = {}
        for root in reversed(self.roots):
            for folder in ('aquarium', 'furniture_native'):
                for path in (root / NS / folder).glob('*.json'):
                    if self.read('blockstates', PREFIX + path.stem, '.json'):
                        self.native['block/' + path.stem] = path
        self.scenes = {}
        assets = ASSETS / NS
        manifests = [*(assets/'vehicles').glob('*/spring.json'), *(assets/'bookseller').glob('*.json'),
                     *(assets/'playground').glob('*.json')]
        manifests.extend(assets/folder/'spring.json' for folder in
                         ('ice_cream_stand','blacksmith_ventilator','double_swing','joja_billboard','plaza_display'))
        for manifest in manifests:
            name = manifest.parent.name if manifest.stem == 'spring' else manifest.stem
            parts = json.loads(manifest.read_bytes())['parts']
            self.scenes[name] = [(part.get('model') or PREFIX+'block/'+name+'/spring/'+part['part'],
                                  0, 0, tuple(part.get('scene_offset') or part['offset'])) for part in parts]
        groups_to_load = [('community_fireplace','communitycenter/fireplace',['unlit','stars0']),
                          ('community_fish_tank','communitycenter/fish_tank',['repaired_solid','repaired_glass']),
                          ('yarn_cabinet','communitycenter/yarn_cabinet',['legacy']),
                          ('joja_wall_sign','joja/signs',['store']), ('joja_join_sign','joja/signs',['join'])]
        for name in ('safe_box','broken_safe_box','boiler_decor','broken_boiler'):
            file = 'vault_safe' if 'safe' in name else 'boiler'
            groups_to_load.append((name,'communitycenter/'+file,[name]))
        for i in (1,2):
            groups_to_load.append(('supermarket_shelf_'+str(i),'joja/shelves',['display_'+str(i)]))
        for name, file, groups in groups_to_load:
            groups_by_name = json.loads((assets/(file+'.json')).read_bytes())
            self.scenes[name] = [(part['model'],0,0,tuple(part['offset']))
                                 for group in groups for part in groups_by_name[group]]
        self.refs = {}
        self.furniture = {}
        ledger = ROOT / 'docs/models/furniture-restoration.md'
        if ledger.exists():
            for line in ledger.read_text().splitlines():
                if line.startswith('| (F)'):
                    _, _, name, _, model, match, *_ = [x.strip() for x in line.split('|')]
                    if match in ('人工映射', '名称匹配'):
                        self.furniture.setdefault(model, name)
        names = json.loads((ASSETS / NS / 'lang/zh_cn.json').read_text())
        reverse = {}
        for root in reversed(self.roots):
            for path in sorted((root / NS / 'blockstates').rglob('*.json')):
                rid = path.relative_to(root / NS / 'blockstates').with_suffix('').as_posix()
                key = 'block/' + rid
                state = json.loads(path.read_bytes())
                refs = []
                variants = state.get('variants', {})
                for cond, apps in sorted(variants.items(), key=lambda kv: rank(kv[0])):
                    refs.extend(model_refs(apps))
                multipart = state.get('multipart', [])
                for part in sorted(multipart, key=lambda x: rank(str(x.get('when', {})).replace("': '", '='))):
                    refs.extend(model_refs(part.get('apply', {})))
                refs = list(dict.fromkeys(refs))
                title = names.get('block.' + NS + '.' + rid) or names.get('item.' + NS + '.' + rid) or self.furniture.get(rid)
                category = self.category(rid, ' '.join(refs))
                self.rows[key] = dict(key=key, id=rid, name=title or rid, category=category, path=str(path.relative_to(ROOT)))
                self.refs[key] = refs
                for ref in refs:
                    if ref.startswith(PREFIX):
                        reverse.setdefault(ref[len(PREFIX):], (category, title))
        self.helpers = {k for k in self.refs if k.endswith('_extension') and k[:-10] in self.refs}
        paths = {}
        for root in reversed(self.roots):
            base = root / NS / 'models'
            for folder in ('block', 'decor', 'casino', 'festival', 'event'):
                for path in (base / folder).rglob('*.json'):
                    rid = path.relative_to(base).with_suffix('').as_posix()
                    paths[rid] = path
        for rid in reverse:
            path = ASSETS / NS / 'models' / (rid + '.json')
            if rid not in paths and path.is_file() and not rid.startswith(('entity/', 'item/')):
                paths[rid] = path
        for rid, path in paths.items():
            category, title = reverse.get(rid, (self.category(rid.split('/')[-1], rid), None))
            key = 'model/' + rid
            self.rows[key] = dict(key=key, id=rid, name=title or rid.split('/')[-1], category=category, path=str(path.relative_to(ROOT)))

    def category(self, rid, hints):
        if rid in self.furniture or '/decor/' in hints or hints.startswith('decor/'):
            return '家具陈设'
        for cat, words in [('农田植物', ('crop', 'sapling', 'flower', 'forage', 'bush', 'grass', 'fruit_tree')),
                           ('机器设备', ('machine', 'keg', 'furnace', 'press', 'maker', 'artisan', 'sprinkler')),
                           ('节日场景', ('festival', 'cinema', 'event/', 'fair/', 'luau', 'dance')),
                           ('建筑建材', ('wall', 'roof', 'plank', 'floor', 'brick', 'building', 'door', 'fence', 'stair', 'slab'))]:
            if any(w in rid or w in hints for w in words):
                return cat
        return '其他方块'

    @lru_cache(maxsize=4096)
    def read(self, section, rid, ext):
        ns, path = identifier(rid).split(':')
        rel = Path(ns) / section / (path + ext)
        for root in self.roots:
            file = root / rel
            if file.is_file():
                return file.read_bytes()
        if ns == 'minecraft' and self.vanilla:
            try:
                return self.vanilla.read('assets/' + rel.as_posix())
            except KeyError:
                pass
        return None

    @lru_cache(maxsize=2048)
    def model(self, rid):
        elements = None
        textures = {}
        seen = set()
        while rid and rid not in seen:
            seen.add(rid)
            raw = self.read('models', rid, '.json')
            if not raw:
                break
            data = json.loads(raw)
            # separate_transforms stores the in-world geometry and texture bindings in base.
            if isinstance(data.get('base'), dict):
                base = data['base']
                data = {**data, **base, 'textures':{**data.get('textures', {}), **base.get('textures', {})}}
            if elements is None:
                elements = self.elements(data)
            textures = {**data.get('textures', {}), **textures}
            parent = data.get('parent')
            rid = identifier(parent) if parent else None
        return elements or [], textures

    def elements(self, data):
        loader = data.get('loader')
        if loader == 'stardewcraft:crop_geometry':
            return [{'_quad':q, 'texture':'#crop'} for q in data.get('quads', [])]
        if loader == 'stardewcraft:geometry':
            return [*data['parts'], *({'_quad':q['vertices'], 'texture':q['texture']}
                                     for q in data.get('quads', []))]
        if loader != 'neoforge:composite':
            return data.get('elements')
        parts = []
        for name, child in data.get('children', {}).items():
            if not isinstance(child,dict) or data.get('visibility', {}).get(name) is False:
                continue
            inherited, bindings = self.model(identifier(child['parent'])) if child.get('parent') else ([], {})
            local = {**bindings, **data.get('textures',{}), **child.get('textures',{})}
            authored = self.elements(child)
            for element in inherited if authored is None else authored:
                parts.append({**element, '_textures':{**local, **element.get('_textures',{})}})
        return parts

    @lru_cache(maxsize=8192)
    def representative(self, key):
        if key.startswith('model/'):
            return PREFIX + self.rows[key]['id']
        rid = self.rows[key]['id']
        item_id = PREFIX + 'item/' + rid
        refs = self.refs[key]
        if self.model(item_id)[0]:
            return item_id
        for ref in refs:
            if self.model(ref)[0]:
                return ref
        return refs[0] if refs else None

    @lru_cache(maxsize=512)
    def components(self, key):
        if key in self.geo or key in self.native or key in self.helpers:
            return []
        if key not in self.refs:
            return [(self.representative(key),0,0,(0,0,0))]
        rid = self.rows[key]['id']
        state = json.loads(self.read('blockstates', PREFIX+rid, '.json'))
        if rid in self.scenes:
            return self.scenes[rid]
        layout = self.layouts.get(rid)
        if layout:
            base, cells = layout
            layers = []
            for x,y,z,overrides in cells:
                props = {**base,**overrides}
                for app in applications(state,props):
                    layers.append(layer(app,(x*16,y*16,z*16)))
            if layers:
                return layers

        variants = state.get('variants', {})
        if rid.endswith('_sapling') and 'age=3,half=upper' in variants:
            return [layer(variants['age=3,half='+half],(0,y,0)) for half,y in [('lower',0),('upper',16)]]
        primary = self.representative(key)
        if primary and primary.startswith(PREFIX+'item/'):
            return [(primary,0,0,(0,0,0))]
        if variants:
            # Inspect the mature plant, rather than a nearly invisible seed quad.
            def priority(k):
                stage = re.search(r'(?:^|,)growth_stage=(\d+)',k)
                age = re.search(r'(?:^|,)age=(\d+)',k)
                return (-(int(stage[1]) if stage else 0), -(int(age[1]) if age else 0), rank(k))
            for condition in sorted(variants,key=priority):
                app = layer(variants[condition])
                if self.model(app[0])[0] and not app[0].endswith('_particle'):
                    return [app]
            return []
        choices = {}
        for part in state.get('multipart', []):
            gather(part.get('when', {}),choices)
        values = {k:default_value(k,v) for k,v in choices.items()}
        return [layer(app) for app in applications(state, values)]

    def icon(self, key):
        if key not in self.refs:
            return None
        raw = self.read('models', PREFIX + 'item/' + self.rows[key]['id'], '.json')
        if not raw:
            return None
        data = json.loads(raw)
        gui = data.get('perspectives', {}).get('gui', data)
        parent = gui.get('parent')
        inherited = self.model(identifier(parent))[1] if parent else {}
        tex = {**inherited, **data.get('textures', {}), **gui.get('textures', {})}.get('layer0')
        return self.read('textures', tex, '.png') if tex and not tex.startswith('#') else None

    def snapshot(self, key):
        row = dict(self.rows[key])
        models = list(dict.fromkeys(part[0] for part in self.components(key)))
        if key in self.geo:
            row['native_model'] = str(self.geo[key][0].relative_to(ROOT))
        if key in self.native:
            row['native_model'] = str(self.native[key].relative_to(ROOT))
        row['preview_model'] = row.get('native_model') or next(iter(models), None)
        if len(models) > 1:
            row['preview_parts'] = models
        if key in self.refs:
            row['blockstate_models'] = self.refs[key]
        return row


def model_refs(apps):
    return [identifier(a['model']) for a in (apps if isinstance(apps, list) else [apps]) if isinstance(a, dict) and 'model' in a]


def rank(condition):
    # Normal orientation and default appearance, while avoiding helper cells.
    return (any(x in condition for x in ('extension', 'invisible', 'dyed=true')),
            -sum(x in condition for x in ('=north', '=main', '=lower', '=false', '=0', '=bottom', '=y')))

def gather(condition, choices):
    for prop, pattern in condition.items():
        if prop in ('OR','AND'):
            for nested in pattern:
                gather(nested,choices)
        else:
            choices.setdefault(prop,set()).update(str(pattern).lower().lstrip('!').split('|'))


def default_value(prop, options):
    for value in ('main','north','lower','bottom','original','normal','spring','false','0','y','none'):
        if value in options:
            return value
    return sorted(options)[0]


def matches(condition, values):
    for prop, pattern in condition.items():
        if prop in ('OR','AND'):
            combine = any if prop=='OR' else all
            if not combine(matches(x,values) for x in pattern):
                return False
        else:
            rule = str(pattern).lower()
            found = values.get(prop) in rule.lstrip('!').split('|')
            if found == rule.startswith('!'):
                return False
    return True

def applications(state, props):
    if 'variants' in state:
        for rule, app in state['variants'].items():
            if matches(dict(field.split('=',1) for field in rule.split(',') if field), props):
                return [app]
        return []
    return [part['apply'] for part in state.get('multipart',[]) if matches(part.get('when',{}),props)]


def layer(app, offset=(0,0,0)):
    if isinstance(app,list):
        app = app[0]
    return identifier(app['model']), app.get('x',0), app.get('y',0), offset

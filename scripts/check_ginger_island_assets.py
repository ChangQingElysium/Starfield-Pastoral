#!/usr/bin/env python3
"""Check packaged Ginger Island resources without reading local authoring assets."""
import argparse
import json
import math
import itertools
from pathlib import Path
import re
import struct


def validate_resource_location(identifier):
    assert re.fullmatch(r'[a-z0-9_.-]+:[a-z0-9/._-]+', identifier), \
        f'Invalid Minecraft resource location: {identifier}'
    namespace, name = identifier.split(':', 1)
    assert all(part not in ('', '.', '..') for part in name.split('/')), \
        f'Invalid Minecraft resource path: {identifier}'
    return namespace, name


def resource_path(root, kind, identifier, suffix, directory_names=None):
    """Require the exact directory spelling used by Minecraft's pack scanner.

    Path.exists/read_bytes silently accept different case on common macOS
    volumes. PathPackResources.listPath instead enumerates the physical names
    and ignores names which cannot form a ResourceLocation.
    """
    namespace, name = validate_resource_location(identifier)
    cache = directory_names if directory_names is not None else {}
    path = root
    for part in ['assets', namespace, *kind.split('/'), *(name + suffix).split('/')]:
        if path not in cache:
            cache[path] = {entry.name for entry in path.iterdir()} if path.is_dir() else set()
        if part not in cache[path]:
            other_case = sorted(entry for entry in cache[path] if entry.lower() == part.lower())
            assert not other_case, f'Resource filename case mismatch: {path / part}; actual {other_case}'
            raise AssertionError(f'Missing resource path: {path / part}')
        path /= part
    return path


def check(root, translations=False):
    manifest = json.loads((root / 'data/stardewcraft/ginger_island/assets.json').read_text())
    by_id = {asset['id']: asset for asset in manifest['blocks']}
    inventory = json.loads((root / 'data/stardewcraft/ginger_island/inventory_forms.json').read_text())
    assert set(inventory.values()) <= {'furniture', 'furniture_painting', 'carpet', 'utility', 'building', 'hidden'}
    retired = set(json.loads((root / 'data/stardewcraft/deco/map_only_blocks.json').read_text()))
    assert inventory.keys() <= by_id.keys() and not inventory.keys() & retired
    ids = set(); models = {}; images = set(); directory_names = {}

    def resource(kind, identifier, suffix):
        return resource_path(root, kind, identifier, suffix, directory_names)

    def image(identifier):
        if identifier in images: return
        validate_resource_location(identifier)
        if identifier.startswith('minecraft:'):
            images.add(identifier)
            return  # Supplied by the vanilla client resource pack.
        path = resource('textures', identifier, '.png')
        data = path.read_bytes()
        assert data[:8] == b'\x89PNG\r\n\x1a\n', f'Invalid PNG: {path}'
        assert all(struct.unpack('>II', data[16:24])), f'Empty texture: {path}'
        width, height = struct.unpack('>II', data[16:24])
        metadata = Path(str(path) + '.mcmeta')
        if metadata.exists():
            animation = json.loads(metadata.read_text()).get('animation')
            if animation is not None:
                fw = animation.get('width', width if 'height' in animation else min(width, height))
                fh = animation.get('height', height if 'width' in animation else min(width, height))
                assert fw > 0 and fh > 0 and width % fw == height % fh == 0, f'Invalid animation frame size: {path}'
                frames = width // fw * (height // fh)
                assert animation.get('frametime', 1) > 0, f'Invalid animation timing: {path}'
                for frame in animation.get('frames', []):
                    index = frame if isinstance(frame, int) else frame['index']
                    assert 0 <= index < frames, f'Invalid animation frame: {path}/{index}'
        images.add(identifier)

    def texture(name, bindings):
        visited = set()
        while name.startswith('#'):
            assert name not in visited, f'Texture cycle: {name}'
            visited.add(name); name = bindings[name[1:]]
        image(name)

    def inspect(data, identifier):
        inherited = model(data['parent']) if data.get('parent') else {}
        bindings = {**inherited, **data.get('textures', {})}
        assert 'particle' in bindings, f'Missing particle: {identifier}'
        texture(bindings['particle'], bindings)
        for name in bindings.values(): texture(name, bindings)
        for part in data.get('parts', []) + data.get('elements', []):
            if 'elements' in data:
                assert all(-16 <= v <= 32 for v in part['from'] + part['to']), f'Java model coordinates out of range: {identifier}'
            for face in part.get('faces', {}).values(): texture(face['texture'], bindings)
        for quad in data.get('quads', []):
            texture(quad['texture'], bindings)
            vertices = quad['vertices']
            assert len(vertices) == 20 and all(math.isfinite(v) for v in vertices), f'Invalid imported quad: {identifier}'
            assert all(0 <= vertices[start + axis] <= 1 for start in (0, 5, 10, 15) for axis in (3, 4)), \
                f'Imported quad UV is outside its texture: {identifier}'
            a, b, c = [vertices[start:start+3] for start in (0, 5, 10)]
            ab, ac = [b[i]-a[i] for i in range(3)], [c[i]-a[i] for i in range(3)]
            normal = [ab[1]*ac[2]-ab[2]*ac[1], ab[2]*ac[0]-ab[0]*ac[2], ab[0]*ac[1]-ab[1]*ac[0]]
            assert sum(v*v for v in normal) > 1e-14, f'Degenerate imported quad: {identifier}'
            assert isinstance(quad.get('tintindex', -1), int) and quad.get('tintindex', -1) >= -1, \
                f'Invalid imported quad tint: {identifier}'
        for key, child in data.get('children', {}).items():
            if isinstance(child, str): model(child)
            else: inspect(child, identifier + '/child/' + key)
        collision = data.get('stardewcraft:collision')
        if collision and collision['mode'] == 'custom':
            boxes = collision['boxes']
            assert 0 < len(boxes) <= 48, f'Collision budget: {identifier}'
            if collision.get('policy') == 'aabb': assert len(boxes) == 1
            for box in boxes:
                assert len(box['from']) == len(box['to']) == 3
                assert all(math.isfinite(x) for x in box['from'] + box['to'])
                assert all(a < b for a, b in zip(box['from'], box['to']))
        models[identifier] = bindings
        return bindings

    def model(identifier):
        if identifier in models: return models[identifier]
        validate_resource_location(identifier)
        if identifier.startswith('minecraft:'): return {}
        return inspect(json.loads(resource('models', identifier, '.json').read_text()), identifier)

    for asset in manifest['blocks']:
        identifier = asset['id']
        assert identifier not in ids, f'Duplicate block: {identifier}'
        ids.add(identifier)
        assert asset.get('placement_mode') in {'floor', 'wall', 'cliff_palm', 'ceiling'}, \
            f'Unreviewed manual attachment: {identifier}'
        assert (asset.get('retired') and asset['type'] == 'hidden') or asset['type'] in {'building', 'furniture', 'furniture_painting', 'carpet', 'utility',
                                 'forage', 'natural_ground', 'natural_rock', 'natural_grass',
                                 'natural_flower', 'natural_aquatic'}, f'Invalid catalog category: {identifier}'
        model(asset['model'])
        states = json.loads(resource('blockstates', 'stardewcraft:' + identifier, '.json').read_text())
        def visit(value):
            if isinstance(value, list):
                for child in value: visit(child)
            elif isinstance(value, dict):
                if 'model' in value: model(value['model'])
                for child in value.values(): visit(child)
        visit(states)
        if asset['kind'] in {'jungle_torch', 'altar_torch', 'puzzle_brazier'}:
            lit_model = asset['model'].replace('_unlit', '_lit') if asset['kind'] == 'altar_torch' else asset['model'] + '_lit'
            for direction, part, lit in itertools.product(('north', 'east', 'south', 'west'), ('main', 'extension'), ('false', 'true')):
                key = f'facing={direction},part={part},lit={lit}'
                expected = asset['model'] + '_extension' if part == 'extension' else lit_model if lit == 'true' else asset['model']
                assert states['variants'][key]['model'] == expected, f'Unbound island flame state: {identifier}/{key}'
            dark = json.loads(resource('models', asset['model'], '.json').read_text())
            bright = json.loads(resource('models', lit_model, '.json').read_text())
            assert bright['stardewcraft:collision'] == dark['stardewcraft:collision'], f'Fire must not expand collision: {identifier}'
            fire = bright if asset['kind'] == 'altar_torch' else bright['children']['flame']
            planes = fire['elements'][-2:]
            for plane in planes:
                assert len(plane['faces']) == 2 and plane.get('neoforge_data', {}).get('block_light') == 15, f'Fire needs two fullbright double-sided planes: {identifier}'
            texture_id = fire['textures']['2']
            assert struct.unpack('>II', resource('textures', texture_id, '.png').read_bytes()[16:24]) == (64, 256)
            animation = json.loads(resource('textures', texture_id, '.png.mcmeta').read_text())['animation']
            assert animation['frames'] == [0, 1, 2, 3] and animation['frametime'] == (2 if asset['kind'] == 'jungle_torch' else 1), f'Wrong source fire rhythm: {identifier}'
        if identifier == 'ginger_pirate_cove_rowboat':
            for afloat, direction, part in itertools.product(('false', 'true'), ('north', 'east', 'south', 'west'), ('main', 'extension')):
                key = f'afloat={afloat},facing={direction},part={part}'
                suffix = '_extension' if part == 'extension' else '_afloat' if afloat == 'true' else ''
                assert states['variants'][key]['model'] == asset['model'] + suffix, f'Unbound rowboat placement: {key}'
        if asset.get('state_property'):
            prop = asset['state_property']
            assert asset['kind'] == 'state_decor' and len(asset['state_models']) >= 2
            assert asset.get('state_role') in {'appearance', 'interaction', 'progress', 'environment'}, \
                f'Unreviewed state role: {identifier}'
            for value, state_model in asset['state_models'].items():
                for direction in ('north', 'east', 'south', 'west'):
                    variant = f'facing={direction},part=main,{prop}={value}'
                    if identifier == 'ginger_north_cliff_block':
                        variant = f'{prop}={value}'
                    elif identifier.startswith('ginger_north_cliff_'):
                        variant += ',half=bottom'
                    if identifier == 'ginger_gourmand_hanging_globe':
                        variant += ',pulse=0'
                    assert states['variants'][variant]['model'] == state_model, f'Unbound visual state: {identifier}/{variant}'
                    if identifier.startswith('ginger_north_cliff_') and identifier != 'ginger_north_cliff_block':
                        upper_id = states['variants'][variant.replace('half=bottom', 'half=top')]['model']
                        bottom = json.loads(resource('models', state_model, '.json').read_text())
                        upper = json.loads(resource('models', upper_id, '.json').read_text())
                        assert bottom['textures'] == upper['textures'], 'Upper rock changed materials'
                        for low, high in zip(bottom['elements'], upper['elements']):
                            assert high['from'] == [low['from'][0], 16-low['to'][1], low['from'][2]], upper_id
                            assert high['to'] == [low['to'][0], 16-low['from'][1], low['to'][2]], upper_id
        if identifier == 'ginger_gourmand_hanging_globe':
            # Both rhythms belong to one size family; every internal state still needs a model.
            for direction, part, size, pulse in itertools.product(
                    ('north', 'east', 'south', 'west'), ('main', 'extension'), range(6), range(2)):
                base = asset['state_models'].get(str(size), asset['model'])
                expected = ('stardewcraft:block/ginger_island/gourmand_hanging_cord' if part == 'extension'
                            else base + ('_pulse1' if pulse else ''))
                key = f'facing={direction},part={part},variant={size},pulse={pulse}'
                assert states['variants'][key]['model'] == expected, f'Unbound hanging light rhythm: {key}'
                if part == 'main' and pulse:
                    child = json.loads(resource('models', expected, '.json').read_text())
                    assert child['parent'] == base, f'Rhythm must preserve size geometry: {expected}'
        if asset['kind'] in {'volcano_floor', 'caldera_floor'}:
            assert 1 <= asset.get('variant_count', 0) <= 6, f'Invalid ground choices: {identifier}'
        if asset.get('catalog_owner'):
            owner = by_id[asset['catalog_owner']]
            assert owner['id'] != identifier and 'catalog_owner' not in owner
            assert asset['kind'] == 'decor' and owner['kind'] == 'state_decor'
            assert asset['type'] == owner['type']
            assert asset['canonical_state'].keys() == {owner['state_property']}
            assert asset['canonical_state'][owner['state_property']] in owner['state_models']
        else:
            assert 'canonical_state' not in asset, f'Alias state has no catalog owner: {identifier}'
        if identifier in inventory:
            model('stardewcraft:item/' + identifier)
        loot = root / f'data/stardewcraft/loot_table/blocks/{identifier}.json'
        if asset['kind'] != 'cooled_lava': assert loot.exists(), f'Missing loot: {identifier}'
        if identifier not in inventory and loot.exists():
            assert not json.loads(loot.read_text())['pools'], f'Scene block has item loot: {identifier}'
        if identifier == 'ginger_resort_umbrella_coral' and identifier in inventory:
            functions = json.loads(loot.read_text())['pools'][0]['entries'][0].get('functions', [])
            assert {'function': 'minecraft:copy_state', 'block': 'stardewcraft:' + identifier,
                    'properties': ['variant']} in functions, f'Dropped visual variant lost: {identifier}'
    # Client-registered additional models: world wall rendering uses all twelve
    # phase/variation cells; inventory keeps the ordinary native block model.
    for family in ('volcano', 'caldera'):
        identifier = 'stardewcraft:block/ginger_island/' + family + '_wall_phases'
        bindings = model(identifier)
        texture_id = 'stardewcraft:block/ginger_island/' + family + '/' + family + '_wall_phases'
        particle_id = 'stardewcraft:block/ginger_island/' + family + '/' + family + '_wall_particle'
        assert bindings['all'] == texture_id and bindings['particle'] == particle_id, \
            f'Wall phases use the wrong material: {identifier}'
        assert struct.unpack('>II', resource('textures', texture_id, '.png').read_bytes()[16:24]) == (192, 16), \
            f'Wall phase atlas has wrong dimensions: {texture_id}'
    aliases = {'stardewcraft:' + a['id'] for a in manifest['blocks'] if a.get('catalog_owner') and a['id'] in inventory}
    alias_tag = root / 'data/stardewcraft/tags/item/ginger_island_legacy_aliases.json'
    assert set(json.loads(alias_tag.read_text())['values']) == aliases, 'JEI aliases disagree with catalog metadata'
    hidden = json.loads((root / 'data/stardewcraft/tags/item/hidden.json').read_text())
    assert '#stardewcraft:ginger_island_legacy_aliases' in hidden['values']
    # Whole-column progress keeps its old ruined foot; the legacy leaf ID keeps
    # its original lower pivot. This is a resource binding, not a save rewrite.
    column = by_id['ginger_resort_ruined_column']
    assert column['state_role'] == 'progress' and column['state_property'] == 'repaired'
    assert set(column['state_models']) == {'false', 'true'}
    for state, height in [('false', 32), ('true', 48)]:
        data = json.loads(resource('models', column['state_models'][state], '.json').read_text())
        boxes = data['stardewcraft:collision']['boxes']
        assert min(b['from'][1] for b in boxes) == 0 and max(b['to'][1] for b in boxes) == height
    for canonical, count in [('ginger_palm_wall_ornament_left', 2), ('ginger_island_starfish_gold', 4)]:
        owner = by_id[canonical]
        assert owner['state_role'] == 'appearance' and set(owner['state_models']) == {str(i) for i in range(count)}
    # Functional regression: one owner reserves each whole roof, while an
    # umbrella leaves enough headroom for standing and the initial chair teleport.
    def read_model(identifier):
        return json.loads(resource('models', identifier, '.json').read_text())

    def cells(boxes):
        result = {(0, 0, 0)}
        for box in boxes:
            result.update(itertools.product(*[range(math.floor(box['from'][a] / 16 + 1e-7),
                                                      math.ceil(box['to'][a] / 16 - 1e-7)) for a in range(3)]))
        return result

    def intersects(a, b):
        return all(a['from'][i] < b['to'][i] - 1e-7 and b['from'][i] < a['to'][i] - 1e-7
                   for i in range(3))

    for asset in manifest['blocks']:
        if not asset.get('passable'): continue
        for identifier in asset.get('state_models', {'default': asset['model']}).values():
            data = read_model(identifier)
            profile = data['stardewcraft:collision']
            assert len(profile['boxes']) == 1 and cells(profile['boxes']) == {(0, 0, 0)}, \
                'Herb leaf crowns must not reserve building cells'
            if asset.get('placement_mode') == 'ceiling':
                assert asset['id'] == 'ginger_gourmand_hanging_globe'
                assert data['render_type'] == 'minecraft:cutout'
                # A passable hanging light is not a plant rooted at floor Y=0.
                continue
            assert data['stardewcraft:plant_root']['foliage_reserves_cells'] is False
            b = profile['boxes'][0]
            assert b['from'][1] == 0 and b['to'][1] <= 12
            assert all(0 <= b['from'][a] < b['to'][a] <= 16 for a in (0, 2))
    walnut = by_id['ginger_golden_walnut_bush_rework']
    assert walnut['state_role'] == 'appearance' and set(walnut['state_models']) == {'0', '1'}
    ripe, empty = [read_model(walnut['state_models'][state]) for state in ('0', '1')]
    assert len(ripe['parts']) == len(empty['parts']) + 10 and len(empty['parts']) == 27
    assert ripe['textures'] == empty['textures'] and ripe['parts'][10:] == empty['parts']
    assert 'ginger_golden_walnut_bush_empty' not in ids
    canvas = by_id['ginger_field_office_canvas_floor']
    assert canvas['kind'] == 'cube'
    faces = read_model(canvas['model'])['elements'][0]['faces']
    assert all(face.get('cullface') == side for side, face in faces.items())
    shrine_cells = set()
    for identifier in by_id['ginger_gem_shrine_assembly']['state_models'].values():
        data = read_model(identifier)
        assert data['stardewcraft:placement']['offset_pixels'] == [-8, 0, 0]
        shrine_cells.update(cells(data['stardewcraft:collision']['boxes']))
    assert { (x, z) for x, y, z in shrine_cells } == set(itertools.product(range(-1, 2), repeat=2))

    for name in ('resort_roof', 'captain_cabin_shell', 'island_shipwreck', 'birdie_hut',
                 'mermaid_performance_rock', 'dig_ammonite_relief'):
        retired = 'ginger_' + name
        assert retired not in ids
        assert not (root / f'assets/stardewcraft/models/item/{retired}.json').exists()
        assert not (root / f'data/stardewcraft/loot_table/blocks/{retired}.json').exists()
        assert not list((root / 'assets/stardewcraft/models/block/ginger_island').glob(name + '*.json'))
    assert 'ginger_pirate_dartboard' not in ids
    board = root / 'assets/stardewcraft/blockstates/pirate_cove_dartboard.json'
    board_models = {v['model'] for v in json.loads(board.read_text())['variants'].values()}
    assert board_models == {'stardewcraft:block/ginger_island/pirate_dartboard',
                            'stardewcraft:block/ginger_island/pirate_dartboard_extension'}
    for board_model in board_models:
        read_model(board_model)
    for effect in ('death', 'thruster'):
        image('stardewcraft:block/ginger_island/dwarvish_sentry_' + effect)
    for suffix in ('high', 'low', 'mid', 'ridge', 'wide_crown'):
        old = 'ginger_resort_tile_roof_' + suffix
        assert old not in ids, f'Roof component registered separately: {old}'
        assert not (root / f'assets/stardewcraft/blockstates/{old}.json').exists()
        assert not (root / f'assets/stardewcraft/models/item/{old}.json').exists()
        assert not (root / f'data/stardewcraft/loot_table/blocks/{old}.json').exists()
    umbrella = next(a for a in manifest['blocks'] if a['id'] == 'ginger_resort_umbrella_coral')
    chair = read_model('stardewcraft:block/ginger_island/resort_beach_chair')
    chair_profile = chair['stardewcraft:collision']
    assert chair_profile['policy'] == 'compound_seat_back' and len(chair_profile['boxes']) == 6
    assert not any(all(b['from'][i] <= p < b['to'][i] for i,p in enumerate((8,24,8)))
                   for b in chair_profile['boxes']), 'Chair head space is blocked'
    assert cells(chair_profile['boxes']) == {(0,y,z) for y in (0,1) for z in (0,1)}, \
        'Half-pixel crossbar tips must not claim adjacent chair columns'
    for identifier in umbrella['state_models'].values():
        data = read_model(identifier)
        profile = data['stardewcraft:collision']
        assert profile['policy'] == 'compound_umbrella' and len(profile['boxes']) == 3
        assert len(cells(profile['boxes'])) == 11
        base, shaft, canopy = profile['boxes']
        # Preserve source positions: chair (25,61), umbrella (24,62). The
        # umbrella MAIN is one block above the foot surface / chair MAIN.
        moved_chair = [{side: [v + (16, -16, -16)[a] for a, v in enumerate(box[side])]
                       for side in ('from', 'to')} for box in chair_profile['boxes']]
        chair_cells = {(x + 1, y - 1, z - 1) for x, y, z in cells(chair_profile['boxes'])}
        assert not chair_cells & cells(profile['boxes']), 'Source chair/umbrella owners intersect'
        assert not any(intersects(c, b) for c in moved_chair for b in profile['boxes']), 'Source chair and umbrella physically intersect'
        assert shaft['to'][0] - shaft['from'][0] <= 2 and shaft['to'][2] - shaft['from'][2] <= 2
        # MAIN is one block above the foot surface; ChairBlock initially
        # teleports a 1.8-block player to its registered 9/16 seat height.
        assert 1 + canopy['from'][1] / 16 > 1.8 + 9 / 16
        assert base['to'][1] < 0
        for x, z in ((8, -8), (8, 24), (-8, 8), (24, 8)):
            for foot_y in (-16, -7, -16.6):  # standing, initial seat, steady rider
                player = {'from': [x - 4.8, foot_y, z - 4.8],
                          'to': [x + 4.8, foot_y + 28.8, z + 4.8]}
                assert not any(intersects(player, b) for b in profile['boxes']), 'Umbrella blocks a user position'
    withdrawn = 'ginger_resort_changing_booths'
    assert withdrawn not in ids, 'Withdrawn whole changing room must not become a block/item again'
    for kind, name in (('blockstates', withdrawn), ('models/item', withdrawn),
                       ('models/block/ginger_island', 'resort_changing_booths'),
                       ('models/block/ginger_island', 'resort_changing_booths_extension')):
        assert not (root / f'assets/stardewcraft/{kind}/{name}.json').exists()
    assert not (root / f'data/stardewcraft/loot_table/blocks/{withdrawn}.json').exists()
    assert 'ginger_resort_changing_entry' in ids, 'Keep the approved independently buildable entrance'
    entrance = read_model('stardewcraft:block/ginger_island/resort_changing_entry')
    entrance_boxes = entrance['stardewcraft:collision']['boxes']
    entrance_cells = cells(entrance_boxes)
    assert entrance_cells == {(0, 0, 0), (0, 1, 0)}, 'Door trim must not reserve neighbouring native wall cells'
    assert len(entrance_boxes) == 6 and entrance['stardewcraft:collision']['policy'] == 'compound_door_frame'
    for z in range(-6, 23):
        player = {'from': [3.2, 1, z - 4.8], 'to': [12.8, 29.8, z + 4.8]}
        assert not any(intersects(player, b) for b in entrance_boxes), 'Entrance blocks a 0.6x1.8 player'
    # Two separately placed doors can share ordinary block-built outside and
    # dividing walls. Their decorative visual overhang never reserves those walls.
    left = entrance_cells
    right = {(x + 2, y, z) for x, y, z in entrance_cells}
    wood_walls = {(x, y, z) for x in (-1, 1, 3) for y in (0, 1) for z in (0, 1)}
    assert not (left & right or left & wood_walls or right & wood_walls)
    if 'ginger_south_palm' in ids:
        palm = next(a for a in manifest['blocks'] if a['id'] == 'ginger_south_palm')
        assert palm['state_property'] == 'variant' and set(palm['state_models']) == {'0', '1', '2', '3'}
        assert palm.get('retired') and palm['type'] == 'hidden'
        for model_id in palm['state_models'].values():
            data = read_model(model_id)
            assert data['parent'] == 'stardewcraft:block/wood/palm_log'
            assert data['stardewcraft:collision']['boxes'] == [{'from': [0, 0, 0], 'to': [16, 16, 16]}]
            assert 'children' not in data, 'Retired palm must never retain whole-tree art'
        for name in ('south_palm_ground', 'coconut_palm', 'resort_young_palm'):
            assert 'ginger_' + name not in ids, 'Palm visual state registered independently'
            for p in (root / f'assets/stardewcraft/blockstates/ginger_{name}.json',
                      root / f'assets/stardewcraft/models/item/ginger_{name}.json',
                      root / f'data/stardewcraft/loot_table/blocks/ginger_{name}.json'):
                assert not p.exists(), 'Palm model component must not have its own item/block/loot'
        cliff = next(a for a in manifest['blocks'] if a['id'] == 'ginger_south_palm_cliff')
        assert cliff['kind'] == 'decor' and cliff['placement_mode'] == 'wall'
        collision = read_model(cliff['model'])['stardewcraft:collision']
        assert collision['policy'] == 'compound_cliff_palm_trunk' and len(collision['boxes']) == 6
        assert all(0 <= b['from'][0] < b['to'][0] <= 32 for b in collision['boxes'])
    # Fitted placement is internal save metadata, not a second inventory item.
    for stem, width, height in [('qi_computer_desk', 80, 50), ('qi_challenge_board', 32, 48)]:
        identifier = 'stardewcraft:ginger_' + stem
        model = read_model('stardewcraft:block/ginger_island/' + stem)
        assert model['loader'] == 'neoforge:composite'
        bounds = model['stardewcraft:collision']['boxes']
        assert len(bounds) == 1 and bounds[0]['from'][:2] == [0, 0]
        assert bounds[0]['to'] == [width, height, 16] and 0 <= bounds[0]['from'][2] < 1
        bindings = json.loads((root / 'assets/stardewcraft/blockstates' / ('ginger_' + stem + '.json')).read_text())['variants']
        assert len(bindings) == 16
        for facing in ('north', 'east', 'south', 'west'):
            for fitted in ('false', 'true'):
                expected = stem + ('_legacy' if fitted == 'false' else '')
                assert bindings[f'facing={facing},part=main,fitted={fitted}']['model'].endswith('/' + expected)
                assert bindings[f'facing={facing},part=extension,fitted={fitted}']['model'].endswith('/' + stem + '_extension')
        assert identifier in json.loads((root / 'data/minecraft/tags/block/mineable/pickaxe.json').read_text())['values']
        assert 'ginger_' + stem + '_legacy' not in ids
    if translations:
        languages = list((root / 'assets/stardewcraft/lang').glob('*.json'))
        assert len(languages) == 12
        for path in languages:
            lang = json.loads(path.read_text())
            assert 'block.stardewcraft.ginger_resort_changing_booths' not in lang
            for identifier in ids:
                key = 'block.stardewcraft.' + identifier
                assert key in lang and lang[key].strip(), f'Missing name: {path.name}/{key}'
    print(f'OK: {len(ids)} block registrations, {len(models)} referenced models, {len(images)} textures; simplified collision profiles valid')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--resource-root', type=Path, default=Path(__file__).resolve().parents[1] / 'src/main/resources')
    parser.add_argument('--translations', action='store_true')
    args = parser.parse_args()
    check(args.resource_root, True)

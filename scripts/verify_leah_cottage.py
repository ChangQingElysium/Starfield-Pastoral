"""Check the shipped LeahHouse placement, interaction and scene bindings without authoring inputs."""
import json
import re
from pathlib import Path

RES = Path(__file__).resolve().parents[1] / 'src/main/resources'
DATA = RES / 'data/stardewcraft'
ART = RES / 'assets/stardewcraft'


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def verify():
    plan = read(DATA / 'interiors/leah_cottage.json')
    shapes = read(DATA / 'interiors/leah_pieces.json')
    variants = read(ART / 'blockstates/leah_cottage.json')['variants']
    assert set(variants) == {f'piece={i}' for i in range(len(shapes))}
    cells = {}
    pairs = []
    for x, y, z, before, after in plan['cells']:
        pos = (x - 90, y + 38, z + 45)
        assert pos not in cells and plan['original'][before]
        target = cells[pos] = plan['targets'][after]
        if isinstance(target, list):
            day, night = target
            assert 0 <= day < len(shapes) and 0 <= night < len(shapes), pos
            assert shapes[day][1] == shapes[night][1], pos
            if day != night:
                pairs.append(pos)
    # Two floor panels at the original north window, four per double window and two at the transom.
    sun = {(-86, 37, 45), (-86, 37, 46), (-83, 37, 51), (-82, 37, 51)}
    sun.update((x, 37, z) for x in (-90, -89) for z in (49, 50))
    sun.update((x, 37, z) for x in (-78, -77) for z in (55, 56))
    # Reflected daylight reuses the identical model. Only projected floor panels change UV.
    bounce = {pos for pos in pairs if variants[f'piece={cells[pos][0]}'] == variants[f'piece={cells[pos][1]}']
              and pos[1] in (37, 42, 43)}
    assert len(bounce) == 23 and not (bounce & sun)
    assert {pos for pos in pairs if pos[1] == 37} - bounce == sun
    assert len(pairs) == 22 + len(sun) + len(bounce)
    for pos in pairs:
        day, night = cells[pos]
        assert (shapes[day][0], shapes[night][0]) == ((0, 0) if pos in sun else (15, 0)), pos
    for pos in sun:
        surfaces = []
        for state in cells[pos]:
            name = variants[f'piece={state}']['model'].removeprefix('stardewcraft:')
            parts = read(ART / 'models' / (name + '.json'))['elements']
            surfaces.append([part['faces']['up']['uv'] for part in parts if 'up' in part['faces']])
        assert len(surfaces[0]) == len(surfaces[1]) == 1 and surfaces[0] != surfaces[1], pos
    # Back the thin panels in the outside cell. Leaving dirt here renders two coplanar faces.
    walls = [(-91, z) for z in range(45, 52)] + [(-74, z) for z in range(45, 57)]
    walls += [(x, 44) for x in range(-90, -74)] + [(x, 52) for x in range(-90, -83)]
    walls += [(-81, z) for z in range(52, 57)] + [(x, 57) for x in range(-80, -74)]
    for x, z in walls:
        for y in range(38, 42):
            day, night = cells[x, y, z]
            assert shapes[day][1] and shapes[night][1], (x, y, z)
    for x in (-83, -82):
        for y, z in ((38, 53), (64, 51)):
            assert (x, y, z) not in cells and (x, y + 1, z) not in cells
        assert (x, 40, 53) in pairs and (x, 66, 51) in cells
    assert (-77, 38, 52) not in cells and (-75, 38, 54) not in cells
    for i in range(8):
        assert cells[-78 - i % 2, 38 + i // 2, 45] == f'hearth_{i}'
    routes = read(DATA / 'npc/events/npc_route_points.json')['points']
    schedule = (DATA / 'npc/schedules/leah.json').read_text(encoding='utf-8')
    points = set(re.findall(r'leahhouse @(\w+)', schedule))
    assert points == {'leah_house_sleep', 'leah_house_easel', 'leah_cottage_books',
                      'leah_cottage_sculpt', 'leah_cottage_shelf', 'leah_cottage_table',
                      'leah_green_rain_cottage'}
    room, = [r for r in read(DATA / 'locations/fixed_interiors.json')['regions'] if r['id'] == 'leah_cottage']
    for key in points | {'leahhouse_indoor_entry', 'leahhouse_indoor_exit'}:
        point = routes[key]
        assert point['indoor'] and all(room['min'][i] <= point[k] < room['max'][i] + 1
                                       for i, k in enumerate('xyz')), key
    for key, z in [('leahhouse_indoor_entry', 51), ('leahhouse_indoor_exit', 52)]:
        assert [routes[key][k] for k in 'xyz'] == [-83, 38, z], key
    for event in ('carving', 'phone', 'online_shop'):
        scene = read(DATA / f'cutscene_events/leah_{event}.json')
        assert scene['trigger']['location'] == room['id']
        present, = [p for p in scene['preconditions'] if p['type'] == 'npc_present' and p['npc'] == 'leah']
        for bounds in (scene['trigger'], present):
            assert bounds['area_min'] == room['min'] and bounds['area_max'] == room['max'], event
    bed = routes['leah_house_sleep']
    foot = bed['x'], bed['y'], bed['z']
    assert cells[foot] == 'bed' and cells[foot[0], foot[1], foot[2] - 1] == 'bed_head'
    spawn = read(DATA / 'npc/events/default_spawns.json')['spawns']['leah']
    assert all(spawn[k] == routes[spawn['point']][k] for k in 'xyz')
    assert not (DATA / 'map_interactions/leah_house_2.json').exists()  # Stacked paintings stay decorative.
    for i, x, z in [(1, -85, 45), (3, -83, 45), (4, -82, 45), (5, -87, 50)]:
        trigger = read(DATA / f'map_interactions/leah_house_{i}.json')['trigger']
        assert trigger['boxes'] == [{'min': [x, 38, z], 'max': [x, 39, z]}]
        for y in (38, 39):
            assert shapes[cells[x, y, z][0]][1], (i, x, y, z)
    phone = read(DATA / 'map_interactions/leah_house_6.json')['trigger']['positions'][0]
    assert cells[tuple(phone)] == 'phone'
    for event, pos in [('phone', phone), ('online_shop', [-77, 39, 53])]:
        commands = read(DATA / f'cutscene_events/leah_{event}.json')['commands']
        prop, = [c for c in commands if c['cmd'] == 'temporary_block']
        assert [prop[k] for k in 'xyz'] == pos
        expected = 'leah_telephone' if event == 'phone' else 'leah_cottage'
        assert prop['replaces'] == 'stardewcraft:' + expected
        assert tuple(pos) in cells
    # Daylight passes through glass only. A frame and its pane often share a single cell.
    pane_faces = 0
    for pos, target in cells.items():
        if not isinstance(target, list) or target[0] == target[1]:
            continue
        for phase, state in enumerate(target):
            name = variants[f'piece={state}']['model'].removeprefix('stardewcraft:')
            model = read(ART / 'models' / (name + '.json'))
            for part in model['elements']:
                if part.get('shade', True):
                    continue
                assert phase == 0 and set(part['faces']) <= {'west', 'east', 'north', 'south'}, pos
                for face in part['faces'].values():
                    assert face['neoforge_data'] == {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
                    pane_faces += 1
    assert pane_faces == 5 * 8 + 2  # Five arched windows and two inward-facing transom panels.
    for x in (-83, -82):
        day, night = cells[x, 66, 51]
        assert day == night
        name = variants[f'piece={day}']['model'].removeprefix('stardewcraft:')
        model = read(ART / 'models' / (name + '.json'))
        assert any(p.get('shade', True) and p['faces'].get('south', {}).get('texture') == '#porch'
                   for p in model['elements'])
    for variant in variants.values():
        name = variant['model'].removeprefix('stardewcraft:')
        model = read(ART / 'models' / (name + '.json'))
        assert model['textures']['particle']
        for texture in model['textures'].values():
            if texture.startswith('stardewcraft:'):
                assert (ART / 'textures' / (texture.split(':')[1] + '.png')).is_file()
        for part in model['elements']:
            assert min(part['from']) >= -16 and max(part['to']) <= 32 and part['faces']
    print(f'LeahHouse: {len(cells)} cells, {len(shapes)} variants, {len(pairs)} day/night pairs')


if __name__ == '__main__':
    verify()

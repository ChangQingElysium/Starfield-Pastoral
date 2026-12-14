"""Validate the shipped sisters' house, independently of local saves and authoring files."""
import json
from itertools import product
from math import floor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / 'src/main/resources/data/stardewcraft'
ART = ROOT / 'src/main/resources/assets/stardewcraft'


def read(path):
    return json.loads(path.read_text(encoding='utf-8'))


def verify_routes(floors, cells, pieces):
    routes = read(DATA / 'npc/events/npc_route_points.json')['points']
    spawns = read(DATA / 'npc/events/default_spawns.json')['spawns']
    # These two centres lie on cell boundaries. Adding half a block moves the NPC off the mark.
    for npc, key, centre in [('emily', 'emily_haleyhouse_room', (4, 24, 22.5)),
                             ('haley', 'haley_haleyhouse_mirror', (-4.5, 24, 24))]:
        assert spawns[npc]['point'] == key and routes[key]['exact_position'] is True, key
        for point in (routes[key], spawns[npc]):
            assert tuple(point[axis] for axis in 'xyz') == centre, key

    supports = {'alex_haleyhouse_visit': 'chair', 'emily_haleyhouse_sleep': 'bed',
                'haley_haleyhouse_sleep': 'bed'}
    keys = ('emily_haleyhouse_room', 'emily_living_bookshelf', 'emily_haleyhouse_sewing',
            'emily_haleyhouse_kitchen', 'haley_bed_edge', 'haley_room_dresser', 'haley_desk',
            'haley_plant', 'haley_bedroom_walk', 'haley_living_cabinet', 'haley_coffee_table',
            'haley_stove', 'haley_haleyhouse_mirror', 'haley_haleyhouse_closet',
            'haley_haleyhouse_living', 'haley_haleyhouse_kitchen', 'haleyhouse_indoor_entry',
            'haleyhouse_indoor_exit', *supports)
    for key in keys:
        point = routes[key]
        x, y, z = (floor(point[axis]) for axis in 'xyz')
        assert point['indoor'] and y == 24 and (x, z) in floors, key
        if key in supports:
            assert point['furniture'] == supports[key] and pieces[cells[x, y, z][0]][1], key


def verify():
    plan = read(DATA / 'interiors/haley_house.json')
    pieces = read(DATA / 'interiors/haley_pieces.json')
    variants = read(ART / 'blockstates/haley_house.json')['variants']
    assert set(variants) == {f'piece={i}' for i in range(len(pieces))}
    cells, windows, bounce, projections = {}, set(), set(), set()
    for x, dy, z, before, after in plan['cells']:
        pos = (x, dy + 24, z)
        assert pos not in cells and plan['original'][before]
        target = cells[pos] = plan['targets'][after]
        if isinstance(target, str):
            assert target == 'air' or target.startswith('hearth_')
            continue
        day, night = target
        assert pieces[day][1] == pieces[night][1], pos
        if day != night:
            if variants[f'piece={day}'] == variants[f'piece={night}']:
                bounce.add(pos)
                assert pieces[day][0] > pieces[night][0]
            elif dy == -1:
                projections.add(pos)
            else:
                windows.add(pos)
            assert not (-10 <= x <= -6 and 16 <= z <= 19), pos
    floors = {(x, z) for x, y, z in cells if y == 23}
    assert len(floors) == 441 and len(projections) == 47
    assert len(windows) == 41 and len(bounce) == 89
    verify_routes(floors, cells, pieces)
    for x, z in floors:
        assert pieces[cells[x, 23, z][0]][1] == [[0, 0, 0, 16, 16, 16]]
        assert any(isinstance(cells.get((x, y, z)), list) and
                   [0, 0, 0, 16, 16, 16] in pieces[cells[x, y, z][0]][1] for y in (28, 29)), (x, z)
    # Functional fixtures retain their own blocks, block entities and saved contents.
    for x, z in [(-8, 20), (-7, 29), (7, 28), (-10, 42), (-9, 42), (6, 40), (7, 40), (8, 41)]:
        assert (x, 24, z) not in cells and (x, 25, z) not in cells
    assert (8, 24, 42) not in cells
    for i in range(8):
        assert cells[5-i % 2, 24+i//2, 30] == f'hearth_{i}'
    for x, y, z, on, off in read(DATA / 'interiors/haley_safelight.json'):
        assert cells[x, y, z] == [on, on]
        assert pieces[on][0] == 15 and pieces[off][0] == 0 and pieces[on][1] == pieces[off][1]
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
    assert pane_faces == 9 * 8  # Four glass elements per window, two painted faces each.
    for name in {v['model'].removeprefix('stardewcraft:') for v in variants.values()}:
        model = read(ART / 'models' / (name + '.json'))
        assert model['textures']['particle']
        for texture in model['textures'].values():
            if texture.startswith('stardewcraft:'):
                assert (ART / 'textures' / (texture.split(':')[1] + '.png')).is_file()
        for part in model['elements']:
            assert min(part['from']) >= -16 and max(part['to']) <= 32 and part['faces']
            assert all(0 <= n <= 16 for f in part['faces'].values() for n in f['uv'])
    room = next(r for r in read(DATA / 'locations/fixed_interiors.json')['regions'] if r['id'] == '2_willow_lane')
    for event in ('haley_jar', 'haley_cushions', 'haley_darkroom', 'emily_two_hearts_dream',
                  'emily_six_hearts_dance', 'special_order_emily_stones',
                  'bachelorettes_gossip', 'bachelorettes_confrontation'):
        scene = read(DATA / f'cutscene_events/{event}.json')
        for bounds in [scene['trigger'], *scene['preconditions']]:
            if 'area_min' in bounds:
                assert bounds['area_min'] == room['min'] and bounds['area_max'] == room['max'], event
    messages = set()
    for n in range(1, 19):
        if n == 3:  # the two drawer tiles share one message
            continue
        interaction = read(DATA / f'map_interactions/haley_house_{n}.json')
        branch = interaction['branches'][0]
        if n == 17:
            assert branch['action']['type'] == 'stardewcraft:open_letter'
            key = branch['action']['data']['text']
        else:
            key = branch['messages'][0]['translate']
        assert key == f'stardewcraft.strings_from_maps.haley_house.{n}'
        messages.add(key)
        trigger = interaction['trigger']
        assert trigger['location'] == 'stardewcraft:2_willow_lane'
        points = list(trigger.get('positions', []))
        for box in trigger.get('boxes', []):
            points.extend(product(*(range(a, b+1) for a, b in zip(box['min'], box['max']))))
        assert points
        if n == 1:  # Locked darkroom door is an existing two-block fixture, outside the overlay.
            assert set(map(tuple, points)) == {(-8, 24, 20), (-8, 25, 20)}
            continue
        for pos in points:
            assert pieces[cells[tuple(pos)][0]][1], (n, pos)
    languages = list((ART / 'lang').glob('*.json'))
    assert len(languages) >= 12
    for path in languages:
        lang = read(path)
        assert all(lang.get(key) for key in messages), path
    print(f"HaleyHouse: {len(floors)} floor cells, {len(pieces)} variants, "
          f"{len(projections)} projected panels, {len(windows)} window and {len(bounce)} lighting changes, "
          f"{len(messages)} interactions in {len(languages)} languages")


if __name__ == '__main__':
    verify()

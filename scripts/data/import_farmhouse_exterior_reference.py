#!/usr/bin/env python3
"""Extract the fixed exterior fabric from the three v1.4.3 workshop houses."""
import argparse
import hashlib
import sys
from functools import cache
from itertools import product
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from import_farm_building_prefabs import native_state, value, write_nbt
from study_ginger_island_terrain_reference import read_chunk, unpack


DOORS = ((103, 104, -50), (128, 104, -50), (156, 104, -50))
RANGE = (range(-14, 9), range(-1, 15), range(-12, 4))
OUTPUT = Path(__file__).with_name('farmhouse_exterior_reference.nbt')
AIR = {'minecraft:air', 'minecraft:cave_air', 'minecraft:void_air'}
MASONRY = {'bricks', 'granite', 'polished_granite', 'deepslate_bricks', 'terracotta_roof_tiles'}
FITTINGS = {'maple_log', 'light_blue_stained_glass_pane'}
ROOF_FIXTURES = {'campfire', 'hay_block', 'cobweb'}
SHED_FIXTURES = {'wood_bundle', 'campfire', 'lantern'}
TIMBER = ('oak_', 'spruce_', 'birch_', 'mangrove_', 'stripped_')
FIXED_TIMBER = ('_wood', '_log', '_planks', '_slab', '_stairs', '_fence', '_trapdoor')


def structure(name, relative):
    short = name.partition('[')[0].split(':')[1]
    x, y, z = relative
    woodshed = -14 <= x <= -8 and 0 <= y <= 5 and -11 <= z <= 1
    return (name in AIR or short in MASONRY or short in FITTINGS
            or y >= 5 and short in ROOF_FIXTURES
            or woodshed and short in SHED_FIXTURES
            or short.startswith('material_template_') and 'button' not in short and 'pressure_plate' not in short
            or short.startswith(TIMBER) and short.endswith(FIXED_TIMBER))


def export(archive_path, output):
    with ZipFile(archive_path) as archive:
        regions = {
            name.split('/')[-1]: name for name in archive.namelist()
            if len(name.split('/')) == 3 and name.split('/')[1] == 'region'
            and name.split('/')[-1].startswith('r.') and name.endswith('.mca')
        }

        @cache
        def region(rx, rz):
            return archive.read(regions[f'r.{rx}.{rz}.mca'])

        @cache
        def chunk(cx, cz):
            root = read_chunk(region(cx // 32, cz // 32), cx, cz)
            sections = {value(part, 'Y'): unpack(value(part, 'block_states'))
                        for part in value(root, 'sections')[1] if value(part, 'block_states')}
            entities = {tuple(value(tag, key) for key in 'xyz'): tag
                        for tag in value(root, 'block_entities', (10, []))[1]}
            return sections, entities

        def finish(pos, relative):
            x, y, z = pos
            sections, entities = chunk(x // 16, z // 16)
            if y // 16 in sections:
                palette, blocks = sections[y // 16]
                state = palette[blocks[y % 16, z % 16, x % 16]]
            else:
                state = native_state('minecraft:air')
            name = value(state, 'Name')
            tag = entities.get(pos, {})
            if name == 'minecraft:campfire' and value(tag, 'Items', (0, []))[1]:
                raise ValueError(f'Workshop chimney fire has cooking items at {pos}')
            if name in AIR:
                state = native_state('minecraft:air')
            return {'state': (10, state), **{
                key: tag[source] for key, source in (('material', 'material'), ('fill', 'fill_material'))
                if source in tag}}, structure(name, relative)

        for door in DOORS:
            assert value(value(finish(door, (0, 0, 0))[0], 'state'), 'Name') == 'minecraft:oak_door', door
        palette, indices, cells = [], {}, []
        for pos in product(*RANGE):
            finishes = [finish(tuple(a + b for a, b in zip(door, pos)), pos) for door in DOORS]
            states = [state for state, fixed in finishes]
            if states[0] == states[1] == states[2] or not all(fixed for _, fixed in finishes):
                continue
            cells.extend(pos)
            for state in states:
                key = repr(state)
                if key not in indices:
                    indices[key] = len(palette)
                    palette.append(state)
                cells.append(indices[key])

    digest = hashlib.sha256()
    with archive_path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1 << 20), b''):
            digest.update(chunk)
    write_nbt(output, {'palette': (9, (10, palette)), 'cells': (11, cells),
                       'source_sha256': (8, digest.hexdigest()),
                       'doors': (11, [v for door in DOORS for v in door])})
    print(f'{len(cells) // 6} authored exterior cells from {archive_path.name}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('archive', type=Path)
    parser.add_argument('--output', type=Path, default=OUTPUT)
    args = parser.parse_args()
    export(args.archive, args.output)

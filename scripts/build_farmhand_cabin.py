"""Author the stone multiplayer cabin on the vanilla 5 x 3 footprint."""
from pathlib import Path

from import_farm_building_prefabs import int_list, native_state, write_nbt

ROOT = Path(__file__).resolve().parents[1]
STONE = 'stardewcraft:gray_brown_bricks'


def template():
    cells = {}

    def put(x, y, z, state, appearance=None):
        cells[x, y, z] = state, appearance

    def material(name, fill=None):
        data = {'id': (8, 'stardewcraft:material_template'), 'material': (10, native_state(name))}
        if fill:
            data['fill_material'] = (10, native_state(fill))
        return data

    roof = material('stardewcraft:chestnut_roof_tiles', 'minecraft:spruce_planks')
    for z in range(3):
        for x in range(5):
            put(x, 0, z, 'minecraft:spruce_planks' if z < 2 else 'minecraft:oak_planks')
            # The door and window are recessed behind the porch and front eave.
            if z < 2:
                for y in range(1, 4 if x in (1, 2, 3) else 3):
                    put(x, y, z, STONE)
                if x == 2:
                    put(x, 4, z, STONE)
            rise = min(x, 4 - x)
            if x == 2:
                ridge = f'stardewcraft:material_template_roof_ridge[north={str(z > 0).lower()},south={str(z < 2).lower()}]'
                put(x, 3 + rise, z, ridge, roof)
            else:
                direction = 'east' if x < 2 else 'west'
                slope = f'stardewcraft:material_template_roof_slope[facing={direction},filled=true,shape=straight,solid=true]'
                put(x, 3 + rise, z, slope, roof)

    # A narrow back wall leaves standing room behind the inward-facing doorway.
    for y in (1, 2):
        put(2, y, 0, 'minecraft:spruce_trapdoor[facing=south,open=true]')
        half = 'lower' if y == 1 else 'upper'
        put(2, y, 1, f'minecraft:spruce_door[facing=north,half={half},hinge=left]')
    put(3, 2, 1, 'stardewcraft:material_template_grid_window[facing=south,connections=0]',
        material('minecraft:stripped_dark_oak_wood'))
    put(1, 1, 1, 'stardewcraft:cabin_manager[facing=south]')
    # Leave the rear slope in place under the flue; only its top is visible.
    put(3, 5, 0, 'stardewcraft:material_template_chimney[capped=true]', material('minecraft:stone_bricks'))

    for x in range(5):
        for y in range(6):
            for z in range(3):
                cells.setdefault((x, y, z), ('minecraft:air', None))

    palette = []
    blocks = []
    for pos, (state, appearance) in sorted(cells.items()):
        if state not in palette:
            palette.append(state)
        block = {'pos': int_list(pos), 'state': (3, palette.index(state))}
        if appearance:
            block['nbt'] = (10, appearance)
        blocks.append(block)
    return {'DataVersion': (3, 3955), 'size': int_list([5, 6, 3]),
            'palette': (9, (10, [native_state(state) for state in palette])),
            'blocks': (9, (10, blocks)), 'entities': (9, (10, []))}


if __name__ == '__main__':
    write_nbt(ROOT / 'src/main/resources/data/stardewcraft/structure/farm_buildings/cabin.nbt', template())

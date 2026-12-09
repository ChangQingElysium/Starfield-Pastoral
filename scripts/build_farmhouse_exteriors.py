"""Bind the workshop farmhouse exteriors to the eight built-in farm blueprints."""
from pathlib import Path

from import_farm_building_prefabs import Schematic, native_state, read_nbt, value, write_nbt

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/stardewcraft"
FARMS = DATA / "structures/farm"
OUTPUT = DATA / "farmhouse"
LAYOUTS = ("standard", "beach", "forest", "four_corners", "hilltop", "meadowlands", "riverland", "wilderness")
AIR = ("minecraft:air", None, None)
REFERENCE = Path(__file__).with_name("data") / "farmhouse_exterior_reference.nbt"


def appearance(source, door, pos):
    absolute = tuple(a + b for a, b in zip(door, pos))
    state = source.state(absolute)
    data = value(source.block_entities.get(absolute, {}), "Data", {})
    return state, value(data, "material"), value(data, "fill_material")


def shell(pos, cell):
    """Only building fabric: never the log pile, porch table, indoor objects or soil."""
    x, y, z = pos
    state = cell[0].split("[")[0].split(":")[1]
    if state == "air":
        return False
    if y == -1:
        return (-13 <= x <= 7 and -11 <= z <= 3 and
                not (-6 < x < 6 and -10 < z < 0) and
                state in {"oak_planks", "oak_stairs", "material_template_post", "stripped_oak_wood"})
    if y == 5 and -13 <= x <= -7 and -11 <= z <= 1:
        return state in {"mangrove_slab", "material_template_slab", "material_template_iron_trapdoor"}
    if x == -13 and z in (-11, 1) and 0 <= y < 5:
        return state == "material_template_corner_pillar"
    if y >= 6 and -11 <= z <= 1:
        if state in {"material_template_roof_slope", "material_template_slope",
                     "material_template_vertical_stairs", "stripped_mangrove_wood", "material_template_slab"}:
            return True
        if z not in (-11, -10, 0, 1) and abs(x) != 6:
            return False
    wall = ((abs(x) == 6 and -10 <= z <= 0) or (z in (-10, 0) and abs(x) <= 6))
    front = z == 1 and -6 <= x <= 6
    rear = z == -11 and y >= 6 and abs(x) <= 6
    if wall or front or rear:
        return (state.startswith("material_template_") or state in {
            "oak_planks", "stripped_oak_wood", "stripped_spruce_log", "stripped_oak_log",
            "oak_door", "oak_stairs", "light_blue_stained_glass_pane", "shop_window_1"})
    return z == 3 and y == 0 and state == "material_template_iron_trapdoor"


def previous_stages(base):
    """The shipped pre-v1.4.3 exterior, retained only to recognize old save cells."""
    def design(width):
        plan = {}
        # The west slope opens over the existing lean-to. Reuse the real slope's
        # underside and ridge cap along the whole depth, including both eaves.
        for z in range(-11, 2):
            for y in range(6, 13):
                edge = y - 13
                plan[edge-width, y, z] = base[edge, y, -5]
                plan[edge-width+1, y, z] = base[edge+1, y, z] if z in (0, 1, -10, -11) else base[edge+1, y, -5]
                if z in (0, -10):
                    for x in range(edge-width+2, min(edge+2, 1)):
                        plan[x, y, z] = base[-3, 8, 0]
                if z in (-11, 1):
                    for x in range(edge-width+2, edge+2):
                        plan[x, y, z] = AIR
            for x in range(-width, 1):
                plan[x, 12, z] = base[0, 12, z]
                plan[x, 13, z] = base[0, 13, z]
        # A recessed glazed bay on each gable. Glass and wooden reveals are
        # separate planes like the existing upstairs window.
        starts = [-2] if width == 2 else [-5, 0]
        span = 3 if width == 2 else 2
        for wall, trim in ((0, 1), (-10, -11)):
            for y in range(7, 12):
                left_edge = y-13-width
                right_edge = 13-y
                for x in range(left_edge+2, right_edge-1):
                    plan[x, y, wall] = base[-3, 8, 0]
                    plan[x, y, trim] = AIR
            for start in starts:
                for x in range(start, start+span):
                    plan[x, 9, wall] = base[0, 9, wall]
                    plan[x, 9, trim] = base[0, 9, trim] if x > start else AIR
                    plan[x, 8, trim] = base[0, 8, trim]
                    plan[x, 10, trim] = base[0, 10, trim]
                plan[start-1, 9, trim] = base[-1, 9, trim]
                plan[start+span, 9, trim] = base[1, 9, trim]
            if trim == 1:
                for x in (-2-width, 2):
                    for y in (7, 8):
                        plan[x, y, trim] = base[-2, y, 1]
                plan[-1-width, 7, trim] = base[-1, 7, trim]
                plan[1, 7, trim] = base[1, 7, trim]
        # Replace the small green shutter leaves with red stained timber.
        for x in (-5, -4):
            for y in (2, 3, 4):
                state, _, fill = base[x, y, 1]
                plan[x, y, 1] = state, native_state("minecraft:mangrove_planks"), fill
        if width == 4:
            # Pair the ground-floor windows on either side of the retained entrance.
            for x in (3, 4):
                for y in (3, 4):
                    plan[x, y, 0] = base[x-8, y, 0]
            # A framed, glazed porch bay replaces the open view of the stack;
            # logs remain accessible from the west side and the original doorway.
            for x in range(-12, -6):
                for y in range(5):
                    if y in (0, 4):
                        cell = base[-3, 6, 0]
                    elif x in (-12, -7):
                        cell = base[-6, 3, 0]
                    elif x in (-10, -9) and y >= 2:
                        cell = base[-5+(x+10), y, 0]
                    else:
                        cell = base[-3, 8, 0]
                    plan[x, y, 1] = cell
        return plan

    return [{}, design(2), design(4)]


def read_reference():
    root = read_nbt(REFERENCE)
    palette = value(root, 'palette')[1]
    cells = value(root, 'cells')
    return {tuple(cells[i:i+3]): tuple(palette[n] for n in cells[i+3:i+6])
            for i in range(0, len(cells), 6)}


def encode(finish):
    state, material, fill = finish
    tag = {"state": (10, native_state(state))}
    if material:
        tag["material"] = (10, material)
    if fill:
        tag["fill"] = (10, fill)
    return tag


def compile_layout(layout, reference):
    source = Schematic(FARMS / f"{layout}.schem")
    door = (155, 26, 94) if layout == "beach" else (199, 26, 88)
    base = {(x,y,z): appearance(source, door, (x,y,z))
            for x in range(-14, 9) for y in range(-1, 15) for z in range(-12, 4)}
    previous = previous_stages(base)
    palette, ids, cells = [], {}, []
    stale = []

    def index(tag):
        key = repr(tag)
        if key not in ids:
            ids[key] = len(palette)
            palette.append(tag)
        return ids[key]

    for pos, old in base.items():
        old_finish = encode(old)
        stages = reference.get(pos)
        states = [old_finish] * 3 if stages is None else [old_finish, *(
            old_finish if step == stages[0] else step for step in stages[1:])]
        old_steps = [encode(plan.get(pos, old)) for plan in previous[1:]]
        if states[0] == states[1] == states[2] and old_steps == states[1:] and not shell(pos, old):
            continue
        if states.count(old_finish) != 3:
            absolute = tuple(a+b for a,b in zip(door, pos))
            data = value(source.block_entities.get(absolute, {}), "Data", {})
            if value(data, "id") == "minecraft:campfire":
                assert not value(data, "Items", (0, []))[1], (layout, pos, data)
                data = {key: tag for key, tag in data.items()
                        if key not in {"Items", "CookingTimes", "CookingTotalTimes"}}
            assert not (set(data) - {"id", "material", "fill_material", "components"}), (layout, pos, data)
            assert not (set(value(data, "components", {})) - {"minecraft:block_state", "minecraft:enchantment_glint_override"}), (layout, pos, data)
        cells.append((pos, list(map(index, states))))
        if old_steps != states[1:]:
            stale.extend((*pos, *map(index, old_steps)))
    entries = [n for pos, indices in cells for n in (*pos, *indices)]
    write_nbt(OUTPUT/layout/"exterior.nbt", {"palette": (9, (10, palette)), "cells": (11, entries),
              "previous": (11, stale)})
    print(layout, len(cells), [sum(row[a] != row[b] for _,row in cells) for a,b in ((0,1),(1,2))])


if __name__ == "__main__":
    reference = read_reference()
    for name in LAYOUTS:
        compile_layout(name, reference)

"""Shared item-model writer; re-exporting world models must retain authored icons."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / 'src/main/resources'
ICON_LEDGER = RESOURCES / 'data/stardewcraft/ginger_island/item_icons.json'

STATE_ROLES = {'appearance', 'interaction', 'progress', 'environment'}

# These retained models were reviewed individually for this 146-owner catalog.
# A new small object must be reviewed explicitly instead of being silently accepted
# merely because its current projection happens to fit a slot.
NATIVE_ITEM_GROUPS = {
    'building_block': {
        'ginger_south_palm',  # Hidden save compatibility; displayed geometry is now one native log.
        'ginger_field_office_canvas_floor', 'ginger_north_cliff_block',
        'ginger_north_cliff_inner_corner', 'ginger_north_cliff_outer_corner',
        'ginger_north_cliff_slab', 'ginger_north_cliff_stairs', 'ginger_farm_thatch_corner',
        'ginger_sand_duggy_hole', 'ginger_volcano_dwarf_slab', 'ginger_volcano_shortcut_hole',
        'ginger_volcano_vent_brick', 'ginger_volcano_floor', 'ginger_volcano_wall',
        'ginger_volcano_mud', 'ginger_caldera_floor', 'ginger_caldera_wall',
        'ginger_dwarf_brick', 'ginger_dwarf_capstone', 'ginger_volcano_bridge_deck',
        'ginger_volcano_bridge_rail', 'ginger_qi_room_tile', 'ginger_volcano_cooled_lava',
    },
    'tropical_double_bed': {'ginger_tropical_bed'},
    'ground_detail': {
        'ginger_marker_north', 'ginger_buried_pebble_ring', 'ginger_buried_round_stone_a',
        'ginger_island_sand_arc', 'ginger_island_sand_cross', 'ginger_island_sand_dots',
    },
    'small_plant': {
        'ginger_island_hint_white_flowers', 'ginger_island_counting_purple_flowers',
        'ginger_island_starfish_gold', 'ginger_island_sand_starfish',
    },
    'small_hardware': {
        'ginger_volcano_floor_switch', 'ginger_volcano_well_pipe', 'ginger_volcano_bolt',
        'ginger_volcano_broken_pillar', 'ginger_volcano_medium_gear',
        'ginger_volcano_rubble', 'ginger_volcano_small_gear',
    },
    'small_furniture': {
        'ginger_gourmand_hanging_globe',  # Both source-sized light globes stay within one block.
        'ginger_hut_container_small', 'ginger_slingshot_walnut_target',
        'ginger_field_office_fossil_backing', 'ginger_field_office_radio',
        'ginger_island_beach_broken_timber', 'ginger_gourmand_incense_burner',
        'ginger_resort_bar_drinks', 'ginger_resort_opening_notice',
        'ginger_pirate_square_stool', 'ginger_pirate_palm_planter_teal',
        'ginger_volcano_dwarf_display_table', 'ginger_volcano_dwarf_lantern', 'ginger_qi_dropbox',
    },
}
NATIVE_ITEM_REASONS = {
    'tropical_double_bed': 'The two-pillow bed uses the project model in the inventory. The existing one-pillow sprite belongs to the tropical single bed.',
    'building_block': 'Native building block, slab, corner or surface: its visible block materials and shape fit the standard slot.',
    'ground_detail': 'One-cell ground mark or small stone: retain its authored three-dimensional/flat block appearance, including true appearance choices.',
    'small_plant': 'Small flower or beach-life cluster within one cell: retain the authored cutout model and its actual appearance variations.',
    'small_hardware': 'Small mechanism or stone debris: the actual cuboid geometry is within about one block and fits the standard slot.',
    'small_furniture': 'Small scene furnishing fits its native slot; the incense burner (1.3125 blocks high) and dwarf display table (1.21875) also fit without downscaling the world model.',
}


def item_state_models(asset, resource_root=RESOURCES):
    """Only authored appearance choices belong to selectable inventory models."""
    kind = asset['kind']
    if kind == 'state_decor':
        role = asset.get('state_role')
        assert role in STATE_ROLES, f'Missing or invalid state_role: {asset["id"]}'
        if role != 'appearance':
            return {}
        models = asset['state_models']
    elif kind in {'volcano_floor', 'caldera_floor'}:
        count = asset.get('variant_count')
        assert isinstance(count, int) and count > 0, f'Missing ground variant_count: {asset["id"]}'
        path = Path(resource_root) / 'assets/stardewcraft/blockstates' / (asset['id'] + '.json')
        variants = json.loads(path.read_text())['variants']
        models = {str(index): variants[f'variant={index}']['model'] for index in range(count)}
    else:
        return {}
    prop = asset.get('state_property', 'variant')
    values = list(models)
    if prop == 'variant':
        values.sort(key=int)
    elif prop == 'gem':
        values.sort(key=['empty', 'amethyst', 'aquamarine', 'emerald', 'ruby', 'topaz'].index)
    else:
        values.sort()
    return {value: models[value] for value in values}


def picture_frame_primer(image, colors):
    from PIL import Image

    palette = {bytes.fromhex(a): tuple(bytes.fromhex(b)) for a, b in colors.items()}
    image = image.convert('RGBA')
    layer = Image.new('RGBA', image.size)
    layer.putdata([(*palette[bytes(pixel[:3])], pixel[3]) if bytes(pixel[:3]) in palette
                   else (0, 0, 0, 0) for pixel in image.getdata()])
    return layer


def write_island_picture_item(target, model, gui):
    from copy import deepcopy
    from PIL import Image
    from import_block_model import output_path, write_json

    icon = gui['textures']['layer0']
    with Image.open(output_path(icon, 'textures', '.png')) as source:
        fixed = source.convert('RGBA')
    frame_layer = fixed.copy()
    # Preserve the entire artwork even when a pigment is also used in the frame.
    ring = target.stem == 'ginger_lifesaver'
    if ring:
        opening = None
        palette = {'82310f': '796d77', 'c26e4e': 'c2b6b7'}
    elif target.stem == 'ginger_foliage_print':
        opening = (5, 5, 28, 27)
        palette = {'320f1c': '706471', '451c29': '817581', '593329': 'a09296',
                   '454629': 'b0a6a7', '633424': 'c5b8b3'}
    elif target.stem == 'ginger_physics_101':
        opening = (3, 3, 29, 27)
        palette = {'5d1a08': '6b5e67', 'a85c26': 'ae9fa4', 'cd7e47': 'd6cac5'}
    else:
        opening = (4, 5, 29, 27)
        palette = {'4c3512': '706472', 'a77c10': 'aa9ca1', 'e5ce22': 'e8e0d7'}
    if opening is not None:
        frame_layer.paste((0, 0, 0, 0), opening)
    frame_layer = picture_frame_primer(frame_layer, palette)
    fixed.paste((0,0,0,0), mask=frame_layer.getchannel('A'))
    fixed_icon = icon + ('_bindings' if ring else '_print')
    painted_icon = icon + ('_tube' if ring else '_frame')
    fixed.save(output_path(fixed_icon, 'textures', '.png'))
    frame_layer.save(output_path(painted_icon, 'textures', '.png'))
    for dyed in (False,True):
        held = {'parent':model+'_held'}
        inventory = deepcopy(gui)
        if dyed:
            held['textures'] = {('tube' if ring else 'frame'):model+'_primer'}
            inventory['loader'] = 'neoforge:item_layers'
            inventory['textures'].update(layer0=fixed_icon,layer1=painted_icon)
        result = {'loader':'neoforge:separate_transforms','base':held,'perspectives':{'gui':inventory},
                  'textures':{'particle':gui['textures']['particle']}}
        if not dyed:
            result['overrides'] = [{'predicate':{'stardewcraft:upholstery':1},
                                    'model':'stardewcraft:item/' + target.stem + '_dyed'}]
        write_json(target.with_stem(target.stem+'_dyed') if dyed else target, result)


def write_item_model(runtime, fallback_model, asset=None):
    if runtime == 'ginger_tropical_bed':
        from export_tropical_beds import write_item
        write_item('double', runtime)
        return
    if asset is None:
        catalog = RESOURCES / 'data/stardewcraft/ginger_island/assets.json'
        asset = next((entry for entry in json.loads(catalog.read_text())['blocks']
                      if entry['id'] == runtime), None) if catalog.exists() else None
    choices = item_state_models(asset) if asset is not None else {}
    target = RESOURCES / 'assets/stardewcraft/models/item' / (runtime + '.json')
    target.parent.mkdir(parents=True, exist_ok=True)
    ledger = json.loads(ICON_LEDGER.read_text()) if ICON_LEDGER.exists() else {}
    icon = ledger.get('items', {}).get(runtime)
    if not icon:
        model = {'parent': fallback_model}
        if choices:
            model['overrides'] = [
                {'predicate': {'stardewcraft:ginger_island_variant': index / max(1, len(choices)-1)},
                 'model': world_model}
                for index, world_model in enumerate(choices.values())
            ]
    else:
        original = json.loads((RESOURCES / 'assets/stardewcraft/models' /
                               (fallback_model.split(':',1)[1] + '.json')).read_text())
        particle = original['textures']['particle']
        while particle.startswith('#'): particle = original['textures'][particle[1:]]
        model = {'parent': 'minecraft:item/generated', 'textures': {'layer0': icon['default'], 'particle': particle}}
        display = {'gui': {'scale': icon['gui_scale']}} if 'gui_scale' in icon else None
        if display: model['display'] = display
        overrides = []
        for index, value in enumerate(choices):
            texture = icon.get('variants', {}).get(value, icon['default'])
            submodel = f'stardewcraft:item/ginger_island/{runtime}_{value}'
            path = RESOURCES / 'assets/stardewcraft/models/item/ginger_island' / f'{runtime}_{value}.json'
            path.parent.mkdir(parents=True, exist_ok=True)
            variant_model = {'parent': 'minecraft:item/generated',
                             'textures': {'layer0': texture, 'particle': particle}}
            if display: variant_model['display'] = display
            path.write_text(json.dumps(variant_model, indent=2)+'\n')
            overrides.append({'predicate': {'stardewcraft:ginger_island_variant':
                                           index / max(1, len(choices)-1)}, 'model': submodel})
        if overrides: model['overrides'] = overrides
    if runtime in ('ginger_volcano_photo', 'ginger_foliage_print', 'ginger_physics_101', 'ginger_lifesaver'):
        write_island_picture_item(target, fallback_model, model)
        return
    if runtime == 'ginger_basic_window':
        hand = {'rotation': [0,155,0], 'translation': [-3,4,0], 'scale': [.29,.29,.29]}
        third = {'rotation': [0,160,0], 'translation': [0,2,1], 'scale': [.38,.38,.38]}
        held = {'parent': fallback_model, 'display': {
            'firstperson_righthand': hand, 'firstperson_lefthand': hand,
            'thirdperson_righthand': third, 'thirdperson_lefthand': third,
            'fixed': {'rotation': [0,180,0], 'translation': [0,-3,3], 'scale': [.50,.50,.50]},
            'ground': {'rotation': [0,145,0], 'translation': [0,1,0], 'scale': [.30,.30,.30]}}}
        gui = {'parent': 'minecraft:item/generated', 'loader': 'neoforge:item_layers',
               'textures': {'layer0': 'stardewcraft:item/furniture/basic_window_glass',
                            'layer1': 'stardewcraft:item/furniture/basic_window_frame'}}
        model = {'loader': 'neoforge:separate_transforms', 'base': held, 'perspectives': {'gui': gui},
                 'textures': {'particle': 'stardewcraft:block/ginger_island/basic_window_particle'}, 'gui_light': 'front'}
    if runtime == 'ginger_tropical_chair':
        # The existing inventory icon identifies the original finish. Painted seats use their live material.
        held = {'parent': fallback_model, 'display': {
            'gui': {'rotation': [24, 147, 0], 'translation': [0,-3,0], 'scale': [.39,.39,.39]},
            'thirdperson_righthand': {'rotation': [65,35,0], 'scale': [.28,.28,.28]},
            'firstperson_righthand': {'rotation': [0,35,0], 'scale': [.32,.32,.32]},
            'ground': {'translation': [0,2,0], 'scale': [.24,.24,.24]},
            'fixed': {'scale': [.45,.45,.45]}}}
        painted_id = 'stardewcraft:item/ginger_tropical_chair_dyed'
        target.with_name('ginger_tropical_chair_dyed.json').write_text(json.dumps(
            {**held, 'parent': fallback_model + '_dyed'}, indent=2)+'\n')
        model = {**model, 'loader': 'neoforge:separate_transforms', 'base': held,
                 'perspectives': {'gui': model},
                 'overrides': [{'predicate': {'stardewcraft:upholstery': 1}, 'model': painted_id}]}
    target.write_text(json.dumps(model, indent=2)+'\n')


def write_manual_icon_audit(assets, entries):
    """Record every owner, including reviewed native items, using shipped geometry."""
    from audit_ginger_island_item_bounds import ItemBoundsReader, audit_assets

    reader = ItemBoundsReader(RESOURCES)
    gui_rows = {row['id']: row for row in audit_assets(RESOURCES)}
    native_groups = {owner: group for group, owners in NATIVE_ITEM_GROUPS.items() for owner in owners}
    rows = {}
    for owner, asset in assets.items():
        entry = entries.get(owner)
        if entry:
            mode = 'original_sprite' if entry.get('artwork') == 'original' else 'authored_16px'
            reason = ('Original source sprite preserved exactly on a square transparent canvas, with its original proportions.'
                      if mode == 'original_sprite' else 'Previously authored native 16x16 inventory drawing; approved source pixels retained.')
        else:
            assert owner in native_groups, f'Inventory artwork/native disposition has not been reviewed: {owner}'
            mode = 'native_block'
            reason = ('Withdrawn whole-tree art; hidden save-only root uses the new native palm log.'
                      if asset.get('retired') else NATIVE_ITEM_REASONS[native_groups[owner]])
        world_models = dict.fromkeys([asset['model'], *asset.get('state_models', {}).values(),
                                     *item_state_models(asset).values()])
        if owner == 'ginger_tropical_bed':
            world_models = ('stardewcraft:block/decor/tropical_beds/double',
                            'stardewcraft:block/decor/tropical_beds/double_dyed')
        geometry = {model: reader.model(model)['geometry_bounds'] for model in world_models}
        dimensions = [max((bounds[axis][1] - bounds[axis][0]) / 16 for bounds in geometry.values())
                      for axis in range(3)]
        gui = gui_rows[owner]
        assert not gui['outside'], f'Inventory frame overflow: {owner}'
        rows[owner] = {
            'display_mode': mode,
            'reason': reason,
            'catalog_owner': asset.get('catalog_owner', owner),
            'canonical_state': asset.get('canonical_state', {}),
            'visible_catalog_entry': 'catalog_owner' not in asset and not asset.get('retired', False),
            'state_role': asset.get('state_role'),
            'item_states': list(item_state_models(asset)),
            'world_dimensions_blocks': [round(value, 5) for value in dimensions],
            'world_geometry_bounds_pixels': geometry,
            'gui_models': [{key: variant[key] for key in ('model', 'mode', 'bounds', 'span', 'outside')}
                           for variant in gui['variants']],
        }
        if entry:
            rows[owner]['default_texture'] = entry['default']
            if mode == 'original_sprite':
                source_kind = entry.get('source_kind', 'item_menu')
                source_key = 'source_item' if source_kind == 'item_menu' else 'source_scene'
                rows[owner]['source_kind'] = source_kind
                rows[owner][source_key] = entry[source_key]
        else:
            rows[owner]['native_group'] = native_groups[owner]
    counts = {mode: sum(row['display_mode'] == mode for row in rows.values())
              for mode in ('authored_16px', 'original_sprite', 'native_block')}
    report = {
        'version': 1,
        'evidence': 'Shipped authored world geometry, inherited GUI transforms and owner/state metadata. These geometric checks are not a Minecraft screenshot or final visual acceptance.',
        'owner_count': len(rows), 'counts': counts,
        'original_item_owner_count': sum(row.get('source_kind') == 'item_menu' for row in rows.values()),
        'original_scene_owner_count': sum(row.get('source_kind') == 'scene_sprite' for row in rows.values()),
        'canonical_owner_count': len({row['catalog_owner'] for row in rows.values()}),
        'legacy_alias_count': sum(not row['visible_catalog_entry'] for row in rows.values()),
        'policy': 'Appearance states may select inventory models. Interaction, progression and environmental phases use only the ordinary base item. Ground includes its unbound natural/default display plus actual fixed variants.',
        'items': rows,
    }
    path = RESOURCES / 'data/stardewcraft/ginger_island/manual-icon-audit.json'
    path.write_text(json.dumps(report, ensure_ascii=False, indent=2)+'\n')

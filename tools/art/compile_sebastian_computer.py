"""Bake the workstation's fixed parts and retain the original keyboard and mouse curves."""
import io
import json
import sys
from pathlib import Path

from PIL import Image

from compile_native_npc import compile_model

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / 'assets-src/furniture/sebastian_computer/sebastian_computer.bbmodel'
ASSETS = (Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'build/generated/native-furniture') / 'assets/stardewcraft'
MODEL = 'stardewcraft:block/furniture/sebastian_computer'
PARTICLE = MODEL + '_particle'


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n')


def native_element(cube, resolution):
    if any(cube.get('rotation', [])):
        raise ValueError(f'Unsupported rotation on static workstation part {cube["name"]}')
    faces = {}
    for side, face in cube['faces'].items():
        if face.get('texture') is None:
            continue
        faces[side] = dict(texture='#shell', uv=[
            n * 16 / resolution[i % 2] for i, n in enumerate(face['uv'])
        ])
        if face.get('rotation'):
            faces[side]['rotation'] = face['rotation']
        if cube['name'] == 'crt_glass' and side == 'north':
            light = {'block_light': cube['light_emission'], 'sky_light': 0, 'ambient_occlusion': False}
            faces[side].update(neoforge_data=light, porting_lib_data=light)
    return {'name': cube['name'], 'from': cube['from'], 'to': cube['to'], 'faces': faces}


def main():
    model = json.loads(SOURCE.read_text())
    profile = dict(intervalMin=4, intervalMax=6, durationMin=.9, durationMax=1.1,
                   doubleChance=0, groundOffset=0, walkStride=1)
    compiled, png = compile_model(model, profile, 'sebastian_computer',
                                  required_clips=['animation.sebastian_computer.use'])
    active = {animator['name'] for clip in model['animations'] for animator in clip['animators'].values()
              if animator.get('keyframes')}
    moving_bones = set()
    for i, bone in enumerate(compiled['bones']):
        if bone['name'] in active or bone['parent'] in moving_bones:
            moving_bones.add(i)
        elif any(bone['rotation']):
            raise ValueError(f'Static workstation group {bone["name"]} has a nonzero bind rotation')
    compiled['quads'] = [q for q in compiled['quads'] if q['bone'] in moving_bones]
    moving_parts = {q['sourcePart'] for q in compiled['quads']}
    compiled['profile'] = None
    compiled['texture'] = 'stardewcraft:textures/block/furniture/sebastian_computer.png'
    write(ASSETS / 'furniture_native/sebastian_computer.json', compiled)

    texture = ASSETS / 'textures/block/furniture/sebastian_computer.png'
    texture.parent.mkdir(parents=True, exist_ok=True)
    texture.write_bytes(png)
    atlas = Image.open(io.BytesIO(png)).convert('RGBA')
    shell = next(e for e in model['elements'] if e['name'] == 'crt_front_shell')
    u0, v0, u1, v1 = shell['faces']['up']['uv']
    u, v = int((u0 + u1 - 6) / 2), int((v0 + v1 - 3) / 2)
    sample = atlas.crop((u, v, u + 6, v + 3))
    if sample.getextrema()[3][0] != 255:
        raise ValueError('The CRT case particle must be opaque')
    sample.resize((16, 16), Image.Resampling.NEAREST).save(texture.with_name('sebastian_computer_particle.png'))

    resolution = (model['resolution']['width'], model['resolution']['height'])
    cubes = [e for e in model['elements'] if e.get('export', True)]
    fixed = [native_element(e, resolution) for e in cubes if e['name'] not in moving_parts]
    boxes = [{'from': e['from'], 'to': e['to']} for e in cubes
             if all(b > a for a, b in zip(e['from'], e['to']))]
    write(ASSETS / 'models/block/furniture/sebastian_computer.json', {
        'parent': 'minecraft:block/block', 'textures': {'shell': MODEL, 'particle': PARTICLE},
        'elements': fixed, 'stardewcraft:collision': {'mode': 'custom', 'boxes': boxes},
    })
    write(ASSETS / 'models/block/furniture/sebastian_computer_empty.json',
          {'textures': {'particle': PARTICLE}, 'elements': []})
    variants = {}
    for i, direction in enumerate(('north', 'east', 'south', 'west')):
        variants[f'facing={direction},part=main'] = {'model': MODEL, 'y': i * 90}
        variants[f'facing={direction},part=extension'] = {'model': MODEL + '_empty'}
    write(ASSETS / 'blockstates/sebastian_computer.json', {'variants': variants})
    print(f'Sebastian computer: {len(fixed)} baked parts, {len(moving_parts)} moving parts, '
          f'{len(compiled["quads"])} animated quads')


if __name__ == '__main__':
    main()

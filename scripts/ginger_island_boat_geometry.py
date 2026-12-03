#!/usr/bin/env python3
"""Reviewed Oct 7 boat geometry corrections, with unchanged painted PNGs.

These are positive cuboid/plane edits. No negative renderer scale or UV atlas
repaint is used. The source annotations also let the ordinary export recover
Willy's canonical named collision profile, then reflect the coarse regions.
"""
import copy
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'assets-src/ginger_island'
TAG = 'stardewcraft:boat_geometry'
REVISION = '2026-10-07'


def mirror_faces(faces, axis):
    """Same face/UV convention as Blockbench Cube.flip, without name changes."""
    opposite = (('west', 'east'), ('up', 'down'), ('south', 'north'))[axis]
    faces[opposite[0]], faces[opposite[1]] = faces[opposite[1]], faces[opposite[0]]
    for side, face in faces.items():
        if 'uv' not in face:
            continue
        horizontal = axis != 1 if side not in ('up', 'down') else axis == 0
        if face.get('rotation', 0) % 180 == 90:
            horizontal = not horizontal
        a = 0 if horizontal else 1
        face['uv'][a], face['uv'][a + 2] = face['uv'][a + 2], face['uv'][a]


def mirror_element(element, axis, pivot):
    a, b = element['from'][axis], element['to'][axis]
    element['from'][axis], element['to'][axis] = round(2 * pivot - b, 10), round(2 * pivot - a, 10)
    if 'origin' in element:
        element['origin'][axis] = round(2 * pivot - element['origin'][axis], 10)
    angles = element.get('rotation')
    if angles:
        for other in range(3):
            if other != axis:
                angles[other] *= -1
    mirror_faces(element['faces'], axis)


def mirror_group(group, axis, pivot):
    group['origin'][axis] = 2 * pivot - group['origin'][axis]
    for other in range(3):
        if other != axis:
            group['rotation'][other] *= -1


def mirror_willy(project):
    result = copy.deepcopy(project)
    for e in result['elements']:
        mirror_element(e, 0, 8)
    for g in result.get('groups', []):
        mirror_group(g, 0, 8)
    return result


def willy_collision_source(project):
    """Return the validated named pre-reflection source and reflection flag."""
    reflected = project.get(TAG, {}).get('willy_reflect_x_about') == 8
    return (mirror_willy(project) if reflected else project), reflected


def willy_collision_boxes(boxes, reflected):
    if not reflected:
        return boxes
    result = copy.deepcopy(boxes)
    for box in result:
        box['from'][0], box['to'][0] = 16 - box['to'][0], 16 - box['from'][0]
    return result


def revise_sources():
    paths = [SOURCE / '01_willy_boat' / (name + '.bbmodel')
             for name in ('willy_boat_damaged', 'willy_boat_repaired')]
    backup = ROOT / 'tmp/ginger-boats-oct7/reference-before'
    backup.mkdir(parents=True, exist_ok=True)
    for path in paths:
        original = path.read_bytes()
        project = json.loads(original)
        if TAG in project:
            continue
        (backup / path.name).write_bytes(original)
        revised = mirror_willy(project)
        revised[TAG] = {'revision': REVISION, 'willy_reflect_x_about': 8,
                        'bow_direction_retained': '+Z', 'boarding_side': '+X',
                        'painted_png_unchanged': True}
        revised[TAG]['reference_before_sha256'] = hashlib.sha256(original).hexdigest()
        path.write_text(json.dumps(revised, ensure_ascii=False, indent=2) + '\n')
        print(path.relative_to(ROOT))


if __name__ == '__main__':
    revise_sources()

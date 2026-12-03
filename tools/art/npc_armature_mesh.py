"""Export Blockbench meshes using the native player's two-bone quad bindings."""
import math


def mesh_quads(mesh, parent, pivot, weighted, influences, width, height, placements, textures):
    if any(mesh.get('rotation', [])) or mesh.get('scale', [1, 1, 1]) != [1, 1, 1]:
        raise ValueError('Bake mesh rotation and scale before export: ' + mesh['name'])
    offset = [a + b for a, b in zip(pivot, mesh.get('origin', [0, 0, 0]))]
    weight_prefix = mesh['uuid'][:6] + ':'
    result = []
    for face in mesh['faces'].values():
        texture = face.get('texture')
        if texture is None:
            continue
        if type(texture) is not int or not 0 <= texture < len(placements):
            raise ValueError('Invalid mesh texture')
        atlas_x, atlas_y, texture_width, texture_height = placements[texture]
        keys = list(face['vertices'])
        if len(keys) not in (3, 4):
            raise ValueError('Triangulate mesh polygons before export')
        if len(keys) == 3:
            # Minecraft's quad stream can represent a triangle with a repeated last vertex.
            keys.append(keys[-1])
        corners, weights = [], []
        for key in keys:
            position = mesh['vertices'][key]
            u, v = face['uv'][key]
            if len(position) != 3 or not all(map(math.isfinite, position)):
                raise ValueError('Invalid mesh position: ' + mesh['name'])
            if not (0 <= u <= texture_width and 0 <= v <= texture_height):
                raise ValueError('Invalid mesh UV: ' + mesh['name'])
            xyz = [a + b for a, b in zip(position, offset)]
            corners.append(xyz + [(atlas_x + u) / width, (atlas_y + v) / height])
            binding = influences.get(weight_prefix + key, {})
            if weighted and abs(sum(binding.values()) - 1) > 1e-5:
                raise ValueError('Missing or unnormalized vertex weights: ' + mesh['name'])
            weights.append(binding)
        bones = sorted({bone for binding in weights for bone in binding})
        if len(bones) > 2:
            raise ValueError('Split faces spanning more than two skin influences')
        edge_a, edge_b = [[corners[i][j] - corners[0][j] for j in range(3)] for i in (1, 2)]
        ax, ay, az = edge_a
        bx, by, bz = edge_b
        normal = [ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx]
        length = math.hypot(*normal)
        if length < 1e-9:
            raise ValueError('Degenerate mesh face: ' + mesh['name'])
        quad = dict(
            bone=bones[0] if bones else parent, vertices=corners,
            normal=[v / length for v in normal], sourcePart=mesh['name'],
            translucent=False, cull=textures[texture].get('render_sides') == 'front',
        )
        if len(bones) == 2:
            upper, lower = bones
            quad['skin'] = dict(upper=upper, lower=lower, weights=[b.get(lower, 0) for b in weights])
        result.append(quad)
    return result

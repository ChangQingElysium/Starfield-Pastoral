"""Partition the head's front surface so stationary eye pixels never compete for depth."""
from math import floor

from npc_texture_atlas import rgba


def compose_eyes(quads, bones, animated, png, width, height, clips):
    def front(q):
        return q['normal'] == [0, 0, -1] and not q['translucent']

    masks = [q for q in quads if front(q) and q['sourcePart'] in ('mask_left', 'mask_right')
             and q['bone'] >= 0 and bones[q['bone']]['name'] in
             ('lid_left', 'lid_right', 'eyelid_left', 'eyelid_right')]
    head = next((q for q in quads if front(q) and q['sourcePart'] in
                 ('head', 'head_base', 'head_under_visor', 'shadow_face', 'face', 'continuous_body')), None)
    if head is None or head['bone'] < 0:
        return quads

    def fixed(bone):
        while bone >= 0 and bone != head['bone']:
            if bone in animated or any(bones[bone]['rotation']):
                return False
            bone = bones[bone]['parent']
        return bone == head['bone']

    def rectangle(q):
        (r,t,z,*_), (r2,b,z2,*_), (l,b2,z3,*_), (l2,t2,z4,*_) = q['vertices']
        return r == r2 and l == l2 and b == b2 and t == t2 and z == z2 == z3 == z4 and l < r and b < t

    if not rectangle(head):
        return quads
    right, top, depth = head['vertices'][0][:3]
    left, bottom = head['vertices'][2][:2]
    layers = []
    moving_depth = depth - .18
    for q in quads:
        if not front(q) or not rectangle(q):
            continue
        name = q['sourcePart'].lower()
        if not name.startswith(('eye', 'pupil', 'iris', 'brow', 'upper_eye', 'closed_eye', 'left eye', 'right eye')):
            continue
        r, t, z = q['vertices'][0][:3]
        l, b = q['vertices'][2][:2]
        if not (depth-.18 <= z <= depth and left <= l < r <= right and bottom <= b < t <= top):
            continue
        if fixed(q['bone']):
            layers.append(q)
        else:
            moving_depth = max(moving_depth, z)
    layers = sorted((q for q in layers if q['vertices'][0][2] >= moving_depth),
                    key=lambda q: -q['vertices'][0][2])
    # Only substitute the standard blink rig: the Z key exposes the mask and
    # Y scale closes it from its top edge. Other authored motion stays geometric.
    supported = {m['bone'] for m in masks}
    for clip in clips.values():
        for track in clip['tracks']:
            bone = track['bone']
            if bone not in supported:
                continue
            channel = track['channel']
            axes = {'position': (0, 1), 'scale': (0, 2), 'rotation': (0, 1, 2)}[channel]
            neutral = 1 if channel == 'scale' else 0
            if any(key[field][axis] != neutral for key in track['keys']
                   for field in ('before', 'after') for axis in axes):
                supported.discard(bone)
    masks = [m for m in masks if rectangle(m) and m['bone'] in supported
             and abs(bones[m['bone']]['origin'][1] - m['vertices'][0][1]) < 1e-5
             and left <= m['vertices'][2][0] < m['vertices'][0][0] <= right
             and bottom <= m['vertices'][2][1] < m['vertices'][0][1] <= top
             and abs(m['vertices'][0][2] - depth) < .2]
    if not layers and not masks:
        return quads

    # Preserve fractional outlines, flipped UVs and transparent texels. The resulting
    # rectangles still sample their original UVs, including repeats on stretched planes.
    _, _, rows = rgba(png)
    xs, ys = {left, right}, {bottom, top}
    def uv(q, x, y):
        r,t,_,u,v = q['vertices'][0]
        l,b,_,u1,v1 = q['vertices'][2]
        return u+(u1-u)*(r-x)/(r-l), v+(v1-v)*(t-y)/(t-b)

    for q in [*layers, *masks]:
        r,t,_,u,v = q['vertices'][0]
        l,b,_,u1,v1 = q['vertices'][2]
        xs.update((l,r))
        ys.update((b,t))
        # Only a cutout needs additional boundaries inside its rectangle.
        ax,bx = sorted((round(u*width),round(u1*width)))
        ay,by = sorted((round(v*height),round(v1*height)))
        if any(rows[y][4*x+3] != 255 for y in range(ay,by) for x in range(ax,bx)):
            xs.update(r+(l-r)*(i-u*width)/((u1-u)*width) for i in range(ax+1,bx))
            ys.update(t+(b-t)*(i-v*height)/((v1-v)*height) for i in range(ay+1,by))
    xs, ys = sorted(xs), sorted(ys)
    grid = []
    for b,t in zip(ys,ys[1:]):
        row = []
        for l,r in zip(xs,xs[1:]):
            x,y=(l+r)/2,(b+t)/2
            visible = head
            for q in layers:
                qr,qt=q['vertices'][0][:2]
                ql,qb=q['vertices'][2][:2]
                if ql < x < qr and qb < y < qt:
                    u,v=uv(q,x,y)
                    alpha=rows[floor(v*height)][floor(u*width)*4+3]
                    if alpha not in (0,255):
                        return quads
                    if alpha:
                        visible=q
            lid = next((m for m in masks if m['vertices'][2][0] < x < m['vertices'][0][0]
                        and m['vertices'][2][1] < y < m['vertices'][0][1]), None)
            if lid is not None:
                u, v = uv(lid, x, y)
                alpha = rows[floor(v * height)][floor(u * width) * 4 + 3]
                if alpha not in (0, 255):
                    return quads
                if not alpha:
                    lid = None
            row.append((visible, lid))
        grid.append(row)

    # Coalesce adjacent cells with the same UV transform before emitting quads.
    patches = []
    for y, row in enumerate(grid):
        for x, owner in enumerate(row):
            if owner is None:
                continue
            end_x, end_y = x+1, y+1
            while end_x < len(row) and row[end_x] == owner:
                end_x += 1
            while end_y < len(grid) and all(q == owner for q in grid[end_y][x:end_x]):
                end_y += 1
            for occupied in grid[y:end_y]:
                occupied[x:end_x] = [None]*(end_x-x)
            l,r,b,t = xs[x],xs[end_x],ys[y],ys[end_y]
            surface, lid = owner
            vertices = [[px, py, depth, *uv(surface,px,py)] for px,py in ((r,t),(r,b),(l,b),(l,t))]
            patch = {**surface, 'bone': head['bone'], 'vertices': vertices}
            if lid:
                patch['eyelid'] = dict(bone=lid['bone'], top=lid['vertices'][0][1],
                                       bottom=lid['vertices'][2][1], uv=[*uv(lid,r,t), *uv(lid,l,b)])
            patches.append(patch)
    replaced = {id(q) for q in [head,*layers,*masks]}
    return [q for q in quads if id(q) not in replaced] + patches

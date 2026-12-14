"""Rest-pose block geometry, following StardewCraft's BlockbenchDecoder and NativeNpcPose."""
from functools import lru_cache
import json
import numpy as np


def transform(pivot, angles):
    origin = np.asarray(pivot) * [-1,1,1]
    x,y,z = np.radians(np.asarray(angles)*[-1,-1,1])
    cx,cy,cz = np.cos([x,y,z])
    sx,sy,sz = np.sin([x,y,z])
    mat = np.eye(4)
    mat[:3,:3] = [[cz*cy, cz*sy*sx-sz*cx, cz*sy*cx+sz*sx],
                  [sz*cy, sz*sy*sx+cz*cx, sz*sy*cx-cz*sx],[-sy,cy*sx,cy*cx]]
    mat[:3,3] = origin - mat[:3,:3] @ origin
    return mat


@lru_cache(maxsize=48)
def geometry(path):
    geo = json.loads(path.read_bytes())['minecraft:geometry'][0]
    desc = geo['description']
    atlas = np.array([desc['texture_width'],desc['texture_height']])
    bones = {b['name']:b for b in geo['bones']}
    @lru_cache(None)
    def pose(name):
        b = bones[name]
        local = transform(b.get('pivot',[0,0,0]),b.get('rotation',[0,0,0]))
        return pose(b['parent']) @ local if b.get('parent') else local

    names = ['west','east','north','south','up','down']
    faces = np.array([[3,2,0,1],[4,5,7,6],[2,4,6,0],[5,3,1,7],[3,5,4,2],[0,6,7,1]])
    normals = np.array([[-1,0,0],[1,0,0],[0,0,-1],[0,0,1],[0,1,0],[0,-1,0]])
    out = []
    for name,b in bones.items():
        for cube in b.get('cubes',[]):
            origin = np.array(cube['origin'])
            sx,sy,sz = cube['size']
            inflate = cube.get('inflate',b.get('inflate',0))
            x,y,z = -origin[0]-sx-inflate,origin[1]-inflate,origin[2]-inflate
            X,Y,Z = -origin[0]+inflate, y+sy+2*inflate,z+sz+2*inflate
            inverted = (X-x)*(Y-y)*(Z-z) < 0
            points = np.array([(x,y,z),(x,y,Z),(x,Y,z),(x,Y,Z),(X,Y,z),(X,Y,Z),(X,y,z),(X,y,Z)])
            mat = pose(name) @ transform(cube.get('pivot',[0,0,0]),cube.get('rotation',[0,0,0]))
            points = points @ mat[:3,:3].T + mat[:3,3]
            uv = cube['uv']
            box = isinstance(uv,list)
            if box:
                u,v = uv
                a,h,d = np.floor([sx,sy,sz])
                rects = [(u+d+a,v+d,d,h),(u,v+d,d,h),(u+d,v+d,a,h),
                         (u+2*d+a,v+d,a,h),(u+d,v,a,d),(u+d+a,v+d,a,-d)]
            mirror = cube.get('mirror',False)
            for i, side in enumerate(names):
                if not box and side not in uv:
                    continue
                u,v,du,dv = rects[i] if box else (*uv[side]['uv'],*uv[side]['uv_size'])
                turn = 0 if box else uv[side].get('uv_rotation',0)//90
                left,right = (u,u+du) if mirror else (u+du,u)
                coords = np.array([(left,v),(right,v),(right,v+dv),(left,v+dv)])/atlas
                face = i^1 if mirror and (i<2 or (not box and i>=4)) else i
                normal = normals[i]*([-1,1,1] if mirror else [1,1,1])
                out.append((points[faces[face]],np.roll(coords,-turn,axis=0),mat[:3,:3] @ normal,inverted))
    return out

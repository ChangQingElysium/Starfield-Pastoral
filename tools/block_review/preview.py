"""Orthographic cutout render of Java block elements using native face UVs."""
from functools import lru_cache
from io import BytesIO
import math
import json
from geo import geometry
import numpy as np
from PIL import Image

# Corners are in image order (top-left, top-right, bottom-right, bottom-left).
FACES = {
    'north': ((1,1,0),(0,1,0),(0,0,0),(1,0,0)),
    'south': ((0,1,1),(1,1,1),(1,0,1),(0,0,1)),
    'west':  ((0,1,0),(0,1,1),(0,0,1),(0,0,0)),
    'east':  ((1,1,1),(1,1,0),(1,0,0),(1,0,1)),
    'up':    ((0,1,0),(1,1,0),(1,1,1),(0,1,1)),
    'down':  ((0,0,1),(1,0,1),(1,0,0),(0,0,0)),
}
CORNERS = {k: np.array(v) for k,v in FACES.items()}


def signed_area(points):
    u, v = points[1] - points[0], points[-1] - points[0]
    return u[0]*v[1] - u[1]*v[0]


def implicit_uv(side, a, b):
    x,y,z = a
    X,Y,Z = b
    return {'down':[x,16-Z,X,16-z], 'up':[x,z,X,Z], 'north':[16-X,16-Y,16-x,16-y],
            'south':[x,16-Y,X,16-y], 'west':[z,16-Y,Z,16-y], 'east':[16-Z,16-Y,16-z,16-y]}[side]


def rotation(rot):
    axis = 'xyz'.index(rot['axis'])
    angle = math.radians(rot['angle'])
    c,s = math.cos(angle), math.sin(angle)
    i,j = (axis+1)%3, (axis+2)%3
    matrix = np.eye(3)
    matrix[i,i], matrix[i,j], matrix[j,i], matrix[j,j] = c,-s,s,c
    if rot.get('rescale') and abs(c) > .001:
        matrix[:,[i,j]] /= abs(c)
    return matrix.T


def resolve(texture, textures):
    seen = set()
    while texture and texture.startswith('#') and texture not in seen:
        seen.add(texture)
        texture = textures.get(texture[1:])
    return texture if texture and not texture.startswith('#') else None


@lru_cache(maxsize=400)
def texture(library, name):
    raw = library.read('textures', name, '.png')
    if not raw and name.startswith(('stardewcraft:festival_signs/', 'stardewcraft:cinema_signs/')):
        raw = library.read('textures', name+'/zh_cn', '.png')
    if not raw:
        return None
    im = Image.open(BytesIO(raw)).convert('RGBA')
    if im.height > im.width and library.read('textures', name, '.png.mcmeta'):
        im = im.crop((0, 0, im.width, im.width))
    return np.array(im)


def render(library, key, view, size):
    # Show the windscreen and passenger doors together on the bus card.
    if key == 'block/bus':
        view = (view + 2) % 4
    yaw = math.radians(32 + view * 90)
    pitch = math.radians(23)
    c,s = math.cos(yaw), math.sin(yaw)
    cp,sp = math.cos(pitch),math.sin(pitch)
    camera = np.array([[-c,0,-s],[-s*sp,cp,c*sp],[s*cp,sp,-c*cp]])
    faces = []
    if key in library.geo:
        path, name = library.geo[key]
        tex = texture(library,name)
        if tex is not None:
            for points,uv,normal,inverted in geometry(path):
                pts = points @ camera.T
                area = signed_area(pts)
                if (area if inverted else abs(area)) > 1e-7:
                    faces.append((pts,tex,uv,0,.87+.13*max(0,normal[1])))
    for ref, xrot, yrot, offset in library.components(key):
        elements, textures = library.model(ref)
        state_rot = None
        if xrot or yrot:
            state_rot = rotation({'axis':'x','angle':-xrot}) @ rotation({'axis':'y','angle':-yrot})
        for elem in elements:
            if '_quad' in elem:
                vertices = np.array(elem['_quad']).reshape(4,5)
                points = vertices[:,:3]
                if state_rot is not None:
                    points = (points-8) @ state_rot + 8
                pts = (points+offset) @ camera.T
                name = resolve(elem['texture'],elem.get('_textures',textures))
                tex = texture(library,name) if name else None
                if tex is None:
                    continue
                uv = vertices[:,3:5]
                # Imported meshes also contain trapezoids and triangular faces.
                for indices in ((0,1,2),(0,2,3)):
                    p = pts[list(indices)]
                    # Minecraft bakes the authored winding, including inward shells
                    # and explicit opposite faces on thin leaves.
                    if signed_area(p) > 1e-7:
                        faces.append((p,tex,uv[list(indices)],0,1))
                continue
            a,b = np.array(elem['from']),np.array(elem['to'])
            rot = elem.get('rotation')
            matrix = rotation(rot) if rot and rot.get('axis') in ('x','y','z') else None
            affine = np.array(elem['transform']).reshape(4,4) if 'transform' in elem else None
            for side, face in elem.get('faces', {}).items():
                if side not in CORNERS:
                    continue
                name = resolve(face.get('texture'), elem.get('_textures',textures))
                tex = texture(library, name) if name else None
                if tex is None:
                    continue
                pts = a + (b-a)*CORNERS[side]
                if matrix is not None:
                    origin = np.array(rot.get('origin',[8,8,8]))
                    pts = (pts-origin) @ matrix + origin
                if affine is not None:
                    pts = pts @ affine[:3,:3] + affine[3,:3]
                if state_rot is not None:
                    pts = (pts-8) @ state_rot + 8
                pts = (pts + offset) @ camera.T
                # FACES follows UV image order, clockwise on an exterior face.
                if signed_area(pts) >= -1e-7:
                    continue
                shade = 1 if elem.get('shade') is False else {'up':1,'down':.65,'north':.94,'south':.9,'west':.8,'east':.84}[side]
                uv = face.get('uv',implicit_uv(side,a,b))
                faces.append((pts,tex,uv,face.get('rotation',0)//90,shade))
    if key in library.native:
        data = json.loads(library.native[key].read_bytes())
        name = data['texture'].replace(':textures/', ':').removesuffix('.png')
        tex = texture(library, name)
        if tex is not None:
            for quad in data['quads']:
                vertices = np.array(quad['vertices'])
                normal = np.array(quad['normal'])
                pts = vertices[:,:3] @ camera.T
                area = signed_area(pts)
                if (area if quad.get('cull', True) else abs(area)) <= 1e-7:
                    continue
                faces.append((pts,tex,vertices[:,3:5],0,.88 + .12 * max(0,normal[1])))
    if not faces:
        return None
    allpts = np.concatenate([f[0] for f in faces])
    lo,hi = allpts.min(axis=0),allpts.max(axis=0)
    scale = size * .85 / max(*(hi-lo)[:2], .01)
    center = (hi+lo)/2
    out = np.zeros((size,size,4), dtype=np.uint8)
    depth = np.full((size,size), -np.inf)
    # Far-to-near improves overlapping translucent surfaces; depth-test all samples.
    for pts,tex,uv,turn,shade in sorted(faces,key=lambda f:f[0][:,2].mean()):
        p = (pts-center) * np.array([scale,-scale,1]) + [size/2,size/2,0]
        x,y = np.maximum(np.floor(p[:,:2].min(axis=0)).astype(int),0)
        X,Y = np.minimum(np.ceil(p[:,:2].max(axis=0)).astype(int),size)
        if X<=x or Y<=y:
            continue
        xx,yy = np.ogrid[y:Y,x:X]
        dx,dy = yy+.5-p[0,0],xx+.5-p[0,1]
        u,v = p[1]-p[0],p[-1]-p[0]
        den = u[0]*v[1]-u[1]*v[0]
        b1,b2 = (dx*v[1]-dy*v[0])/den,(u[0]*dy-u[1]*dx)/den
        z = p[0,2]+b1*u[2]+b2*v[2]
        visible = (b1>=0)&(b1<=1)&(b2>=0)&(b2<=1)&(z>=depth[y:Y,x:X])
        if len(p) == 3:
            visible &= b1+b2<=1
        if not visible.any():
            continue
        for _ in range(turn%4):
            b1,b2 = b2,1-b1
        if isinstance(uv, np.ndarray):
            tx = uv[0,0] + b1*(uv[1,0]-uv[0,0]) + b2*(uv[-1,0]-uv[0,0])
            ty = uv[0,1] + b1*(uv[1,1]-uv[0,1]) + b2*(uv[-1,1]-uv[0,1])
        else:
            tx = (uv[0]+b1*(uv[2]-uv[0]))/16
            ty = (uv[1]+b2*(uv[3]-uv[1]))/16
        rgba = tex[(np.floor(ty*tex.shape[0]).astype(int))%tex.shape[0],
                   (np.floor(tx*tex.shape[1]).astype(int))%tex.shape[1]]
        mask = visible & (rgba[:,:,3]>0)
        pixels = rgba[mask].copy()
        pixels[:,:3] = pixels[:,:3]*shade
        translucent = pixels[:,3] < 255
        if translucent.any():
            back = out[y:Y,x:X][mask][translucent].astype(float)
            front = pixels[translucent].astype(float)
            alpha = front[:,3:4]/255
            behind = (1-alpha)*back[:,3:4]/255
            pixels[translucent,:3] = (front[:,:3]*alpha + back[:,:3]*behind)/(alpha+behind)
            pixels[translucent,3] = ((alpha+behind)*255).ravel()
        out[y:Y,x:X][mask] = pixels
        depth[y:Y,x:X][mask] = z[mask]
    if not out[:,:,3].any():
        return None
    buf = BytesIO()
    image = Image.fromarray(out)
    bounds = image.getchannel('A').getbbox()
    image = image.crop(bounds)
    factor = size*.85/max(image.size)
    image = image.resize(tuple(max(1,round(n*factor)) for n in image.size),Image.Resampling.NEAREST)
    framed = Image.new('RGBA',(size,size))
    framed.paste(image,((size-image.width)//2,(size-image.height)//2))
    framed.save(buf,format='PNG')
    return buf.getvalue()

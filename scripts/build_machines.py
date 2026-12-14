"""Compile the 1.21.1 industrial cuboids and their pixel-aligned UV sheets.
Run from the repository root with Python 3.11+. No third-party dependencies.
Coordinates in the design functions are in sixteenths, viewed from +Z.
"""
from collections import defaultdict
from pathlib import Path
from math import atan2, hypot, pi
import json
import random
import struct
import zlib

ASSETS = Path('src/main/resources/assets/offense_armer')
MODELS = ASSETS / 'models'
SIZE = 512
COLORS = dict(
    ink='19232f', rubber='253340', iron='465363', slate='647384', zinc='9aabba',
    silver='c2cfd5', ivory='dedfd6', white='f0f1e7', petrol='1e5863', navy='243e51',
    blue='177781', aqua='30b5b4', ice='88ece3', cyan='65fff0', glass='2e91b2',
    heat='ff6b19', ember='ffae34', hot='ffe492', gold='eea331', ochre='c77928',
    copper='c76838', bronze='824332', charcoal='323942', graphite='3c414a', cream='ebd5a1',
    red='ef4f39', dark='101820', vent='293641', fan='34414e', grill='293441',
    hazard='212936', lcd='102e3d', volts='28292d', n2='dfebe7', tag='283740',
    gauge='153745', rib='344653', coil='a5532e', socket='242631', hatch='8495a5',
    dots='273039', cap='ffb042', radiator='263441', window='21899f')
COLORS = {k: bytes.fromhex(v) for k, v in COLORS.items()}
GLOW = {'heat': 12, 'hot': 15, 'ember': 14, 'cyan': 14, 'ice': 11,
        'lcd': 10, 'gauge': 10, 'window': 9, 'volts': 10}
GLYPHS = {
    'N': ['10001','11001','11001','10101','10011','10011','10001'],
    '2': ['11110','00001','00001','01110','10000','10000','11111'],
    'G': ['01111','10000','10000','10111','10001','10001','01110'],
    '1': ['00100','01100','00100','00100','00100','00100','01110'],
    '0': ['01110','10001','10011','10101','11001','10001','01110']}


def png(path, rows, channels=3):
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data))
    header = struct.pack('>IIBBBBB', len(rows[0]) // channels, len(rows), 8, 2 if channels == 3 else 6, 0, 0, 0)
    raw = b''.join(b'\0' + bytes(row) for row in rows)
    path.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))


def glyph(words, x, y, w, h):
    tw = len(words)*6-1
    scale = max(1, min((w-2)//tw, (h-2)//7))
    x = (x-(w-tw*scale)//2)//scale
    y = (y-(h-7*scale)//2)//scale
    return 0 <= x < tw and 0 <= y < 7 and x%6 < 5 and GLYPHS[words[x//6]][y][x%6] == '1'


def texel(m, x, y, w, h, noise):
    u, v = (x+.5)/w, (y+.5)/h
    a, b = min(x, w-1-x), min(y, h-1-y)
    d = min(a, b)
    edge = 0
    if w >= 3 and h >= 3:
        if y == 0 or x == 0:
            edge = 16
        if x == w-1 or y == h-1:
            edge = -23
    c = m
    if m in ('vent','grill','radiator') and d > 0:
        k = (x if m == 'radiator' else y) % (3 if m == 'vent' else 4)
        c = ('slate','iron','dark','dark')[k]
    elif m == 'rib':
        c = ('iron','slate','navy','rubber')[x%4]
    elif m == 'coil':
        c = ('bronze','copper','gold','bronze')[y%4]
    elif m in ('fan','socket','cap','hatch'):
        r = hypot(u-.5,v-.5)
        angle = atan2(v-.5,u-.5)
        if m == 'fan':
            if r < .46:
                c = 'ink'
                if .42 < r < .45:
                    c = 'zinc'
                elif r < .12:
                    c = 'silver' if r < .09 else 'rubber'
                elif r < .38:
                    t = (angle*8/(2*pi)+r*1.4)%1
                    c = 'slate' if t < .42 else 'iron' if t < .59 else 'dark'
        elif m == 'hatch':
            if .29 < r < .38:
                c = 'iron'
            if abs(v-.5) < .06 and r < .22:
                c = 'rubber'
        elif m == 'socket':
            c = 'dark' if r < .32 else 'bronze' if r < .40 else 'rubber'
        else:
            c = 'bronze' if a == 0 or b == 0 else 'gold'
            if .15 < u < .85 and .15 < v < .85:
                c = 'charcoal'
                if abs((u-.5) - (v-.5)*.18) < .22 and (x+int((v-.5)*3))%3==1 and .24 < v < .76:
                    c = 'ember'
    elif m == 'hazard':
        c = 'gold' if (x+y)%9 < 5 else 'rubber'
    elif m == 'dots':
        c = 'ink' if (x+2*(y//3))%4 < 2 and y%3 else 'iron'
    elif m == 'window':
        c = 'ice' if x == 1 or y == 1 else 'glass' if u > .8 else 'aqua' if u < .36 else 'blue'
        if (y%4 == 0 and x < 3) or (y%8 == 0 and x < 5):
            c = 'cyan'
    elif m in ('lcd','volts'):
        lit = 'cyan' if m == 'lcd' else 'ember'
        if y == 2 and 2 <= x <= w//3:
            c = lit
        if b == 2 and x > w-6:
            c = 'ice'
        if 1 < x < w-1 and x%3 and h*0.3 < y < h-2 and h-y <= 4+((x//3)*7)%max(2,h//2):
            c = lit
        if y == h-2 and 1 < x < w-2:
            c = 'slate'
    elif m in ('n2','tag'):
        if glyph('N2' if m == 'n2' else 'G01', x,y,w,h):
            c = 'navy' if m == 'n2' else 'cream'
    elif m == 'gauge':
        if a and y%4 < 3 and b:
            c = 'cyan' if v > .22 else 'blue'
    elif m in ('ember','heat','hot','cyan','ice'):
        c = ('hot' if m in ('ember','heat') else 'white') if y == h//2 and h > 3 else m
    elif m in ('copper','aqua','silver','blue','ochre','gold'):
        edge += (14 if v < .33 else -9 if v > .66 else 0) if w > h else (10 if u < .32 else -10 if u > .72 else 0)
    if m in ('iron','ivory','graphite','slate','petrol','navy','zinc','charcoal','fan','hatch','gold','n2'):
        if min(w,h) >= 11 and a in (1,2) and b in (1,2):
            c = 'rubber' if b == 1 else 'slate'
        elif min(w,h) >= 15 and d == 0:
            edge -= 16
    return bytes(max(0,min(255,k+edge+noise)) for k in COLORS[c])


class Sheet:
    def __init__(self):
        self.rows = [bytearray(COLORS['ink']*SIZE) for _ in range(SIZE)]
        self.sizes = {}
        self.shelves = []

    def uv(self, name, w, h):
        w,h = max(2,round(3*w)),max(2,round(3*h))
        key = (name,w,h)
        if key not in self.sizes:
            px,py = w+4,h+4
            shelf = min((s for s in self.shelves if s[2] >= py and s[0]+px <= SIZE),
                        key=lambda s:s[2],default=None)
            if not shelf:
                shelf = [0,sum(s[2] for s in self.shelves),py]
                self.shelves.append(shelf)
            left,top = shelf[0]+2,shelf[1]+2
            shelf[0] += px
            assert top+h+2 <= SIZE, key
            rng = random.Random(str(key))
            for y in range(-2,h+2):
                for x in range(-2,w+2):
                    off = (left+x)*3
                    self.rows[top+y][off:off+3] = texel(name,max(0,min(w-1,x)),max(0,min(h-1,y)),w,h,rng.randint(-5,5))
            self.sizes[key] = [16*k/SIZE for k in (left,top,left+w,top+h)]
        return self.sizes[key]


# Each face defines a normal axis, then the signed axes of increasing U and V.
AXES = dict(north=(-3,-1,-2), south=(3,1,-2), west=(-1,3,-2),
            east=(1,-3,-2), up=(2,1,3), down=(-2,1,-3))


class Machine:
    def __init__(self, depth):
        self.depth = depth
        self.parts = []
        self.turn = 0
        self.sheet = Sheet()

    def box(self, lo, hi, mat, **faces):
        # Rotate in design space around the whole machine, then turn its front north.
        facing = dict(north='east',east='south',south='west',west='north',up='up',down='down')
        for _ in range(self.turn+2):
            lo,hi = (32-hi[2],lo[1],lo[0]),(32-lo[2],hi[1],hi[0])
            faces = {facing[k]:v for k,v in faces.items()}
        if self.depth != 32:
            lo,hi = (*lo[:2],lo[2]-16),(*hi[:2],hi[2]-16)
        assert all(l<h for l,h in zip(lo,hi)), (lo,hi)
        self.parts.append((lo,hi,mat,faces))

    def drum(self, x,z, bottom, top, radius, mat, **faces):
        cut = max(.5,round(radius*.6)*.5)
        self.box((x-radius+cut,bottom,z-radius),(x+radius-cut,top,z+radius),mat,**faces)
        for dx in (-radius,radius-cut):
            self.box((x+dx,bottom,z-radius+cut),(x+dx+cut,top,z+radius-cut),mat)

    def ring(self, y, height, outer, inner, mat):
        # Merge horizontal runs of the stepped annulus, leaving the shaft open.
        def inside(x,z,r):
            a,b = max(abs(x),abs(z)),min(abs(x),abs(z))
            return a < r and (a < r-2 or b < r-2)
        runs = {}
        for dz in range(-outer,outer):
            start = None
            for dx in range(-outer,outer+1):
                x,z = dx+.5,dz+.5
                if inside(x,z,outer) and not inside(x,z,inner):
                    if start is None:
                        start = dx
                elif start is not None:
                    last = runs.get((start,dx,dz),dz)
                    runs.pop((start,dx,dz),None)
                    runs[start,dx,dz+1] = last
                    start = None
        for (x1,x2,z2),z1 in runs.items():
            self.box((16+x1,y,16+z1),(16+x2,y+height,16+z2),mat)

    def emit(self, count, texture, prefix, item):
        # Split boxes on block boundaries. Keep original UVs so decals never restart at a seam.
        pieces = defaultdict(list)
        atlas = self.sheet
        for index,(lo,hi,mat,styles) in enumerate(self.parts):
            quads = {}
            for name,(normal,u,v) in AXES.items():
                a,b,c = abs(normal)-1,abs(u)-1,abs(v)-1
                plane = (hi if normal>0 else lo)[a]
                def hides(other):
                    p,q,_,_ = other
                    crosses = p[a]<=plane<q[a] if normal>0 else p[a]<plane<=q[a]
                    return crosses and p[b]<=lo[b] and p[c]<=lo[c] and q[b]>=hi[b] and q[c]>=hi[c]
                if any(hides(other) for other in self.parts[:count if index<count else len(self.parts)]):
                    continue
                # Subtract adjoining boxes too: several plates can jointly hide a face.
                open_rects = [(lo[b],lo[c],hi[b],hi[c])]
                for l,h,_,_ in self.parts[:count if index<count else len(self.parts)]:
                    if not (l[a]<=plane<h[a] if normal>0 else l[a]<plane<=h[a]):
                        continue
                    if h[b]<=lo[b] or l[b]>=hi[b] or h[c]<=lo[c] or l[c]>=hi[c]:
                        continue
                    left = []
                    for x,y,r,s in open_rects:
                        x1,y1,x2,y2 = max(x,l[b]),max(y,l[c]),min(r,h[b]),min(s,h[c])
                        if x1>=x2 or y1>=y2:
                            left.append((x,y,r,s))
                            continue
                        if x1>x: left.append((x,y,x1,s))
                        if x2<r: left.append((x2,y,r,s))
                        if y1>y: left.append((x1,y,x2,y1))
                        if y2<s: left.append((x1,y2,x2,s))
                    open_rects = left
                    if not open_rects:
                        break
                if not open_rects:
                    continue
                paint = styles.get(name,mat)
                uv = atlas.uv(paint,hi[b]-lo[b],hi[c]-lo[c])
                quads[name] = (paint,uv)
            for x in (0,16):
                for z in range(0,self.depth,16):
                    origin = (x,0,z)
                    p = [max(m,n) for m,n in zip(lo,origin)]
                    q = [min(m,n+16) for m,n in zip(hi,origin)]
                    if any(b<=a for a,b in zip(p,q)):
                        continue
                    faces = {}
                    for name,(paint,uv) in quads.items():
                        normal,u,v = AXES[name]
                        a = abs(normal)-1
                        if (q[a]!=hi[a] if normal>0 else p[a]!=lo[a]):
                            continue
                        rect = list(uv)
                        for k,t in enumerate([u,v]):
                            j = abs(t)-1
                            scale = (uv[k+2]-uv[k])/(hi[j]-lo[j])
                            offset = (p[j]-lo[j],hi[j]-q[j])
                            rect[k] = round(uv[k]+scale*offset[t<0],6)
                            rect[k+2] = round(uv[k+2]-scale*offset[t>0],6)
                        face = dict(texture='#skin',uv=rect)
                        if paint in GLOW:
                            face['neoforge_data'] = dict(block_light=GLOW[paint],ambient_occlusion=False)
                        faces[name] = face
                    if faces:
                        pieces[x,z,index>=count].append(dict(
                            **{'from':[a-b for a,b in zip(p,origin)]},
                            to=[a-b for a,b in zip(q,origin)],faces=faces))
        combined = []
        for (x,z,on),elements in pieces.items():
            suffix = ('s' if z else 'n')+('e' if x else 'w') if self.depth==32 else ('right' if x else 'left')
            key = prefix+suffix+('_on' if on else '')
            self.save('block/'+key,texture,elements)
            for e in elements:
                copy = dict(e)
                for k in ['from','to']:
                    copy[k] = [8+(a+b-c)/2 for a,b,c in zip(e[k],(x,0,z),(16,8,self.depth/2))]
                combined.append(copy)
        self.save('item/'+item,texture,combined,True)
        png(ASSETS/'textures/block'/f'{texture}.png',atlas.rows)
        print(item,len(combined),'elements',sum(len(e['faces']) for e in combined),'outer faces')

    def save(self,name,texture,elements,icon=False):
        path = MODELS/(name+'.json')
        main = dict(parent='minecraft:block/block',textures=dict(particle='#skin',skin='offense_armer:block/'+texture))
        if icon:
            main['display'] = dict(gui=dict(rotation=[28,218,0],translation=[0,0,0],
                                            scale=[.76]*3 if self.depth==32 else [.91]*3),
                                   fixed=dict(rotation=[0,180,0],scale=[.9]*3))
        header = json.dumps(main,indent=2)[:-2]
        body = ',\n'.join('    '+json.dumps(e,separators=(',',':')) for e in elements)
        path.write_text(header+',\n  "elements": [\n'+body+'\n  ]\n}\n',encoding='utf8',newline='\n')


def nitrogen():
    m = Machine(16)
    box = m.box
    # Twin skids and an inset service plinth.
    for x in (1,13,26):
        box((x,0,1),(x+5,1.5,15),'rubber')
    box((.5,1.5,.5),(31.5,2.5,15.5),'iron',south='rib',north='rib')
    box((1,2.5,1),(31,3,15),'zinc')
    # Compressor: porcelain panels around a dark, recessed instrument bay.
    box((1,3,1),(15,14.5,14),'navy',west='radiator',north='grill')
    box((1,3,14),(15,5,15),'petrol',south='vent')
    box((1,5,14),(15,13.5,14.5),'rubber')
    for x in (1,13.5):
        box((x,5,14.5),(x+1.5,13.5,15.5),'ivory')
    box((2.5,5,14.5),(13.5,6.5,15.25),'ivory')
    box((2.5,6.5,14.5),(9,13.5,15),'ivory',south='n2')
    box((9.5,8.5,14.5),(13,13,15.25),'ink',south='lcd')
    box((9.5,7,14.5),(11.5,8,15.25),'cyan')
    box((12,7,14.5),(13,8,15.25),'gold')
    box((1,13.5,14),(15,14.5,15.5),'blue')
    box((1,14.5,1),(15,15,15.5),'ivory')
    box((3,15,3),(13,15.5,13),'iron',up='fan')
    for x in (1,13.5):
        box((x,15,1),(x+1.5,16,15.5),'silver')
    for z in (1,12.5):
        box((.5,3,z),(1,14.5,z+1.5),'ivory')
    box((.5,11,2.5),(1,14.5,12.5),'ivory',west='n2')
    box((.5,3,2.5),(1,5,12.5),'blue')
    box((.5,5,2.5),(1,11,4),'slate')
    box((.5,5,11),(1,11,12.5),'slate')
    for x in (1,12.5):
        box((x,3,.5),(x+2.5,14.5,1),'ivory')
    box((3.5,12,.5),(12.5,14.5,1),'blue')
    # Separator backplane, recessed return manifold and input terminal.
    box((15,3,1),(30.5,12,4),'petrol',north='radiator')
    box((15,3,.5),(30.5,4.5,1),'iron')
    box((15,10.5,.5),(30.5,12,1),'silver')
    box((17,5,0),(21,9,1),'gold',north='volts')
    box((21,6,.25),(30,7.5,1),'aqua')
    box((30.5,3,1),(31.5,12,5),'ivory',east='vent')
    box((15,3,4),(16,13,14),'iron',south='aqua')
    # Twin pressure vessels with separate bases, gauge windows and raised collars.
    for x in (19.5,27):
        m.drum(x,9,3,4,3.5,'iron')
        m.drum(x,9,4,5,3.5,'blue')
        m.drum(x,9,5,11,3,'ivory')
        m.drum(x,9,11,12,3.5,'zinc')
        m.drum(x,9,12,13,3,'blue')
        m.drum(x,9,13,13.5,2.5,'silver')
        box((x-1.5,13.5,7.5),(x+1.5,14.5,10.5),'rubber')
        box((x-1,14.5,8),(x+1,16,10),'aqua',up='hatch')
        box((x-1.5,5,12),(x+1.5,11,12.5),'navy')
        box((x-1,5.5,12.5),(x+1,10.5,13),'window')
        box((x-.5,10,13),(x+.5,10.5,13.25),'cyan')
        box((x-1,4,12.5),(x+1,5,14.25),'iron')
    for a,b in ((16.5,18.5),(20,26)):
        box((a,4,14.5),(b,5,15.5),'aqua')
    for x in (15,18.5,26):
        box((x,3.5,14.25),(x+1.5,5.5,15.75),'silver')
    box((15,14.5,8),(18.5,16,10),'aqua')
    box((15,12,8),(16.5,14.5,10),'aqua')
    for a,b in ((20.5,22.5),(24,26)):
        box((a,14.5,8),(b,16,10),'aqua')
    box((22.5,14.25,7.75),(24,16,10.25),'ivory')
    # Return pipe on the tank side.
    box((30,5.5,8),(31.5,10.5,10),'navy')
    box((31.5,6,8),(32,10,10),'aqua')
    for y in (5,10):
        box((30, y,7.5),(32,y+1,10.5),'silver')
    m.emit(len(m.parts),'nitrogen_mk2','psa_nitrogen_generator_','nitrogen_generator')


def geothermal():
    m = Machine(32)
    box = m.box
    # Common bedplate. Four heat exchangers protect the socket at the corners.
    box((1,.5,1),(31,2,31),'rubber')
    box((.5,2,.5),(31.5,4,31.5),'iron',north='rib',south='rib',east='rib',west='rib')
    box((1,4,1),(31,5,31),'graphite')
    box((7,5,7),(25,6,25),'slate')
    for side in range(4):
        m.turn = side
        box((.5,0,23.5),(8.5,2,31.5),'charcoal')
        box((1,5,23),(9,6.5,31),'ochre')
        box((1.5,6.5,23.5),(8.5,10.5,30.5),'rubber',south='coil',west='coil')
        box((1,10.5,23),(9,11.5,31),'gold')
        box((1.5,11.5,23.5),(8.5,12,30.5),'charcoal',up='radiator')
        for dx in (1,7.5):
            box((dx,6.5,30.5),(dx+1.5,10.5,31.5),'iron')
            box((dx,11.5,23),(dx+1.5,12.5,31),'gold')
        for dz in (23,29):
            box((.5,6.5,dz),(1.5,10.5,dz+1.5),'iron')
        # Raised side console flanked by structural braces.
        box((9,5,25),(23,8,30.5),'charcoal',south='vent')
        box((9,4,31),(23,5,31.5),'graphite',south='hazard')
        box((9,8,25),(23,8.5,30),'iron',up='grill')
        for x in (9,21):
            box((x,5,30.5),(x+2,8.5,31.5),'silver')
        box((12,5,30.5),(20,8.5,31.5),'rubber',south='tag' if side%2==0 else 'volts')
        box((12,8.5,29),(20,9,31.5),'gold')
        # A pair of bent copper supply pipes sits in each recessed shoulder.
        for x in (10,20.5):
            box((x,8.5,25),(x+1.5,10,28.5),'copper')
            box((x,8.5,28.5),(x+1.5,9.5,29.5),'bronze')
            box((x-.25,8.5,26),(x+1.75,10.5,27),'zinc')
        box((9,8.5,25.25),(10,9.75,26.75),'copper')
    m.turn = 0
    # Concentric stepped casting. Outer fins, line of hot ceramic, guard lip, inner well.
    m.ring(6,2,9,4,'iron')
    m.ring(8,1,9,5,'bronze')
    m.ring(9,1,9,5,'heat')
    m.ring(10,1.5,9,5,'charcoal')
    m.ring(11.5,1,8,6,'gold')
    m.ring(11.5,1,6,5,'zinc')
    m.ring(8,3.5,5,4,'rubber')
    m.ring(6,1,4,3,'bronze')
    box((13,6,13),(19,6.5,19),'dark',up='socket')
    for m.turn in range(4):
        box((14,9,24),(18,11,25.5),'iron')
        box((14,11.5,23),(18,13,25),'silver')
        box((14.5,12.5,22),(17.5,13,23),'iron')
        box((15,13,23),(17,13.25,24.5),'graphite')
    m.turn = 0
    # Installed rod is a separate multipart layer. A bare station keeps the deep socket.
    split = len(m.parts)
    m.drum(16,16,6.5,11,3.5,'bronze')
    m.drum(16,16,11,12.5,4,'ember')
    m.drum(16,16,12.5,13.5,4.5,'iron')
    m.drum(16,16,13.5,15,3.5,'hot')
    m.drum(16,16,15,16,4,'ochre',up='cap')
    for m.turn in range(4):
        for x in (14,17):
            box((x,13.5,19.5),(x+1,15,20),'charcoal')
        box((15,12.5,20.5),(17,13.5,21),'heat')
    m.emit(split,'thermal_mk2','geo_plant_','geothermal_plant')
    multipart = []
    for part in ('nw','ne','sw','se'):
        model = 'offense_armer:block/geo_plant_'+part
        multipart.append(dict(when=dict(part=part),apply=dict(model=model)))
        multipart.append(dict(when=dict(part=part,has_rod='true'),apply=dict(model=model+'_on')))
    (ASSETS/'blockstates/geothermal_plant.json').write_text(
        json.dumps(dict(multipart=multipart),indent=2)+'\n',encoding='utf8',newline='\n')


def film(slim):
    # Match the 64x64 skin layout at 4x resolution, with one transparent face window.
    rows = [bytearray(256*4) for _ in range(256)]

    def pane(u, v, w, h, window=False):
        w, h = w*4, h*4
        for y in range(h):
            for x in range(w):
                dx, dy = min(x,w-1-x), min(y,h-1-y)
                edge = min(dx, dy)
                color = (115,220,248, 0 if window else 25 + y*28//h)
                if edge == 0:
                    color = (204,255,255, 244 if dx+dy < 6 else 136)
                elif edge == 1:
                    color = (86,224,249,88)
                elif dx+dy == 6 or (h == 48 and y in (34,37) and dx >= 3):
                    color = (167,251,255,210)
                elif not window and (x + y*2) % 39 < 3:
                    color = (207,247,255,70)
                i = (4*u+x)*4
                rows[4*v+y][i:i+4] = bytes(color)

    arm = 3 if slim else 4
    for u,v,w,h,d in [(0,0,8,8,8), (16,16,8,12,4), (0,16,4,12,4),
                      (16,48,4,12,4), (40,16,arm,12,4), (32,48,arm,12,4)]:
        pane(u+d,v,w,d)
        pane(u+d+w,v,w,d)
        for face, width in enumerate((d,w,d,w)):
            pane(u,v+d,width,h,v == 0 and face == 1)
            u += width
    path = ASSETS/'textures/entity'/('nitrogen_film_slim.png' if slim else 'nitrogen_film.png')
    png(path,rows,4)


if __name__ == '__main__':
    nitrogen()
    geothermal()
    film(False)
    film(True)

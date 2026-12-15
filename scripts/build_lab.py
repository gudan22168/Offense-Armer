"""Regenerate lab decor from the repository root with python -B scripts/build_lab.py."""
from pathlib import Path
import json
import random
from build_machines import ASSETS, png

DATA = ASSETS.parents[1] / 'data'
NAMES = {
    'lab_chair': ('实验室座椅', 'Laboratory Chair'),
    'lab_stairs': ('实验室金属墙楼梯', 'Laboratory Metal Stairs'),
    'lab_slab': ('实验室金属墙台阶', 'Laboratory Metal Slab'),
    'lab_door': ('实验室金属门', 'Laboratory Metal Door'),
    'lab_wall': ('实验室金属墙', 'Laboratory Metal Wall'),
    'lab_wall_panel': ('实验室金属墙 · 检修板', 'Laboratory Access Panel'),
    'lab_wall_stripe': ('实验室金属墙 · 蓝色腰线', 'Blue-Banded Laboratory Wall'),
    'lab_wall_base': ('实验室金属墙 · 墙裙', 'Laboratory Wall Skirting'),
    'lab_wall_vent': ('实验室金属墙 · 通风格栅', 'Laboratory Vent Panel'),
    'lab_wall_rib': ('实验室金属墙立柱 · 细', 'Slim Laboratory Wall Rib'),
    'lab_railing': ('实验室金属栏杆', 'Laboratory Metal Railing'),
    'lab_column': ('科技立柱', 'Technology Pillar'),
    'lab_floor': ('实验室地板', 'Laboratory Floor'),
    'lab_ceiling_light': ('实验室吸顶灯', 'Laboratory Ceiling Light'),
}
ID = 'offense_armer:'
FACES = ('north', 'east', 'south', 'west', 'up', 'down')
BLOCK = ID + 'block/'


def save(p, value):
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, ensure_ascii=False, indent=2)+'\n', encoding='utf8', newline='\n')


def state(name, data):
    save(ASSETS/'blockstates'/(name+'.json'), data)


def model(name, elements, skin='lab_metal', item=False):
    folder = 'item' if item else 'block'
    data = dict(parent='minecraft:block/block', textures=dict(particle='#skin', skin=BLOCK+skin))
    if item:
        data['display'] = dict(gui=dict(rotation=[28,224,0], scale=[.8]*3))
    header = json.dumps(data,indent=2)[:-2]
    body = ',\n'.join('    '+json.dumps(e,separators=(',',':')) for e in elements)
    (ASSETS/'models'/folder/(name+'.json')).write_text(
        header+',\n  "elements": [\n'+body+'\n  ]\n}\n', encoding='utf8', newline='\n')


def variant(name, rotation=0):
    v = dict(model=BLOCK+name)
    if rotation:
        v['y'] = rotation
    return v


def basic(name, oriented=False, source=None):
    source = source or name
    variants = {'facing='+side:variant(source,i*90) for i,side in enumerate(FACES[:4])} if oriented else {'':variant(source)}
    state(name, dict(variants=variants))
    save(ASSETS/'models/item'/(name+'.json'),dict(parent=BLOCK+source))


def rgb(s):
    return list(bytes.fromhex(s))


def shade(c, v):
    return [min(255,max(0,x+v)) for x in c]


def sheet(name, colors):
    png(ASSETS/'textures/block'/(name+'.png'), [bytes(sum(row,[])) for row in colors])


def enamel(name):
    # Uninterrupted horizontal enamel bands and recessed edges on service panels.
    seed = random.Random(name)
    tile = name=='lab_floor'
    base = rgb('a2adb9' if tile else 'd6e1e9')
    pixels = [[shade(base,seed.choice([-1,0,0,1])+(0 if tile else 4-y//4))
               for x in range(32)] for y in range(32)]

    def rect(x,y,w,h,c):
        for row in pixels[y:y+h]:
            row[x:x+w] = [rgb(c)]*w

    def frame(x,y,w,h,c):
        rect(x,y,w,1,c)
        rect(x,y+h-1,w,1,c)
        rect(x,y,1,h,c)
        rect(x+w-1,y,1,h,c)

    if tile:
        # NW quadrant, rotated into the other three by placement.
        rect(0,0,32,1,'657480')
        rect(0,0,1,32,'657480')
        rect(1,1,31,1,'b4c2cd')
        rect(1,1,1,31,'b4c2cd')
        rect(2,2,2,1,'8c99a5')
    else:
        frame(0,0,32,32,'b6c5d1')
        rect(0,0,32,1,'8c9dac')
        rect(0,0,1,32,'8c9dac')
        rect(1,1,31,1,'f0f6fa')
        rect(1,1,1,30,'e8f3fa')
        if name=='lab_wall_panel':
            frame(4,5,24,22,'9dadbd')
            frame(5,6,22,20,'ebf5fc')
            rect(8,5,9,2,'c9d5de')
            rect(9,6,7,1,'a9b8c6')
            rect(25,13,3,6,'8399aa')
            rect(26,14,1,4,'576e82')
            for x in (6,24):
                for y in (8,23):
                    rect(x,y,1,1,'8399aa')
        elif name=='lab_wall_stripe':
            for y,c in enumerate(['eef8fc','37547f','527cbd','608dd1','b4c6db','f8ffff']):
                rect(0,y+18,32,1,c)
            rect(0,27,32,1,'a2b2c1')
            rect(0,28,32,1,'f1f7fc')
            rect(5,1,1,9,'b5c4d1')
            rect(5,10,13,1,'b5c4d1')
            rect(18,10,1,8,'b5c4d1')
        elif name=='lab_wall_base':
            for y,c in enumerate(['a3b1c1','718396','ebf3f8','c2ced8','a4b5c3','8b9db2',
                                  '49576e','36455b','55637a','546279','4f5d73','485469','334257']):
                rect(0,19+y,32,1,c)
            rect(24,19,1,13,'4c5c72')
            rect(5,14,2,2,'899bab')
            rect(6,15,1,1,'f8faff')
        elif name=='lab_wall_vent':
            rect(3,6,26,20,'f7ffff')
            rect(3,5,26,20,'778a9f')
            rect(4,6,24,18,'364254')
            for y in range(7,23,3):
                rect(5,y,22,1,'a6baca')
                rect(5,y+1,22,1,'6b8299')
            rect(15,6,2,18,'526379')
    sheet(name,pixels)
    faces={face:dict(texture='#skin',uv=[0,0,16,16], cullface=face) for face in FACES}
    if tile:
        faces['down']['uv']=[0,16,16,0]
    model(name,[{'from':[0,0,0],'to':[16,16,16],'faces':faces}], name)
    basic(name,tile)


# Each metal occupies 32x32 texels. The last two swatches have an emissive face.
METAL = dict(iron='57687c', ink='263545', zinc='8595ac', silver='b5c4d5',
             pearl='d7e1ea',white='edf5fd',trim='9c8a88', shadow='3d485c',
             rail='de8f36',honey='f6b348',amber='a25a24', blue='315787',
             aqua='57d4ed', lamp='b8eeff', core='edffff', teal='277ca5')


def atlas():
    pixels=[]
    seed=random.Random(622)
    for line in range(4):
        for y in range(32):
            row=[]
            for name in list(METAL)[line*4:line*4+4]:
                for x in range(32):
                    k=seed.choice((-1,0,0,1))
                    if name in ('core','lamp','aqua'):
                        k+=(-14 if x<3 or x>=29 else 3)
                    elif name in ('rail','honey','amber'):
                        k+=10 if y<5 else -17 if y>25 else 0
                    else:
                        k+=[-17,-10,-5,2,4,7,11,10,8,6,4,1,-3,-8,-12,-17][x//2]
                    row.append(shade(rgb(METAL[name]),k))
            pixels.append(row)
    sheet('lab_metal',pixels)


def box(elements,lo,hi,mat,turn=0,skip=(),**faces):
    for _ in range(turn):
        lo,hi=[16-hi[2],lo[1],lo[0]],[16-lo[2],hi[1],hi[0]]
    assert all(-16<=a<b<=32 for a,b in zip(lo,hi))
    obj={'from':lo,'to':hi,'faces':{}}
    for i,side in enumerate(FACES):
        if side in skip:
            continue
        tex=faces.get(side,mat)
        idx=list(METAL).index(tex)
        x,y=idx%4*4,idx//4*4
        face=dict(texture='#skin',uv=[x,y,x+4,y+4])
        if tex in ('aqua','lamp','core'):
            face['neoforge_data']=dict(block_light=11 if tex=='aqua' else 15,ambient_occlusion=False)
        obj['faces'][FACES[(i+turn)%4] if i<4 else side]=face
    elements.append(obj)


def fittings():
    rib=[]
    box(rib,(6.5,0,14.5),(9.5,16,16),'trim',north='silver')
    box(rib,(7,0,14),(9,16,14.5),'pearl')
    box(rib,(6,2,13.5),(10,3,14.5),'iron',north='trim')
    box(rib,(6.5,3,13.5),(9.5,4,14.5),'zinc',north='silver')
    box(rib,(6.5,2,13),(9.5,2.5,13.5),'shadow')
    model('lab_wall_rib',rib)
    basic('lab_wall_rib',True)
    lamp=[]
    box(lamp,(0,15,4),(16,16,12),'iron',down='ink')
    box(lamp,(0,13.75,4.5),(16,15,11.5),'silver',down='shadow')
    box(lamp,(1,13.25,5),(15,13.75,11),'teal',down='lamp')
    for z in (5.5,8.5):
        box(lamp,(1,13,z),(15,13.25,z+2),'aqua',down='core',skip=['up'])
    for x in (0,15):
        box(lamp,(x,13,4.5),(x+1,13.75,11.5),'iron',down='zinc')
    model('lab_ceiling_light',lamp)
    basic('lab_ceiling_light',True)
    save(ASSETS/'models/item/lab_ceiling_light.json',dict(parent=BLOCK+'lab_ceiling_light',
         display=dict(gui=dict(rotation=[-34,210,0],translation=[0,-4,0],scale=[.9]*3))))


def rail():
    post=[]
    box(post,(6,0,6),(10,2,10),'amber',up='honey')
    box(post,(7,2,7),(9,14,9),'rail',east='amber',west='amber')
    box(post,(6.5,14,6.5),(9.5,16,9.5),'honey')
    model('lab_railing_post',post)
    def arm(out,turn):
        for y,h,w,z,mat in [(14,2,3,6.5,'honey'),(11,1,1,7,'rail'),(4,1,1,7,'rail'),(2,1,1.5,7,'amber')]:
            box(out,(8-w/2,y,0),(8+w/2,y+h,z),mat,turn,skip=('north','south'),up='honey',down='amber')
    north=[]
    arm(north,0)
    model('lab_railing_side',north)
    parts=[dict(apply=variant('lab_railing_post'))]
    for i,side in enumerate(FACES[:4]):
        parts.append(dict(when={side:'true'},apply=variant('lab_railing_side',90*i)))
    # Model a 45-degree span between two posts one block apart and one block down.
    # Trim both ends into the posts. The horizontal rails stop at the junction.
    slope=[]
    for y,h,w,mat in [(7,1.42,2.7,'honey'),(3,.78,.92,'rail')]:
        length=7.5*2**.5
        box(slope,(8-w/2,y-h/2,-length),(8+w/2,y+h/2,length),mat,down='amber')
        slope[-1]['rotation']=dict(origin=[8,y,0],axis='x',angle=-45)
    model('lab_railing_slope',slope)
    for i,side in enumerate(FACES[:4]):
        parts.append(dict(when=dict(slope=side),apply=variant('lab_railing_slope',90*i)))
    state('lab_railing',dict(multipart=parts))
    item=post.copy()
    for n in (1,3):
        box(item,(6.5,14,0),(9.5,16,6.5),'honey',n,skip=('south',))
        box(item,(7,1,0),(9,14,1.5),'rail',n)
        for y in (2,4,11):
            box(item,(7.5,y,1.5),(8.5,y+1,7),'rail',n,skip=('north','south'))
    model('lab_railing',item,item=True)


def column():
    # Bodies extend through block boundaries. Only the two outer ends get a collar.
    for up in (False,True):
        for down in (False,True):
            els=[]
            low,high= (0 if down else 3),(16 if up else 13)
            box(els,(3,low,3),(13,high,13),'silver',skip=FACES[:4])
            for n in range(4):
                box(els,(3,low,1),(13,high,3),'silver',n,skip=('south',),north='pearl')
                box(els,(2,low,2),(3,high,3),'zinc',n,skip=('south','east'))
                box(els,(5,low,.8),(8,high,1),'shadow',n,skip=('south',))
                box(els,(5.75,low,.7),(7.25,high,.8),'teal',n,skip=('south',),north='aqua')
                box(els,(10.25,low,.85),(11,high,1),'iron',n,skip=('south',))
            for cap,y in [(not down,0),(not up,13)]:
                if not cap:continue
                bottom=y==0
                box(els,(0,y,0),(16,y+3,16),'iron',up='zinc',down='shadow',skip=FACES[:4])
                for n in range(4):
                    for j,(a,b,color) in enumerate([(0,1,'shadow'),(1,2.5,'silver'),(2.5,3,'ink')]):
                        l,h=(a,b) if bottom else (3-b,3-a)
                        # Face-only strips avoid coplanar duplicates at corners.
                        box(els,(0,y+l,0),(16,y+h,1),color,n,skip=FACES[1:])
            model('lab_column_'+str(int(up))+str(int(down)),els)
    state('lab_column',dict(variants={'up='+str(u).lower()+',down='+str(d).lower():
          variant('lab_column_'+str(int(u))+str(int(d))) for u in (False,True) for d in (False,True)}))
    save(ASSETS/'models/item/lab_column.json',dict(parent=BLOCK+'lab_column_00'))


def gas_bottle():
    palette=dict(k='202d40',s='586a7d',i='9aaeba',w='f0f4ee',t='69e4dd',c='179eac',
                 b='12516c',m='d2dfdf',h='ffffff',y='efb242')
    rows=[
        '......kkkk......',
        '.....kttcck.....',
        '......kisk......',
        '.....kwwmik.....',
        '....khwwwmik....',
        '...ktcccctcbk...',
        '...khwwwwwmmk...',
        '...kbwwbwbbbk...',
        '...kbbwbwwwbk...',
        '...kbwbbwbbbk...',
        '...kbwbbwbwmk...',
        '...kbwwbwbbbk...',
        '...kttcccccbk...',
        '...kimmiiissk...',
        '....kssssssk....',
        '.....kkkkkk.....']
    assert all(len(row)==16 for row in rows)
    png(ASSETS/'textures/item/nitrogen_bottle.png',
        [b''.join(bytes.fromhex(palette[c]+'ff') if c!='.' else bytes(4) for c in row) for row in rows],4)


def resources():
    for name in NAMES:
        if name in ('lab_door','lab_slab','lab_stairs'): continue
        pool=dict(rolls=1,entries=[dict(type='minecraft:item',name=ID+name)],
                  conditions=[dict(condition='minecraft:survives_explosion')])
        save(DATA/'offense_armer/loot_table/blocks'/(name+'.json'),dict(type='minecraft:block',pools=[pool]))
    for tag,values in [('mineable/pickaxe',list(NAMES)+['cryo_pod','archive_computer','ability_developer_1']),('fences',['lab_railing'])]:
        save(DATA/'minecraft/tags/block'/(tag+'.json'),dict(replace=False,values=[ID+n for n in values]))
    for index,lang in enumerate(('zh_cn','en_us')):
        path=ASSETS/'lang'/(lang+'.json')
        entries=json.loads(path.read_text('utf8'))
        entries['itemGroup.offense_armer.lab_decor']=('实验室装饰','Laboratory Decor')[index]
        for name,names in NAMES.items():
            entries['block.offense_armer.'+name]=names[index]
        save(path,entries)


if __name__=='__main__':
    for name in NAMES:
        if name.startswith('lab_wall') and name!='lab_wall_rib' or name=='lab_floor':
            enamel(name)
    atlas()
    fittings()
    rail()
    column()
    gas_bottle()
    resources()

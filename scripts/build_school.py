"""Build the 43x35 abandoned laboratory, its worldgen and its chest loot.
The entry faces north. Coordinates use the lobby floor as y=0. Run from repo root.
"""
from pathlib import Path
import gzip
import json
import struct
from build_lab import save, DATA, ID

R=DATA/'offense_armer'
MC='minecraft:'
LAB=ID+'abandoned_lab'
blocks={}
AIR='air'
WHITE='white_concrete'
DARK='gray_concrete'
SILVER='light_gray_concrete'
GLASS='light_blue_stained_glass'
FLOOR='lab_floor'
steps=['north','east','south','west']
rooms={}
loot={}


def setb(x,y,z,name,nbt=None,**state):
    if name.startswith('lab_') or name in ('archive_computer','ability_developer_1','cryo_pod','protection_core'):
        name=ID+name
    else:
        name=MC+name
    assert 0<=x<=42 and -13<=y<=17 and 0<=z<=34,(x,y,z,name)
    blocks[x,y,z]=(name,tuple(sorted((k,str(v).lower()) for k,v in state.items())),nbt)


def fill(x,y,z,X,Y,Z,name,**state):
    assert x<=X and y<=Y and z<=Z
    for i in range(x,X+1):
        for j in range(y,Y+1):
            for k in range(z,Z+1):
                setb(i,j,k,name,**state)


def line(x,y,z,X,Z,name,**state):
    fill(x,y,z,X,y,Z,name,**state)


def floor(x,y,z):
    setb(x,y,z,FLOOR,facing=(('north','east'),('west','south'))[z%2][x%2])


def pair(x,y,z,face='north',name='lab_door'):
    for n in (0,1):
        for k in (0,1):
            setb(x+n,y+k,z,name,half=['lower','upper'][k],facing=face,
                 hinge=['left','right'][n if face=='north' else 1-n],open=False,powered=False)


def chest(x,y,z,face,kind):
    setb(x,y,z,'chest',dict(id='minecraft:chest',LootTable=ID+'chests/lab_'+kind),facing=face,type='single')
    loot[x,y,z]=kind


def bench(x,y,z,face='south',material='birch'):
    # A stair's high side used to indicate the back of the seat.
    fabric={'dark_oak':'red','birch':'ochre','oak':'ochre','quartz':'blue'}
    setb(x,y,z,'lab_chair',facing=steps[(steps.index(face)+2)%4],fabric=fabric[material])


def light(x,y,z,face='north'):
    setb(x,y,z,'lab_ceiling_light',facing=face)


def pillar(x,y,z):
    for j in range(1,6):
        setb(x,y+j,z,'lab_column',up=j!=5,down=j!=1)


def window(x,y,z,X,Z):
    fill(x,y,z,X,y+1,Z,GLASS)


def shell():
    # A continuous vanilla plinth, two ribbon-window floors and raised roof parapets.
    fill(1,-3,3,41,0,33,'stone_bricks')
    fill(1,1,3,41,12,33,AIR)
    for y in (0,6):
        line(1,y,3,41,33,WHITE)
        for x in range(2,41):
            for z in range(4,33):
                floor(x,y,z)
        for h,mat in enumerate([SILVER,WHITE,GLASS,GLASS,DARK,WHITE]):
            for x in range(1,42):
                for z in (3,33):
                    setb(x,y+h,z,WHITE if x in (1,2,16,17,25,26,40,41) else
                         DARK if x%5==1 and h in (2,3) else mat)
            for z in range(4,33):
                for x in (1,41):
                    setb(x,y+h,z,WHITE if z in (4,15,19,32) else DARK if z%5==4 and h in (2,3) else mat)
        for z in (2,34):
            line(1,y+4,z,41,z,'smooth_quartz_slab',type='top')
        for x in (0,42):
            line(x,y+4,3,x,33,'smooth_quartz_slab',type='top')
        # Two cross halls. Floor inlays distinguish the two levels.
        for x in range(2,41):
            for z in range(4,33):
                if 17<=x<=25 or 15<=z<=19:
                    mat='white_terracotta'
                    if 19<=x<=23 or 16<=z<=18:mat='terracotta' if not y else 'light_gray_terracotta'
                    if x in (18,24) and not 15<=z<=19 or z in (15,19) and not 17<=x<=25:
                        mat='orange_terracotta' if not y else 'cyan_terracotta'
                    setb(x,y,z,mat)
        # Four wings with walk-through paired doors and framed observation glass.
        for i,(x,X,z,Z) in enumerate([(2,16,4,14),(26,40,4,14),(2,16,20,32),(26,40,20,32)]):
            side=16 if x==2 else 26
            end=14 if z==4 else 20
            dx=12 if x==2 else 29
            for j,mat in enumerate(['lab_wall_base','lab_wall','lab_wall_stripe','lab_wall','lab_wall'],1):
                line(side,y+j,z,side,Z,mat)
                line(x,y+j,end,X,end,mat)
            for pos in (z+2,z+7):
                window(side,y+2,pos,side,pos+2)
            for xx in range(x+1,X,4):
                if xx not in (dx,dx+1) and not (x+2<=xx<=8 or 34<=xx<=38):setb(xx,y+4,end,'lab_wall_vent')
            window(x+2 if x==2 else 34,y+2,end,8 if x==2 else 38,end)
            pair(dx,y+1,end,'south' if z==4 else 'north')
            for xx in range(x+2,X,5):
                for zz in range(z+2,Z,5):
                    light(xx,y+5,zz)
                    light(xx+1,y+5,zz)
        for x in (17,25):
            for z in (7,13,21,31):
                if not (y==6 and z==21):pillar(x,y,z)
        for x in (4,9,14,21,28,33,38):
            light(x,y+5,17)
            light(x+1,y+5,17)
        for z in (5,10,14,21,26,31):
            if not y and z in (21,26):continue
            light(21,y+5,z,'east')
            light(21,y+5,z+1,'east')
        for x in (3,10,15,27,33,39):
            fill(x,y if y else -5,2,x,y+5,2,'smooth_quartz')
            fill(x,y if y else -5,34,x,y+5,34,'smooth_quartz')
        for x in (0,42):
            for z in (5,14,20,30):
                fill(x,y if y else -5,z,x,y+5,z,'smooth_quartz')
    # Entry portal, entrance canopy, dark blue glass stair tower and clay fins.
    fill(18,1,3,24,4,3,'light_blue_stained_glass')
    fill(20,1,3,22,3,3,AIR)
    for x in (17,25):
        fill(x,-5,2,x,12,2,'cyan_terracotta')
        fill(x,-5,1,x,4,1,'smooth_quartz')
    for x in (16,26):
        fill(x,-5,2,x,12,2,'orange_terracotta')
    fill(17,-3,1,25,0,2,'smooth_stone')
    line(17,0,0,25,0,'smooth_quartz_stairs',facing='south')
    fill(17,-3,0,25,-1,0,'stone_bricks')
    line(16,4,0,26,2,'smooth_quartz')
    for x in (19,21,23):setb(x,4,1,'sea_lantern')
    fill(18,5,3,24,11,3,'cyan_stained_glass')
    for x in (19,21,23):fill(x,5,3,x,11,3,DARK)
    # Facade number in relief.
    fill(2,5,2,10,11,2,'blue_terracotta')
    for j,row in enumerate(['1110111','1010001','1010010','1010100','1110100']):
        for i,ch in enumerate(row):
            if ch=='1':setb(9-i,10-j,1,'white_concrete')
    for x in (5,12,29,36):
        fill(x,-1,0,x+3,0,1,'polished_andesite')
        fill(x,1,0,x+3,1,1,'azalea_leaves',persistent=True)
    # Roofline and plant room. No mod blocks on the street-facing shell.
    line(0,12,2,42,34,'smooth_quartz')
    for z in (3,33):line(1,13,z,41,z,'smooth_stone_slab')
    for x in (1,41):line(x,13,4,x,32,'smooth_stone_slab')
    for x in (5,10,29,34):
        fill(x,13,21,x+3,14,26,SILVER)
        line(x,15,21,x+3,26,'stone_slab')
        for z in (22,24):line(x+1,15,z,x+2,z+1,'iron_trapdoor',half='bottom')
    fill(17,13,24,25,15,31,WHITE)
    line(16,16,23,26,32,'smooth_stone_slab')
    fill(18,14,24,24,14,24,DARK)
    for z in (8,14):
        line(13,12,z,27,z+2,'light_blue_stained_glass')
    # One broad flight at the end of the central axis. Keep clearance above all six steps.
    # Two unobstructed return aisles, even when approaching the landing side by side.
    fill(20,6,21,22,6,26,AIR)
    for dz in range(6):
        if dz:fill(20,1,21+dz,22,dz,21+dz,'smooth_stone')
        line(20,1+dz,21+dz,22,21+dz,'lab_stairs',facing='south')
        for x in (19,23):
            setb(x,7,21+dz,'lab_railing',north=True,south=dz<5)
            if dz:fill(x,1,21+dz,x,dz,21+dz,'smooth_stone')
    line(19,6,27,23,28,'yellow_terracotta')
    for x in range(19,24):
        setb(x,7,20,'lab_railing',east=x<23,west=x>19,south=x in (19,23))
    for x in (18,24):setb(x,1,10,'potted_azalea_bush')
    for z in (7,10,13):setb(21,0,z,'yellow_terracotta')
    # Reception and a card for new arrivals.
    line(17,1,5,19,6,'stripped_spruce_wood')
    line(17,2,5,19,6,'smooth_stone_slab')
    chest(18,1,7,'south','reception')


def living():
    # Screening room: three rows, single central aisle, red side curtains and projector window.
    line(2,0,4,15,13,'red_terracotta')
    fill(2,1,4,15,5,4,'black_concrete')
    fill(3,1,5,3,4,13,'red_wool')
    fill(15,1,5,15,4,12,'red_wool')
    fill(5,2,4,13,4,4,'white_concrete')
    line(4,1,5,14,5,'dark_oak_slab')
    for x in (4,14):fill(x,1,5,x,4,5,'red_wool')
    for z in (7,9,11):
        for x in (5,6,7,8,10,11,12,13):
            bench(x,1,z,'south','dark_oak')
            setb(x,1,z-1,'red_carpet')
        for x in (4,14):setb(x,1,z,'redstone_torch')
    for z in range(6,14):setb(9,1,z,'orange_carpet')
    setb(9,4,13,'observer',facing='north')
    chest(5,1,13,'north','cinema')
    # Dormitory: side lamps, shared books, slippers and different duvets.
    line(2,0,21,15,32,'birch_planks')
    for x in (3,6,9,12):
        for z,d in [(22,'north'),(31,'south')]:
            shade=['light_blue','pink','lime','yellow'][(x//3+(z%2))%4]
            setb(x,1,z,shade+'_bed',dict(id=MC+'bed'),part='head',facing=d)
            setb(x,1,z+(1 if d=='north' else -1),shade+'_bed',dict(id=MC+'bed'),part='foot',facing=d)
            setb(x+1,1,z,'birch_planks')
            setb(x+1,2,z,'lantern' if x%2 else 'potted_dandelion')
            setb(x+1,1,z+(1 if d=='north' else -1),shade+'_carpet')
    line(5,1,25,11,28,'light_blue_carpet')
    line(6,1,26,10,27,'white_carpet')
    fill(2,1,25,2,3,28,'bookshelf')
    chest(14,1,29,'west','dorm')
    chest(3,1,28,'east','supplies')
    # Cafeteria and play space.
    line(27,0,4,40,13,'yellow_terracotta')
    for z in (7,11):
        for x in (30,35):
            for i in range(3):
                setb(x+i,1,z,'birch_slab',type='top')
                bench(x+i,1,z-1,'north')
                bench(x+i,1,z+1,'south')
            setb(x+1,2,z,'cake',bites=x%3)
    fill(39,1,5,40,1,12,'smooth_quartz')
    for z in (5,8,11):setb(39,2,z,'flower_pot')
    setb(39,2,6,'smoker',dict(id=MC+'smoker'),facing='west')
    chest(38,1,12,'west','supplies')
    for x,z,c in [(27,5,'red'),(28,5,'lime'),(27,6,'white'),(28,6,'blue')]:setb(x,1,z,c+'_wool')
    setb(27,2,5,'yellow_wool')
    # Classroom and library.
    line(27,0,21,40,32,'oak_planks')
    fill(29,2,32,37,4,32,'green_terracotta')
    line(29,1,31,37,31,'spruce_slab')
    fill(39,1,22,40,3,28,'bookshelf')
    for z in (23,26,29):
        for x in (29,32,35):
            bench(x,1,z-1,'north','oak')
            setb(x,1,z,'spruce_slab',type='top')
    setb(34,1,31,'lectern',dict(id=MC+'lectern'),facing='north')
    chest(38,1,30,'west','supplies')
    for x,z in [(3,4),(15,11),(12,32),(40,24),(16,25),(27,8)]:setb(x,4,z,'cobweb')


def equipment():
    # Development room: two work bays with separate recovery case.
    for x in (5,11):
        for z in range(6,11):
            for dx in range(3):
                setb(x+dx,6,z,'blue_terracotta')
            setb(x+1,7,z,'quartz_slab',type='top')
        setb(x+1,7,6,'smooth_quartz')
        setb(x+1,8,6,'light_blue_carpet')
        for dx in (0,2):
            setb(x+dx,7,7,'lab_wall_panel')
            setb(x+dx,8,7,'end_rod',facing='up')
            setb(x+dx,9,7,'end_rod',facing='down')
            setb(x+dx,10,7,'lab_wall_base')
        setb(x+1,10,7,'sea_lantern')
    line(3,7,12,9,12,'lab_wall_base')
    setb(6,8,12,'ability_developer_1')
    chest(9,8,12,'south','equipment')
    fill(12,7,14,13,8,14,'lab_seal')
    # Records office. Cabinets, desk lamps and paperwork, no archive download here.
    line(27,6,4,40,13,'spruce_planks')
    line(27,6,8,40,9,'light_gray_terracotta')
    for x in (29,34):
        for z in (6,11):
            line(x,7,z,x+2,z,'lab_slab',type='top')
            bench(x+1,7,z+1,'south','quartz')
            setb(x,8,z,'lantern')
            setb(x+2,8,z,'potted_fern' if z==11 else 'heavy_weighted_pressure_plate')
    for x in (27,32,37):
        fill(x,7,4,x+1,9,4,'bookshelf')
    chest(39,7,12,'west','supplies')
    chest(27,7,9,'east','archive')
    # Observation gallery and sample preparation.
    for z in (23,29):
        line(4,7,z,12, z,'lab_wall_panel')
        for x in (5,9,12):
            setb(x,8,z,'brewing_stand',dict(id=MC+'brewing_stand'))
            bench(x,7,z+1,'south','quartz')
    for x in (3,7,11,15):pillar(x,6,31)
    line(4,7,26,11,26,'light_gray_carpet')
    chest(14,7,24,'west','equipment')

    # Amber route to the control console, visible from the return aisle.
    line(28,7,29,38,29,'lab_wall_base')
    for x in (28,31,35,38):
        setb(x,8,29,'lab_wall_panel')
        setb(x,9,29,'cyan_stained_glass')
        bench(x,7,27,'north','quartz')
    for x in (28,38):pillar(x,6,31)
    fill(29,8,32,37,10,32,'black_concrete')
    for x in (30,32,34,36):setb(x,9,32,'cyan_concrete')
    setb(33,8,29,'protection_core',dict(id=ID+'protection_core'),facing='north')
    setb(33,9,29,'orange_stained_glass')
    line(25,6,18,29,18,'orange_terracotta')
    line(29,6,19,29,26,'orange_terracotta')
    line(30,6,26,33,26,'orange_terracotta')
    line(33,6,27,33,28,'orange_terracotta')
    chest(39,7,22,'west','equipment')
    for x,z in [(8,12),(14,31),(39,25),(37,5),(6,8)]:
        setb(x,11,z,'cobweb')
    for x in (18,24):
        setb(x,7,7,'potted_fern')


def underground():
    # Three-block-wide descent behind the public stairs. The threshold is below grade.
    fill(5,-13,4,37,-1,22,'stone_bricks')
    fill(6,-11,5,36,-2,21,AIR)
    fill(19,-7,22,23,-1,30,'stone_bricks')
    fill(20,-5,22,22,-1,29,AIR)
    for i in range(6):
        z=29-i
        fill(20,-i,z,22,0,z,AIR)
        line(20,-i,z,22,z,'lab_stairs',facing='south')
        if i<5:line(20,-1-i,z,22,z,'smooth_stone')
        for x in (19,23):setb(x,1,z,'lab_railing',north=i<5,south=i>0)
    line(20,-6,23,22,23,'lab_wall')
    line(20,-6,22,22,22,'lab_wall')
    fill(20,-5,22,22,-3,22,'lab_seal')
    fill(20,-2,22,22,-1,22,'lab_wall')
    for x in (19,23):
        setb(x,1,30,'sea_lantern')
        setb(x,2,30,'orange_stained_glass')

    # Silver wall panels, high vents and an upper, orange-railed inspection gallery.
    for x in range(6,37):
        for z in range(5,22):
            floor(x,-12,z)
            setb(x,-1,z,'lab_wall')
            if z<=7 or z>=19 or x<=8 or x>=34:setb(x,-6,z,'lab_wall')
    for x in range(5,38):
        for z in range(4,23):
            if x not in (5,37) and z not in (4,22):continue
            if z==22 and 20<=x<=22:continue
            for y in range(-11,-1):
                mat={-11:'base',-9:'stripe',-5:'base',-4:'stripe'}.get(y,'panel' if y in (-10,-3) else '')
                if y in (-10,-2) and (x+z)%5==0:mat='vent'
                setb(x,y,z,'lab_wall'+('_'+mat if mat else ''))
    for z in (7,19):
        for x in range(8,35):
            if z==19 and x in (20,21,22):continue
            setb(x,-5,z,'lab_railing',east=x!=34 and (z!=19 or x!=19),west=x!=8 and (z!=19 or x!=23),
                 north=z==19 and x in (8,19,23,34),south=z==7 and x in (8,34))
    for x in (8,34):
        for z in range(8,19):setb(x,-5,z,'lab_railing',north=True,south=True)
    # A second flight descends from the gallery to the chamber.
    for i in range(6):
        z=18-i
        line(20,-6-i,z,22,z,'lab_stairs',facing='south')
        if i<5:fill(20,-11,z,22,-7-i,z,'lab_wall_base')
        for x in (19,23):
            fill(x,-11,z,x,-6-i,z,'lab_wall')
            setb(x,-5-i,z,'lab_railing',slope='north' if i<5 else 'flat',south=i==0)
    for x in (11,31):
        for z in (9,17):
            for y in range(-11,-1):
                setb(x,y,z,'lab_column',up=y!=-2,down=y!=-11)
    for x in (8,14,20,26,32):
        for z in (6,11,15,20):
            light(x,-2,z)
            light(x+1,-2,z)
    # The mezzanine casts a solid shadow over the lower perimeter.
    for z in (6,20):
        for x in (9,14,19,24,29,33):
            light(x,-7,z)
            light(x+1,-7,z)
    for x in (7,35):
        for z in (9,13,17):
            light(x,-7,z,'east')
            light(x,-7,z+1,'east')
    for x in (13,17,25,29):
        for z,side in [(9,'south'),(17,'north')]:
            line(x-1,-12,z,x+1,z,'cyan_terracotta')
            for k in range(3):
                tag=dict(id=ID+'cryo_pod',Energy=8000,Liquid=2000) if not k else None
                setb(x,-11+k,z,'cryo_pod',tag,facing=side,part=k)
    line(7,-11,11,7,14,'lab_wall_panel')
    setb(7,-10,12,'archive_computer',dict(id=ID+'archive_computer',Prewired=1),facing='east')
    chest(7,-10,14,'east','cryogenic')
    for x in (10,15,20,25,30,35):
        for y in range(-11,-6):setb(x,y,5,'lab_wall_rib',facing='south')


def nbt(value):
    def string(v):
        b=v.encode('utf8')
        return struct.pack('>H',len(b))+b
    def code(v):return {dict:10,list:9,str:8,int:3}[type(v)]
    def encode(v):
        if isinstance(v,str):return string(v)
        if isinstance(v,int):return struct.pack('>i',v)
        if isinstance(v,list):
            kind=code(v[0]) if v else 10
            return struct.pack('>Bi',kind,len(v))+b''.join(encode(x) for x in v)
        return b''.join(bytes([code(item)])+string(key)+encode(item) for key,item in v.items())+b'\0'
    return b'\x0a\0\0'+encode(value)


def structure():
    shell()
    living()
    equipment()
    underground()
    assert not any('sign' in v[0] or v[0].endswith('_stairs') and v[0] not in (ID+'lab_stairs',MC+'smooth_quartz_stairs') for v in blocks.values())
    assert len([k for k,v in blocks.items() if v[0]==ID+'cryo_pod' and v[2]])==8
    # Template-local, non-air cells only. No protection for the surrounding terrain.
    mask=bytearray((43*30*35+7)//8)
    for (x,y,z),(name,_,_) in blocks.items():
        if name==MC+AIR:continue
        i=((y+13)*35+z)*43+x
        mask[i//8]|=1<<(i%8)
    import base64
    (R/'structure').mkdir(exist_ok=True)
    (R/'structure/lab_cells.txt').write_text(base64.b64encode(mask).decode()+'\n',encoding='ascii',newline='\n')
    states={}
    palette=[]
    cells=[]
    for (x,y,z),(block,props,extra) in sorted(blocks.items(),key=lambda p:p[0][1]):
        if (block,props) not in states:
            states[block,props]=len(palette)
            row={'Name':block}
            if props:row['Properties']=dict(props)
            palette.append(row)
        entry=dict(pos=[x,y+13,z],state=states[block,props])
        if extra:entry['nbt']=extra
        cells.append(entry)
    content=dict(DataVersion=3955,size=[43,30,35],palette=palette,blocks=cells,entities=[])
    (R/'structure').mkdir(exist_ok=True)
    (R/'structure/abandoned_lab.nbt').write_bytes(gzip.compress(nbt(content),mtime=0))
    print('Lab:',len(cells),'blocks,',len(palette),'states,',len(loot),'chests')
    pool=ID+'abandoned_lab/start'
    save(R/'worldgen/template_pool/abandoned_lab/start.json',dict(name=pool,fallback=MC+'empty',
         elements=[dict(weight=1,element=dict(element_type=MC+'single_pool_element',location=LAB,
                                            projection='rigid',processors=MC+'empty'))]))
    save(R/'tags/worldgen/biome/has_structure/abandoned_lab.json',
         dict(replace=False,values=[MC+s for s in ['plains','sunflower_plains','savanna','snowy_plains']]))
    save(R/'worldgen/structure/abandoned_lab.json',dict(type=ID+'laboratory',biomes='#'+ID+'has_structure/abandoned_lab',
         step='surface_structures',spawn_overrides={},terrain_adaptation='beard_thin'))
    save(R/'worldgen/structure_set/abandoned_lab.json',dict(structures=[dict(structure=LAB,weight=1)],
         placement=dict(type=MC+'random_spread',spacing=20,separation=9,salt=672094113)))


def treasures():
    def item(name,w=1,count=1):
        data=dict(type=MC+'item',name=name if ':' in name else MC+name,weight=w)
        if count>1:data['functions']=[dict(function=MC+'set_count',count=dict(type=MC+'uniform',min=1,max=count))]
        return data
    def rare(title,text):
        book=item('written_book')
        book['functions']=[dict(function=MC+'set_components',components={MC+'written_book_content':dict(
            title=title,author='第七研究所',resolved=True,pages=[json.dumps(dict(text=text),ensure_ascii=False)])})]
        return dict(rolls=1,conditions=[dict(condition=MC+'random_chance',chance=.04)],entries=[book])
    for name in sorted(set(loot.values())):
        base=[item('bread',5,3),item('cookie',6,6),item('paper',5,5),item('apple',4,3),
              item('book',3,2),item('honey_bottle',1),item('glow_berries',2,4)]
        if name in ('equipment','archive','cryogenic'):
            base=[item('iron_ingot',6,4),item('copper_ingot',6,5),item('redstone',5,6),item('glass_bottle',3,3),
                  item('gold_ingot',2,2),item('amethyst_shard',3,4),item(ID+'liquid_nitrogen_bottle',4,2),
                  item(ID+'nitrogen_grenade',2,2)]
        pools=[dict(rolls=dict(type=MC+'uniform',min=3,max=5),entries=base)]
        if name in ('reception','archive'):
            pools.append(dict(rolls=1,entries=[item(ID+'memory_card')]))
        if name=='cryogenic':
            pools.append(dict(rolls=1,entries=[item(ID+'liquid_nitrogen_bottle',count=2)]))
        if name=='cinema':
            pools.append(rare('借片单 · 第七场','放映室借片单\n\n借阅人　绢旗最爱\n\n归还时附了一张纸条：这卷结尾少了四分钟。明天换一台放映机，再留一个靠过道的位置。\n\n值班员注：已留座。'))
        if name=='dorm':
            pools.append(rare('熄灯后的便笺','宿舍夜班交接\n\n黑夜海鸟又把靠窗那盏台灯拆了。零件按大小排在课本上，一颗没少。\n\n早上再去看，灯已经修好。开关旁边多了一行小字：别再让它嗡嗡响。'))
        save(R/'loot_table/chests'/('lab_'+name+'.json'),dict(type=MC+'chest',pools=pools))


if __name__=='__main__':
    structure()
    treasures()

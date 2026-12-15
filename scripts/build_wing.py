"""Laboratory construction recipes, door panels, archive desk and sealed developer.
Run from the project root with python -B scripts/build_wing.py.
"""
import json
from build_lab import ASSETS, DATA, ID, BLOCK, save, state, variant, model, box, basic, png

RES = DATA / 'offense_armer'
WALL = 'lab_wall'


def recipe(name, result, count=1, *, pattern=None, items=None):
    base = dict(result=dict(id=ID+result, count=count))
    if pattern:
        base.update(type='minecraft:crafting_shaped', category='building', pattern=pattern,
                    key={k:dict(item=item) for k,item in items.items()})
    elif items:
        base.update(type='minecraft:crafting_shapeless',category='building',
                    ingredients=[dict(item=i) for i in items])
    else:
        base.update(type='minecraft:stonecutting',ingredient=dict(item=ID+WALL))
    save(RES/'recipe'/(name+'.json'),base)
    trigger='minecraft:calcite' if name==WALL else ID+WALL
    cond=dict(item=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items=trigger)])),
              known=dict(trigger='minecraft:recipe_unlocked',conditions=dict(recipe=ID+name)))
    save(RES/'advancement/recipes/building_blocks'/(name+'.json'),
         dict(parent='minecraft:recipes/root',criteria=cond,requirements=[list(cond)],rewards=dict(recipes=[ID+name])))


def construction():
    recipe(WALL,WALL,16,pattern=[' I ','ICI',' I '],items=dict(I='minecraft:iron_nugget',C='minecraft:calcite'))
    for name in ['panel','stripe','base','vent']:
        recipe('lab_wall_'+name,'lab_wall_'+name)
    for name in ['wall_rib','railing','floor','stairs','slab']:
        recipe('lab_'+name,'lab_'+name,2 if name in ('slab','wall_rib') else 1)
    recipe('lab_ceiling_light','lab_ceiling_light',items=[ID+WALL,ID+WALL,'minecraft:glowstone'])
    recipe('lab_column','lab_column',pattern=['W','W'],items=dict(W=ID+WALL))
    recipe('lab_door','lab_door',3,pattern=['WW','WW','WW'],items=dict(W=ID+WALL))
    for name in ('lab_slab','lab_door','lab_stairs','archive_computer','ability_developer_1'):
        entry=dict(type='minecraft:item',name=ID+name)
        conditions=[dict(condition='minecraft:survives_explosion')]
        if name=='lab_door':
            entry['conditions']=[dict(condition='minecraft:block_state_property',block=ID+name,properties=dict(half='lower'))]
        if name=='lab_slab':
            conditions=[]
            entry['functions']=[dict(function='minecraft:set_count',count=2,conditions=[
                dict(condition='minecraft:block_state_property',block=ID+name,properties=dict(type='double'))]),
                dict(function='minecraft:explosion_decay')]
        save(RES/'loot_table/blocks'/(name+'.json'),dict(type='minecraft:block',pools=[
            dict(rolls=1,entries=[entry],conditions=conditions)]))
    for tag,names in [('stairs',['lab_stairs']),('slabs',['lab_slab']),('doors',['lab_door'])]:
        save(DATA/'minecraft/tags/block'/(tag+'.json'),dict(replace=False,values=[ID+n for n in names]))


def components():
    def part(name,parent,**textures):
        model=dict(parent='minecraft:block/'+parent,textures=textures)
        if name.startswith('lab_door'):
            model['render_type']='minecraft:cutout'
        save(ASSETS/'models/block'/(name+'.json'),model)
    for name,parent in [('lab_slab','slab'),('lab_slab_top','slab_top'),('lab_stairs','stairs'),
                        ('lab_stairs_inner','inner_stairs'),('lab_stairs_outer','outer_stairs')]:
        part(name,parent,top=BLOCK+WALL,bottom=BLOCK+WALL,side=BLOCK+WALL)
    for name in ['lab_slab','lab_stairs']:
        save(ASSETS/'models/item'/(name+'.json'), dict(parent=BLOCK+name))
    state('lab_slab',dict(variants={'type=bottom':variant('lab_slab'),'type=top':variant('lab_slab_top'),
                                    'type=double':variant(WALL)}))
    steps,doors={},{}
    for i,side in enumerate(('east','south','west','north')):
        for half in ('bottom','top'):
            for form in ('straight','inner_left','inner_right','outer_left','outer_right'):
                name='lab_stairs'+('' if form=='straight' else '_'+form.split('_')[0])
                offset=0 if form=='straight' else int(half=='top')-int(form.endswith('left'))
                v=variant(name,(i+offset)%4*90)
                if half=='top': v['x']=180
                if len(v)>1:v['uvlock']=True
                steps[f'facing={side},half={half},shape={form}']=v
            for hinge in ('left','right'):
                for opened in ('false','true'):
                    offset=0 if opened=='false' else (1 if hinge=='left' else -1)
                    parent=f'door_{half}_{hinge}'+('_open' if opened=='true' else '')
                    if not i:
                        part('lab_'+parent,parent,top=BLOCK+'lab_door_top',bottom=BLOCK+'lab_door_bottom')
                    h='upper' if half=='top' else 'lower'
                    doors[f'facing={side},half={h},hinge={hinge},open={opened}']=variant('lab_'+parent,(i+offset)%4*90)
    state('lab_door',dict(variants=doors))
    state('lab_stairs',dict(variants=steps))
    save(ASSETS/'models/item/lab_door.json',dict(parent='minecraft:item/generated',textures=dict(layer0=ID+'item/lab_door')))


def art():
    def canvas(w,h,c):
        pixels=[[c]*w for _ in range(h)]
        def rect(x,y,width,height,t):
            assert x>=0 and y>=0 and x+width<=w and y+height<=h
            for row in pixels[y:y+height]:
                row[x:x+width]=[t]*width
        return pixels,rect
    def export(name,pixels):
        png(ASSETS/'textures'/(name+'.png'),[b''.join(bytes.fromhex(v+'ff' if v else '00000000')
            for v in row) for row in pixels],4)
    door,r=canvas(32,64,'64768a')
    r(1,1,30,62,'a5b6c8');r(2,2,28,60,'e0e9ed');r(3,3,26,59,'cedae3')
    for x in (4,26):
        r(x,4,2,56,'b3c4d2');r(x+1,4,1,56,'fbfeff')
    for y in (6,56):r(0,y,3,3,'3b5065')
    r(0,23,32,3,'3a6097');r(0,26,32,1,'88ade0')
    r(6,8,20,13,'eefaff');r(7,9,18,11,'3e5568');r(8,10,16,9,None)
    r(8,37,16,17,'98acbf');r(9,38,14,15,'e0eaec');r(10,39,12,13,'c4d1de')
    r(24,28,5,10,'364b5d');r(25,29,3,2,'70ffde');r(21,33,7,2,'8297ac')
    r(21,33,7,1,'fbffff');r(0,59,32,4,'758498');r(0,60,32,1,'a1b4c9')
    for i,k in enumerate(['top','bottom']):export('block/lab_door_'+k,door[32*i:32*i+32])
    export('item/lab_door',[[None]*4+row[::4]+[None]*4 for row in door[::4]])
    case,r=canvas(32,32,'29384d')
    r(1,1,30,30,'647487');r(2,2,28,28,'bacbd8');r(3,3,26,26,'e6ebeb')
    for x in (4,25):
        r(x,0,3,32,'40586c');r(x,0,1,32,'8297a4');r(x,22,3,5,'eea03c')
    r(7,6,18,3,'345789');r(10,12,12,10,'58687a');r(11,13,10,8,'173a49')
    r(15,14,2,6,'85ffec');r(13,16,6,2,'85ffec')
    for x in range(11,22,2):r(x,25,1,2,'617584')
    export('block/ability_developer_1',case)
    part=dict(parent='minecraft:block/cube_all',textures=dict(all=BLOCK+'ability_developer_1'))
    save(ASSETS/'models/block/ability_developer_1.json',part)
    basic('ability_developer_1')
    pc=[]
    box(pc,(2,0,3),(14,1.5,13),'iron',up='silver')
    box(pc,(6,1.5,6),(10,8,10),'zinc')
    box(pc,(1,4,0),(15,5,6),'silver',up='teal')
    for y in range(1,5):
        for x in range(2,14):
            box(pc,(x,5,y),(x+.8,5.15,y+.7),'teal',up='aqua',skip=('down',))
    box(pc,(0,7,5.5),(16,16,9),'pearl',east='silver',west='silver')
    box(pc,(.6,7.6,5.25),(15.4,15.4,5.5),'ink',skip=('south',))
    box(pc,(1,8,5),(15,15,5.25),'blue',skip=('south',))
    for x in [1.5,5.5,9.5]:
        box(pc,(x,8.5,4.9),(x+3.4,14.5,5),'ink',skip=('south',))
        for i in range(4):
            box(pc,(x+.25,9+1.25*i,4.8),(x+2+(i%2)*.9,9.35+1.25*i,4.9),'aqua' if i!=2 else 'teal',skip=('south',))
    box(pc,(13.6,9,4.8),(14.5,13.5,5),'aqua',skip=('south',))
    model('archive_computer',pc)
    basic('archive_computer',True)


if __name__=='__main__':
    construction()
    components()
    art()

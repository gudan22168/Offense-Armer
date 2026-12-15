"""Furnishings, containment shell and sliding green glass. Run after build_lab.py."""
import json
from build_lab import ASSETS, BLOCK, DATA, FACES, ID, METAL, basic, box, model, png, rgb, save, shade, state, variant
from build_wing import recipe

R=DATA/'offense_armer'


def atlas(name, overrides, translucent=False):
    rows=[]
    shades={**METAL,**overrides}
    for y in range(128):
        row=[]
        for x in range(128):
            key=list(shades)[4*(y//32)+x//32]
            u,v=x%32,y%32
            k=(-14,-6,0,3,6,8,5,1,0,-2,-5,-7,-5,-2,0,-12)[u//2]
            if min(u,v,31-u,31-v)==0:k-=9
            if v==1:k+=12
            alpha=255
            if translucent and key=='teal':
                alpha=63 if 3<=u<=28 else 112
                if (u+v//2) in (12,13,16,28):alpha,k=105,65
            row.extend(shade(rgb(shades[key]),k))
            if translucent:row.append(alpha)
        rows.append(bytes(row))
    png(ASSETS/'textures/block'/(name+'.png'),rows,4 if translucent else 3)


def chair():
    variants={}
    for fabric,col in [('red','a53349'),('ochre','c48b4c'),('blue','396985')]:
        name='lab_chair_'+fabric
        atlas(name,dict(blue=col))
        e=[]
        for x in (2,12):
            for z in (2,12):
                box(e,(x,.5,z),(x+1.5,6,z+1.5),'silver')
                box(e,(x-.25,0,z-.25),(x+1.75,.8,z+1.75),'ink')
            box(e,(x,6,13),(x+1.5,14,14.5),'zinc')
            box(e,(x,3,3),(x+1,4,12),'iron')
        box(e,(1,5.5,1),(15,6.5,14),'iron')
        box(e,(1,6.5,1),(15,8,13),'blue')
        box(e,(1,10,12),(15,15.5,15),'blue',south='shadow')
        box(e,(3,11,11.5),(13,14.5,12),'blue')
        if fabric=='red':
            for x in (0,14):
                box(e,(x,6,4),(x+2,10,6),'shadow')
                box(e,(x,10,3),(x+2,11,12),'iron')
        model(name,e,name)
        for i,d in enumerate(FACES[:4]):variants[f'facing={d},fabric={fabric}']=variant(name,i*90)
    state('lab_chair',dict(variants=variants))
    save(ASSETS/'models/item/lab_chair.json',dict(parent=BLOCK+'lab_chair_blue'))
    recipe('lab_chair','lab_chair',2,pattern=['W ','WW'],items=dict(W=ID+'lab_wall'))


def control():
    e=[]
    box(e,(0,0,0),(16,16,16),'iron',north='shadow',south='shadow')
    for face in ('north','south','east','west'):
        e[0]['faces'][face]['texture']='#stripe'
        e[0]['faces'][face]['uv']=[0,0,16,16]
    model('lab_seal',e)
    path=ASSETS/'models/block/lab_seal.json'
    m=json.loads(path.read_text())
    m['textures']['stripe']=BLOCK+'lab_stripes'
    save(path,m)
    rows=[]
    for v in range(32):
        row=[]
        for u in range(32):
            c='212d38' if min(u,31-u,v,31-v)<2 else '677482'
            if 10<=v<=21:c='f3ab37' if (u+v)%16<8 else '283039'
            if u in (4,27) and v in (4,27):c='d3dbe2'
            row+=rgb(c)
        rows.append(bytes(row))
    png(ASSETS/'textures/block/lab_stripes.png',rows)
    state('lab_seal',dict(variants={'':variant('lab_seal')}))
    e=[]
    atlas('lab_core',dict(aqua='ff882b',core='ffcd68',lamp='fff0ac'))
    box(e,(0,0,3),(16,16,16),'iron',up='silver')
    box(e,(1,1,2),(15,15,3),'ink')
    for i in range(4):
        for j in range(4):
            x=2+i*3
            y=2+j*3
            box(e,(x,y,1.25),(x+2.5,y+2.5,2),'amber',north='core' if (i+j)%3 else 'aqua')
    for x in (0,14):
        for y in (0,14):box(e,(x,y,0),(x+2,y+2,3),'silver')
    model('protection_core',e,'lab_core')
    state('protection_core',dict(variants={'facing='+d:variant('protection_core',i*90) for i,d in enumerate(FACES[:4])}))


def check_faces(elements):
    # A coplanar overlap of two outward faces causes depth flicker in Minecraft.
    planes={}
    for b in elements:
        for i,d in enumerate(FACES):
            if d not in b['faces']:continue
            axis=(2,0,2,0,1,1)[i]
            plane=b['to' if d in ('up','east','south') else 'from'][axis]
            others=planes.setdefault((d,round(plane,5)),[])
            for a in others:
                assert any(a['to'][j]<=b['from'][j]+1e-6 or b['to'][j]<=a['from'][j]+1e-6
                           for j in range(3) if j!=axis), (d,a['from'],b['from'])
            others.append(b)


def pod():
    green=dict(aqua='18ce91',lamp='61f7aa',core='bbffcc',teal='269769',blue='14524a')
    atlas('cryo_enamel',green)
    atlas('cryo_glass',green,True)
    atlas('cryo_dark',dict(aqua='397069',lamp='488a76',core='77a796',teal='1e433d',blue='243339'))
    variants={}
    item=[]
    for part in range(3):
        for lit in [True,False]:
            # Non-overlapping pieces. Rings replace the frame at seams instead of sitting on it.
            e=[]
            base=3 if part==0 else 0
            top=7 if part==2 else 16
            box(e,(0,base,13),(16,top,16),'iron',north='blue')
            box(e,(4,base,12.5),(12,top,13),'shadow',north='teal')
            for x in (2,12.5):
                box(e,(x,base,11.5),(x+1.5,top,13),'blue',north='lamp')
            for y in (4,11):
                if y<top:box(e,(5,y,12),(11,y+.5,12.5),'teal',north='aqua')
            if part==0:
                box(e,(0,0,0),(16,2,16),'ink')
                box(e,(1,2,1),(15,3,15),'silver',up='teal')
                for x in (3,5,7,9,12):
                    box(e,(x,.5,-.4),(x+1.5,1.5,0),'shadow',north='lamp' if lit else 'amber')
            if part==2:
                box(e,(0,7,1),(16,9,16),'iron',down='lamp')
                box(e,(0,9,0),(16,14,16),'pearl')
                box(e,(1,14,1),(15,15.5,15),'zinc')
                box(e,(3,10,-.3),(13,13,0),'ink')
                for x in range(4,12,2):box(e,(x,10.75,-.55),(x+1.5,12.25,-.3),'core')
                for x in (0,13):box(e,(x,7,0),(x+3,9,1),'shadow')
            name='cryo_pod_'+str(part)+('' if lit else '_off')
            for flip in (False,True):
                def side(x,y,z,X,Y,Z,mat,**faces):
                    if flip:x,X=16-X,16-x
                    box(e,(x,y,z),(X,Y,Z),mat,**faces)
                bottom=base if part==0 else 1.5
                if part!=0:side(0,0,.75,2,1.5,13,'iron')
                side(.65,bottom,2,2,top,13,'zinc',north='pearl')
                side(.25,bottom,1.25,1.75,top,2,'shadow')
                side(.625,bottom,1,1.375,top,1.25,'aqua')
                for z in (5,10):
                    side(2,bottom+.5,z,2.25,top-.5,z+1,'iron')
                side(.45,bottom,3,.65,top,12.95,'shadow')
                side(.10,bottom+.2,3.1,.45,top-.2,3.9,'pearl')
                side(.10,bottom+.2,11.7,.45,top-.2,12.5,'zinc')
                side(.25,bottom+.45,4.2,.45,top-.45,10,'silver')
                side(.1,bottom+.2,10.4,.45,top-.2,11.15,'aqua')
                if part==1:
                    side(.125,4,4.6,.25,14.2,9.55,'iron')
                    for i in range(5):side(0,5+i*1.7,5.1,.125,5.8+i*1.7,9,'ink')
                else:
                    y=bottom+1
                    side(0,y,4.8,.25,y+1.4,9.6,'rail' if part==0 else 'ink')
                    side(0,y+2,4.8,.25,y+2.75,9.6,'ink' if part==0 else 'teal')
            if not lit:
                for a in e:
                    for face in a['faces'].values():face.pop('neoforge_data',None)
            check_faces(e)
            model(name,e,'cryo_enamel' if lit else 'cryo_dark')
            if lit:
                for a in e:
                    for key in ['from','to']:
                        x,y,z=a[key]
                        a[key]=[8+(x-8)*.48,-3+(y+16*part)*.48,8+(z-8)*.48]
                    item.append(a)
            for i,d in enumerate(FACES[:4]):
                suffix=',lit='+str(lit).lower()
                variants[f'facing={d},part={part}'+suffix]=variant(name,i*90)
    state('cryo_pod',dict(variants=variants))
    check_faces(item)
    model('cryo_pod',item,'cryo_enamel',True)
    e=[]
    box(e,(2.7,1,.65),(13.3,15,.9),'teal')
    for x in (1.7,13.3):box(e,(x,1,.25),(x+1,15,1),'silver')
    for y in (0,15):box(e,(1.7,y,0),(14.3,y+1,1),'iron',north='zinc')
    box(e,(6,1,.1),(10,1.55,.4),'aqua')
    check_faces(e)
    model('lab_hatch',e,'cryo_glass')
    p=ASSETS/'models/block/lab_hatch.json'
    m=json.loads(p.read_text())
    m['render_type']='minecraft:translucent'
    save(p,m)
    state('lab_hatch',dict(variants={'':variant('lab_hatch')}))
    save(R/'loot_table/blocks/cryo_pod.json',dict(type='minecraft:block',pools=[
        dict(rolls=1,entries=[dict(type='minecraft:item',name=ID+'cryo_pod')],
             conditions=[dict(condition='minecraft:survives_explosion')])]))
    save(R/'recipe/cryo_pod.json',dict(type='minecraft:crafting_shaped',category='misc',pattern=['WCW','SGS','WRW'],
        key={k:dict(item=v) for k,v in dict(W=ID+'lab_wall',C=ID+'lab_ceiling_light',S=ID+'lab_column',
            G='minecraft:green_stained_glass',R='minecraft:redstone_block').items()},result=dict(id=ID+'cryo_pod')))
    save(DATA/'c/tags/fluid/liquid_nitrogen.json',dict(replace=False,values=[ID+'liquid_nitrogen']))


if __name__=='__main__':
    chair()
    control()
    pod()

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


def pod():
    green=dict(aqua='18ce91',lamp='61f7aa',core='bbffcc',teal='269769',blue='14524a')
    atlas('cryo_enamel',green)
    atlas('cryo_glass',green,True)
    atlas('cryo_dark',dict(aqua='397069',lamp='488a76',core='77a796',teal='1e433d',blue='243339'))
    variants={}
    item=[]
    for part in range(3):
        for lit in [True,False]:
            e=[]
            box(e,(1,0,13),(15,16,16),'iron',north='blue')
            box(e,(4,0,12.5),(12,16,13),'shadow',north='teal')
            for x in (0,14):
                box(e,(x,0,2),(x+2,16,15),'zinc',north='pearl')
                box(e,(x+.25,0,1.25),(x+1.75,16,2),'shadow')
                box(e,(x+.625,0,1),(x+1.375,16,1.25),'aqua')
                for z in (5,11):
                    edge=2 if x==0 else 13.8
                    box(e,(edge,1,z),(edge+.2,15,z+1),'iron',east='trim',west='trim')
                box(e,(x,0,1),(x+2,1.5,15),'iron')
            for x in (2,12.5):
                box(e,(x,0,11.5),(x+1.5,16,13),'blue',north='lamp')
            for y in (4,11):
                box(e,(5,y,12),(11,y+.5,12.5),'teal',north='aqua')
            if part==0:
                box(e,(0,0,0),(16,2,16),'ink')
                box(e,(1,2,1),(15,3,14),'silver',up='teal')
                for i in range(4):
                    box(e,(3+2*i,.5,0),(4.5+2*i,1.5,.5),'shadow',north='lamp' if lit else 'amber')
                box(e,(12,.35,0),(14,1.65,.5),'shadow',north='core' if lit else 'rail')
            if part==2:
                box(e,(1,7,2),(15,13,14),'iron',down='lamp')
                box(e,(0,9,0),(16,14,15),'pearl')
                box(e,(1,14,1),(15,15.5,15),'zinc')
                box(e,(3,10,0),(13,13,1),'ink')
                for x in range(4,12,2):box(e,(x,10.75,0),(x+1.5,12.25,.5),'core')
                for x in (1,13):box(e,(x,7,0),(x+2,10,2),'shadow')
            name='cryo_pod_'+str(part)+('' if lit else '_off')
            for obj in e:
                for key in ('from','to'):obj[key]=list(obj[key])
            # Pull end caps clear of side trim and inset the control displays.
            if part==0:
                for a in e[-5:]:
                    a['from'][2]=.05
                    a['to'][2]=.55
                e[-7]['from'][2]=.6
            if part==2:
                e[-9]['from'][2]=1.1
                e[-7]['from'][2]=.55
            # Flush doors set between front runners and the rear coolant lines.
            for a in e:
                if a['from'][0]==0 and a['to'][0]==2 and a['from'][2]==2:a['from'][0]=.55
                if a['from'][0]==14 and a['to'][0]==16 and a['from'][2]==2:a['to'][0]=15.45
            for flip in (False,True):
                def side(y,z,Y,Z,mat,start=.12,end=.56):
                    x,X=(16-end,16-start) if flip else (start,end)
                    box(e,(x,y,z),(X,Y,Z),mat)
                side(1.6,3,15.9,12.95,'shadow',.35,.58)
                side(1.7,3.1,15.8,3.9,'pearl',.02,.38)
                side(1.7,11.7,15.8,12.5,'zinc',.02,.38)
                side(2,4.2,15.6,10,'silver',.11,.38)
                side(1.7,10.4,15.8,11.15,'aqua',.05,.38)
                if part==1:
                    side(4,4.6,14.2,9.55,'iron',.06,.14)
                    for i in range(5):side(5+i*1.7,5.1,5.8+i*1.7,9,'ink',0,.15)
                elif part==0:
                    side(5,4.8,6.4,9.6,'rail',0,.13)
                    side(7,4.8,8,9.6,'ink',0,.13)
                else:
                    side(3,4.7,5.4,9.5,'ink',0,.13)
                    side(6,4.7,6.8,9.5,'teal',0,.13)
            if not lit:
                for a in e:
                    for face in a['faces'].values():face.pop('neoforge_data',None)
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
    model('cryo_pod',item,'cryo_enamel',True)
    e=[]
    box(e,(2,0,.65),(14,16,.9),'teal')
    for x in (1.7,13.3):box(e,(x,0,.25),(x+1,16,1),'silver')
    for y in (0,15):box(e,(2,y,0),(14,y+1,1),'iron',north='zinc')
    box(e,(6,1,.1),(10,1.55,.4),'aqua')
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

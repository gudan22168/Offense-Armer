"""Rebuild the 8A head, shell, scan arc segments and inventory assets. Run after build_cryo.py."""
from build_cryo import atlas, check_faces
from build_lab import ASSETS, DATA, FACES, ID, BLOCK, box, png, model, save, state, variant, rgb
import json


def skin(name, parent, texture):
    save(ASSETS/'models/block'/(name+'.json'),dict(parent=BLOCK+parent,textures=dict(skin=BLOCK+texture)))


def shell():
    blue=dict(aqua='398aff',lamp='58caff',core='b6faff',teal='1e64ce',blue='203882',
              pearl='bacfe9',silver='739ac5',zinc='486698',iron='344566')
    atlas('induction',blue)
    atlas('induction_glass',blue,True)
    atlas('induction_dim',dict(blue,aqua='485f98',lamp='5776aa',core='7391c2',teal='22427b'))
    skin('induction_hatch','lab_hatch','induction_glass')
    path=ASSETS/'blockstates/cryo_pod.json'
    old=json.loads(path.read_text())['variants']
    pairs={k.split(',develop=')[0]:v for k,v in old.items() if 'develop=true' not in k}
    variants={}
    for k,v in pairs.items():
        variants[k+',develop=false']=v
        parent=v['model'].split('/')[-1]
        name=parent.replace('cryo_pod','induction')
        skin(name,parent,'induction_dim' if 'lit=false' in k else 'induction')
        variants[k+',develop=true']=dict(v,model=BLOCK+name)
    state('cryo_pod',dict(variants=variants))


def head():
    atlas('modulator',dict(aqua='16ddfa',core='b9ffff',lamp='ffb331',blue='244f90',teal='245e91'))
    variants={}
    for stage in range(4):
        live=stage==3
        e=[]
        # Collar, telescoping blue neck, and forked white hood.
        box(e,(1,-.45 if live else 0,1),(15,2,15),'ink',up='zinc')
        box(e,(2,2,2),(14,3,14),'aqua' if live else 'iron')
        box(e,(1,3,2),(15,10,15),'shadow',south='zinc')
        box(e,(2,10,2),(14,11,14),'blue' if live else 'ink')
        box(e,(4,11,3),(12,12,13),'silver')
        for x in (4.5,6.5,8.5,10.5):
            box(e,(x,12,5),(x+1,12.35,11),'ink',up='aqua' if live else 'iron')
        box(e,(6,3,0),(10,10,2),'blue',north='ink')
        for j in range(3):
            box(e,(6.75,4+j*1.8,-.25),(9.25,4.9+j*1.8,0),'silver',north='core' if live else 'zinc')
        for left in (True,False):
            installed=stage>=(1 if left else 2)
            color='aqua' if left else 'lamp'
            def b(x,y,z,X,Y,Z,m,**kwargs):
                if left:x,X=16-X,16-x
                box(e,(x,y,z),(X,Y,Z),m,**kwargs)
            b(1,3,.5,6,10,2,'ink')
            b(1,3,.15,6,4,.5,'zinc')
            b(1,9,.15,6,10,.5,'silver')
            if installed:
                b(1.5,4,-1,5.5,9,.5,'iron',north='blue')
                b(2,4.5,-1.25,5,8.5,-1,'shadow',north='ink')
                for k in range(3):
                    if left:b(2.25+k,5.5-.55*(k%2),-1.5,2.75+k,7.5+.55*(k%2),-1.25,color)
                    else:b(2.45,5+k*1.15,-1.5,4.55,5.55+k*1.15,-1.25,color)
            else:
                for k in range(4):b(2+k,5,.25,2.4+k,8,.5,'trim')
            offset=3 if live else 0
            b(-offset,3,2,1,10,14,'pearl',west='silver',east='silver')
            b(-offset,10,1,2,11,14,'white')
            if live:
                b(-3,1,3,0,3,13,'blue',down=color)
                for z in (3,6,9,12):
                    b(-3.45,4,z,-3,9,z+1,'iron',west=color,east=color)
                b(-3,-5,4,-1,1,12,'shadow')
                b(-3.3,-4,5,-3,-.25,11,color)
                b(-3.6,-6,3,-.4,-5,13,'pearl',down='blue')
            else:
                b(2,11,1,4,12,14,'pearl')
        name='developer_'+str(stage)
        check_faces(e)
        model(name,e,'modulator')
        for i,d in enumerate(FACES[:4]):variants[f'facing={d},stage={stage}']=variant(name,i*90)
    state('ability_developer_1',dict(variants=variants))
    # Keep the sealed crate texture for the inventory item.


def arcs():
    for name,color in [('wave','aqua'),('neural','lamp')]:
        for hub in (False,True):
            e=[]
            box(e,(4.65,7.25,7),(11.35,8.75,9),'ink',up='blue')
            box(e,(4.95,7.55,6.6),(11.05,8.45,7),color)
            box(e,(5.1,7.65,9),(10.9,8.35,9.25),color)
            if hub:
                box(e,(5,8.75,6),(11,10.25,10),'pearl',up='silver')
                box(e,(5,5.75,6),(11,7.25,10),'iron',down='zinc')
                box(e,(5.5,6.25,5),(10.5,9.75,6),'blue',north='ink')
                for j in range(3):
                    box(e,(6+j*1.5,6.9,4.75),(7+j*1.5,9.1,5),color)
                box(e,(6,10.25,7),(10,10.55,9),color)
            else:
                box(e,(5.15,8.75,6.7),(10.85,9.3,9.2),'pearl')
                box(e,(5.15,6.7,6.7),(10.85,7.25,9.2),'iron')
            check_faces(e)
            model('scanner_'+name+('_hub' if hub else ''),e,'modulator')


def icon(name,rows,palette):
    colors={k:rgb(v)+[255] for k,v in palette.items()}
    assert len(rows)==16 and all(len(r)==16 for r in rows)
    png(ASSETS/'textures/item'/(name+'.png'),[bytes(sum([colors.get(c,[0]*4) for c in row],[])) for row in rows],4)
    save(ASSETS/'models/item'/(name+'.json'),dict(parent='minecraft:item/generated',textures=dict(layer0=ID+'item/'+name)))


def parts():
    metal=dict(k='142035',s='556378',a='95adc4',w='e8f5f9',g='e7aa48',b='25487a')
    for wave in (True,False):
        marks=['....w....','...w.w...','.w.w.w.w.','w.w...w.w','..w...w..'] if wave else [
            '.....ww..','....ww...','...wwww..','....ww...','...ww....']
        rows=['................','....kkkkkkkk....','..kkwaaawaaakk..','.kwssssssssssak.','.kakkkkkkkkkksk.']
        rows+=['.kak'+line.replace('.','b')+'sk.' for line in marks]
        rows+=['.kskkkkkkkkkksk.','.kawssssswsssak.','..kkkkkkkkkkkk..','...kgkgkgkgkgk..','...kkkkkkkkkkk..','................']
        icon('wave_module' if wave else 'neural_module',rows,dict(metal,w='83ffff' if wave else 'ffda60',b='126488' if wave else '9f4723'))
    icon('development_serum',[
        '.....kkkkkk.....','....kwwaaaak....','....kssssssk....','.....kggggk.....','....kwaaaask....',
        '...kawwwaaask...','...kwkrrrrrsk...','...kwrhhhhdrk...','...kwrhrrrdrk...','...karrrrddrk...',
        '...karrhdddrk...','...ksrdddddrk...','...kassssssak...','....kaaaaask....','.....kkkkkk.....','................'],
        dict(metal,r='e62c40',d='9e163a',h='ff8177'))


def recipes():
    def recipe(name,pattern,key):
        inputs={k:(v if isinstance(v,dict) else dict(item='minecraft:'+v)) for k,v in key.items()}
        save(DATA/'offense_armer/recipe'/(name+'.json'),dict(type='minecraft:crafting_shaped',category='misc',pattern=pattern,
            key=inputs,result=dict(id=ID+name)))
    recipe('wave_module',['ICI','LQL','IRI'],dict(I='iron_nugget',C='copper_ingot',L='lapis_lazuli',Q='quartz',R='redstone'))
    recipe('neural_module',['IGI','CRC','IGI'],dict(I='iron_nugget',G='gold_ingot',C='copper_ingot',R='repeater'))
    recipe('ability_developer_1',['IRI','CTC','IBI'],dict(I='iron_ingot',R='redstone_block',C='comparator',B='copper_block',
        T=dict(type='neoforge:components',items=ID+'memory_card',components={ID+'research':1})))


if __name__=='__main__':
    shell()
    head()
    arcs()
    parts()
    recipes()

"""Pixel layouts for the two menus and the throwable inventory sprite.
Run with Python 3.11+ from the repository root. No external libraries.
"""
from math import cos, sin, radians
from build_machines import ASSETS, png

textures = ASSETS / 'textures'


class Panel:
    def __init__(self, w, h):
        self.rows = [bytearray(w*4) for _ in range(h)]

    def rect(self, x, y, w, h, color):
        row = bytes.fromhex(color+'ff')*w
        for j in range(y, y+h):
            self.rows[j][4*x:4*(x+w)] = row

    def plate(self, x, y, w, h, light, body, shadow):
        self.rect(x, y, w, h, shadow)
        self.rect(x, y, w-1, h-1, light)
        self.rect(x+1, y+1, w-2, h-2, body)

    def disc(self, cx, cy, r, color):
        for y in range(-r, r+1):
            width = int((r*r-y*y)**0.5)
            self.rect(cx-width, cy+y, width*2+1, 1, color)

    def screw(self, x, y):
        self.disc(x, y, 3, '49473f')
        self.disc(x, y, 2, 'aaa998')
        self.rect(x-1, y-1, 3, 1, 'f6f3d9')
        self.rect(x-1, y, 3, 1, '4f5148')

    def frame(self, w, h, edge, light, body, dark):
        for d in range(4):
            self.rect(3-d, d, w-6+2*d, h-2*d, edge)
        self.plate(3, 2, w-6, h-4, light, body, dark)
        self.plate(2, 3, w-4, h-6, light, body, dark)
        self.plate(4, 4, w-8, h-8, light, body, dark)


def compressor():
    p = Panel(202, 202)
    p.frame(202,202,'293e40','fffef5','dde1d6','82938f')
    # Enamel header and raised compressor ribs
    p.rect(5,20,192,1,'226566')
    p.rect(5,21,192,2,'3baba4')
    p.rect(5,23,192,1,'fffff5')
    for x in (6,188):
        for y in range(108,189,4):
            p.plate(x,y,8,3,'9ea9a2','808e8a','f8f9ee')
    for x in (10,191):
        p.screw(x,11)
        p.screw(x,194)
    for i in range(3):
        p.rect(19+4*i,9,3,8,'167e79')
        p.rect(19+4*i,9,2,1,'63c9c3')
    p.plate(138,6,46,13,'84938f','c5cec4','ffffff')
    # Shared manifold running behind the three glass columns
    p.plate(11,48,178,8,'6b7b75','8e9f98','fffffa')
    p.plate(11,49,178,5,'9dd4c8','398e87','2d6662')
    for x in (55,99,143):
        p.plate(x-3,46,6,10,'fafff9','b5c0b6','60736d')
    for x,c in [(33,'c4732a'),(77,'4b89ad'),(121,'168678')]:
        p.plate(x-17,25,34,53,'fcfff9','ccd5cb','8b9c95')
        p.plate(x-15,26,30,51,'f4f7ef','f2f4e9','b6c4ba')
        p.plate(x-10,37,20,29,'596765','839490','ffffff')
        p.rect(x-8,39,16,25,'374746')
        for y in (36,65):
            p.plate(x-11,y,22,3,'57706c','99a9a2','516961')
            p.rect(x-5,y+1,10,1,c)
        for y in range(40,65,4):
            p.rect(x+10,y,3 if y%8==0 else 2,1,'61766d')
    p.plate(154,26,40,51,'ffffff','bdcbc1','7a8f84')
    p.plate(163,40,24,22,'8d9f96','748b80','f9faf0')
    p.plate(8,80,186,18,'607a6c','c1dab0','ffffff')
    p.plate(16,114,170,79,'a7b2a7','c5c6c0','faf9f2')
    for x in range(102,183,4):
        p.rect(x,107,2,1,'82958a')
    png(textures/'gui/compressor.png',p.rows,4)


def geothermal():
    p = Panel(252,212)
    p.frame(252,212,'392721','ffd280','b76638','6e3928')
    # Cast bronze rim, black enamel nameplate and cream porcelain meter
    p.plate(5,5,242,17,'e39a52','44342b','773e2b')
    p.plate(6,23,240,55,'663829','e6b470','ffe6a6')
    p.plate(69,25,175,51,'875333','f6dfab','fff5cf')
    for y in (39,51,63):
        p.rect(72,y,169,1,'d5af76')
    for x in (10,241):
        p.screw(x,13)
    for r,c in [(26,'633726'),(25,'ffdf91'),(23,'a26435'),(22,'392b22'),(20,'fff2ca')]:
        p.disc(37,50,r,c)
    for i in range(41):
        a = radians(210 - 6*i)
        for r in range(14 if i%4==0 else 17,20):
            p.rect(37+round(r*cos(a)),50-round(r*sin(a)),1,1,'b5381d' if i>=36 else '553727')
    p.plate(26,57,23,11,'cfa567','fffbdd','e0b981')
    # Ruled dispatch sheet, terminal rail and retaining clips
    p.plate(6,79,240,105,'834e33','fae9c4','ffdd9c')
    p.rect(8,80,236,14,'855036')
    for i in range(4):
        y = 95+22*i
        if i%2==1:
            p.rect(8,y,236,22,'f6e0b7')
        p.rect(8,y+21,236,1,'d5b887')
    for x in (149,220):
        p.rect(x,95,1,87,'d5b887')
    p.plate(6,185,240,20,'7f452e','d28a4c','ffcc7c')
    for x in range(111,144,8):
        for j in range(10):
            p.rect(x+4-j//2,190+j,4,1,'714327')
    png(textures/'gui/geothermal.png',p.rows,4)


def grenade():
    # Palette-indexed item, one texel per cell
    colors = dict(k='23343f',b='386779',c='39bbcf',w='effdf6',t='8cfff5',
                  i='b0cbce',s='6f898a',g='f3ab39',d='187d99',o='c16c28')
    sprite = [
        '................',
        '.....kkkkkk.....',
        '....kiwwwiskk...',
        '....kssssskbsk..',
        '.....kgggok.kk..',
        '....kkkkkkkk....',
        '...kiwwwwwisk...',
        '..kskkkkkkkkbk..',
        '..kktctwdtcdkk..',
        '..kktwtwtwcdkk..',
        '..kktcwwwctdkk..',
        '..kkcwtwtwcdkk..',
        '..kkdccwtcdbkk..',
        '...ksssssssbk...',
        '....kkkkkkkk....',
        '................',
    ]
    p = Panel(16,16)
    for y,row in enumerate(sprite):
        assert len(row)==16
        for x,key in enumerate(row):
            if key != '.':
                p.rect(x,y,1,1,colors[key])
    png(textures/'item/nitrogen_grenade.png',p.rows,4)


if __name__ == '__main__':
    compressor()
    geothermal()
    grenade()

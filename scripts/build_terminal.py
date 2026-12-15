"""Build the 264x192 handheld terminal and the 16x16 memory card sprite."""
from build_panels import Panel, png, textures


def terminal():
    p = Panel(264,192)
    p.frame(264,192,'292d29','fffceb','d1cfc2','85877b')
    # Magnesium shell, slotted screws and the spring clip along the right edge
    for x in (10,253):
        for y in (13,180):
            p.screw(x,y)
    for x in range(132,173,5):
        p.plate(x,9,3,10,'84857b','515951','f2f0dd')
    p.disc(20,13,4,'78796a')
    p.disc(20,13,3,'334f41')
    p.disc(20,13,2,'6ccb87')
    p.rect(19,12,2,1,'deffb7')
    p.plate(255,48,5,48,'5a5d50','898877','faf3dc')
    p.rect(256,51,3,42,'393c34')
    p.rect(256,53,3,10,'df834d')
    # The LCD bezel is recessed into the shell.
    p.plate(10,23,244,134,'76796c','646a5d','fffbe7')
    p.plate(12,25,240,129,'373f35','394038','878b78')
    p.rect(16,28,232,122,'68805a')
    p.rect(17,29,230,120,'c2d694')
    p.rect(17,29,230,16,'253e2b')
    for y in range(46,149,2):
        p.rect(17,y,230,1,'bed291')
    p.rect(17,145,230,4,'b0c582')
    for x in range(21,245,4):
        p.rect(x,146,2,1,'758d57')
    # Five independent keycaps
    for i in range(5):
        x = 14 + 48*i
        p.rect(x,163,44,20,'4b5149')
        p.plate(x+1,163,42,18,'fffef5','eae6d9','a09f90')
        p.rect(x+3,165,36,1,'f4f2ea')
    png(textures/'gui/terminal.png',p.rows,4)


def card():
    p = Panel(16,16)
    p.rect(2,1,10,14,'242a2d')
    p.rect(12,2,1,13,'242a2d')
    p.rect(13,3,1,12,'242a2d')
    p.rect(3,2,8,12,'4e625f')
    p.rect(11,3,1,11,'40534e')
    p.rect(12,4,1,10,'354340')
    for x in range(4,11,2):
        p.rect(x,2,1,3,'f4c05b')
        p.rect(x,2,1,1,'ffeb9c')
    p.rect(3,6,10,7,'edeada')
    p.rect(3,6,10,2,'37a492')
    p.rect(4,9,5,1,'415453')
    p.rect(4,11,3,1,'889487')
    p.rect(10,10,2,2,'d97b3f')
    png(textures/'item/memory_card.png',p.rows,4)


if __name__ == '__main__':
    card()
    terminal()

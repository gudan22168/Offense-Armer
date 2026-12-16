"""Build the 264x192 handheld terminal and its 32x32 inventory sprite."""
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


def handheld():
    # The old registry path is retained for saved items, recipes and loot tables.
    p = Panel(32,32)
    edge='252c30'
    p.rect(4,3,23,26,edge)
    p.rect(3,4,25,24,edge)
    p.rect(5,2,20,28,edge)
    p.rect(26,9,3,11,edge)
    p.plate(5,4,22,24,'e2dfc7','96998d','50585a')
    p.plate(4,4,22,22,'ffffee','d7d5c2','787e75')
    p.rect(5,3,20,2,'fffceb')
    p.rect(26,10,2,7,'bd622c')
    p.rect(26,10,1,5,'ffad50')
    p.plate(6,6,18,14,'7b796e','273732','fffbe6')
    p.rect(8,8,14,10,'426249')
    p.rect(8,9,14,9,'9fbf6e')
    for i,height in enumerate([1,2,4,7,5,3]):
        p.rect(9+2*i,17-height,1,height,'2d523b')
    p.rect(9,10,4,1,'e8f6a7')
    p.rect(20,4,3,1,'4cb090')
    p.rect(7,4,7,1,'6e7368')
    p.rect(6,21,18,4,'615f53')
    for x in (7,11,15,19):
        p.plate(x,21,4,3,'fffbe9','c2c2ac' if x<19 else 'f58b38','69695c')
    p.rect(8,26,13,1,'555d58')
    png(textures/'item/memory_card.png',p.rows,4)


if __name__ == '__main__':
    handheld()
    terminal()

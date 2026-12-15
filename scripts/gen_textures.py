#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成氮气装甲 mod 的 16x16 物品贴图。"""
import os
from PIL import Image, ImageDraw

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main",
                   "resources", "assets", "offense_armer", "textures", "item")
os.makedirs(OUT, exist_ok=True)


def new_canvas():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def draw_flask(path, liquid, highlight=(255, 255, 255, 200), cork=(107, 74, 43, 255)):
    img = new_canvas()
    d = ImageDraw.Draw(img)
    glass = (208, 226, 240, 255)
    glass_dark = (150, 178, 196, 255)
    # 瓶塞
    d.rectangle([7, 1, 9, 3], fill=cork)
    # 瓶颈玻璃
    d.rectangle([7, 3, 9, 5], fill=glass)
    # 瓶身（圆底烧瓶）
    d.ellipse([3, 4, 12, 15], fill=glass, outline=glass_dark)
    # 液体（瓶身下半）
    d.ellipse([5, 9, 10, 14], fill=liquid)
    # 高光
    d.ellipse([4, 6, 6, 8], fill=highlight)
    img.save(path)


def draw_bottle(path):
    # 原生物品分辨率。带棱角的保温瓶、铜色颈圈、双层玻璃和蓝色液面。
    colors = dict(k="19283d", s="425773", m="7892a7", l="bacfda", w="ecfcff",
                  g="ffc366", o="ae5829", t="8dffff", a="30d5f0", b="148ecf",
                  d="11568e", v="234568", h="ffffff")
    pixels = [
        ".....kkkkkk.....",
        "....klwwlmsk....",
        "....ksmsmsvk....",
        ".....kgwgok.....",
        "....kslllmsk....",
        "...kwhwwwllmk...",
        "..kmwskkkksmsk..",
        "..klkwtllavksk..",
        "..kwkhttwaaksk..",
        "..klkwattabksk..",
        "..kmktawabdksk..",
        "..klkabbtbdksk..",
        "..kmkbabdddksk..",
        "..ksmkkkkkmsvk..",
        "...klwwllmsvk...",
        "....kkkkkkkk....",
    ]
    assert len(pixels) == 16 and all(len(row) == 16 for row in pixels)
    sprite = new_canvas()
    sprite.putdata([tuple(bytes.fromhex(colors[c] + 'ff')) if c != '.' else (0, 0, 0, 0)
                    for row in pixels for c in row])
    sprite.save(path)


# 5 阶能力开发药，颜色逐级从浅白到深冰蓝
draw_flask(os.path.join(OUT, "ability_potion_1.png"), (235, 240, 248, 255))
draw_flask(os.path.join(OUT, "ability_potion_2.png"), (135, 195, 245, 255))
draw_flask(os.path.join(OUT, "ability_potion_3.png"), (95, 210, 235, 255))
draw_flask(os.path.join(OUT, "ability_potion_4.png"), (70, 140, 225, 255))
draw_flask(os.path.join(OUT, "ability_potion_5.png"), (205, 232, 255, 255))

# 液氮瓶
draw_bottle(os.path.join(OUT, "liquid_nitrogen_bottle.png"))

print("textures generated ->", OUT)
for f in sorted(os.listdir(OUT)):
    print("  ", f)

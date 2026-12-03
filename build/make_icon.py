import os
from PIL import Image, ImageDraw

SIZES = {"mdpi":48, "hdpi":72, "xhdpi":96, "xxhdpi":144, "xxxhdpi":192}
BASE = r"D:/lightread/app/res"

def make(size):
    s = size * 4
    img = Image.new("RGBA", (s, s), (0,0,0,0))
    d = ImageDraw.Draw(img)
    # gradient rounded square
    grad = Image.new("RGBA", (s, s), (0,0,0,0))
    gd = ImageDraw.Draw(grad)
    top = (10, 132, 255); bot = (0, 88, 208)
    for y in range(s):
        f = y / max(1, s-1)
        c = (int(top[0]+(bot[0]-top[0])*f), int(top[1]+(bot[1]-top[1])*f), int(top[2]+(bot[2]-top[2])*f), 255)
        gd.line([(0,y),(s,y)], fill=c)
    mask = Image.new("L", (s, s), 0)
    md = ImageDraw.Draw(mask)
    md.rounded_rectangle([0,0,s-1,s-1], radius=int(s*0.225), fill=255)
    img.paste(grad, (0,0), mask)
    # white open book
    w = s * 0.52
    h = s * 0.36
    cx = s/2; cy = s/2 + s*0.02
    left = cx - w/2; top_y = cy - h/2
    lw = max(2, int(s*0.035))
    white = (255,255,255,255)
    # two pages as filled rounded quads
    d.polygon([(left, top_y + h*0.08), (cx - s*0.02, top_y), (cx - s*0.02, top_y + h), (left, top_y + h*0.92)], fill=white)
    d.polygon([(cx + s*0.02, top_y), (left + w, top_y + h*0.08), (left + w, top_y + h*0.92), (cx + s*0.02, top_y + h)], fill=white)
    # spine gap
    d.line([(cx, top_y - s*0.005), (cx, top_y + h)], fill=top+(255,), width=max(2, int(s*0.018)))
    img = img.resize((size, size), Image.LANCZOS)
    return img

for name, size in SIZES.items():
    folder = os.path.join(BASE, "mipmap-" + name)
    os.makedirs(folder, exist_ok=True)
    make(size).save(os.path.join(folder, "ic_launcher.png"))
print("icons done")

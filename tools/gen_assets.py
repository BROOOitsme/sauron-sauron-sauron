"""Generates item icons, models, blockstates, loot tables and lang for every eye colour."""
import json, math, os, random
from PIL import Image

COLORS = {  # must match EyeColor.java
 "red":0xFF4A0C,"orange":0xFF8A14,"yellow":0xFFD21E,"lime":0x8CFF1E,"green":0x1ED24A,"cyan":0x14E0D8,
 "light_blue":0x46B4FF,"blue":0x2856FF,"purple":0x9A32FF,"magenta":0xFF32E0,"pink":0xFF6EB4,
 "white":0xD8E6FF,"light_gray":0xB4B8C8,"gray":0x78808F,"brown":0xB0601C,"black":0x5A1EB4}
ROOT = "src/main/resources"
A = f"{ROOT}/assets/eyeofsauron"; D = f"{ROOT}/data/eyeofsauron"

def lerp(a,b,t): return tuple(a[i]+(b[i]-a[i])*t for i in range(3))
def ss(e0,e1,x):
    t=max(0,min(1,(x-e0)/(e1-e0))); return t*t*(3-2*t)

def icon(rgb, seed=7):
    rnd = random.Random(seed)
    C = tuple(((rgb>>s)&255)/255 for s in (16,8,0))
    Hh = lerp(C,(1,.93,.72),.78)
    noise = [[rnd.random() for _ in range(16)] for _ in range(16)]
    img = Image.new("RGBA",(16,16),(0,0,0,0))
    for y in range(16):
        for x in range(16):
            px=(x+.5-8)/8; py=(8-(y+.5))/8
            r=math.hypot(px,py*1.12)
            n=noise[y][x]
            edge=.82+.18*(n-.5)
            if r>edge: continue
            # slit pupil
            w=.16*math.sqrt(max(0,1-(py/.66)**2))
            if abs(px)<w and abs(py)<.66:
                img.putpixel((x,y),(int(C[0]*12),int(C[1]*12),int(C[2]*12),255)); continue
            dist=max(abs(px)-w,0)
            heat=.3+.45*(1-r)+.55*math.exp(-dist*11)+.35*(n-.5)
            c=lerp(tuple(v*.25 for v in C),tuple(v*.8 for v in C),ss(.05,.45,heat))
            c=lerp(c,tuple(min(1,v*1.2) for v in C),ss(.4,.75,heat))
            c=lerp(c,Hh,ss(.75,1.05,heat))
            c=lerp(c,(1,1,1),ss(1.1,1.4,heat))
            img.putpixel((x,y),tuple(int(max(0,min(1,v))*255) for v in c)+(255,))
    return img

lang = {"itemGroup.eyeofsauron":"Eye of Sauron",
        "eyeofsauron.configuration.title":"Eye of Sauron",
        "eyeofsauron.configuration.gaze":"Gaze effect",
        "eyeofsauron.configuration.overlayStrength":"Overlay strength",
        "eyeofsauron.configuration.cameraShake":"Camera tremble",
        "eyeofsauron.configuration.fovSqueeze":"Tunnel vision (FOV)",
        "eyeofsauron.configuration.heartbeat":"Heartbeat sound",
        "eyeofsauron.configuration.requireLineOfSight":"Walls block the gaze"}
for name,rgb in COLORS.items():
    bid=f"{name}_eye_of_sauron"
    for sub in ("textures/item","textures/block","models/item","models/block","blockstates"):
        os.makedirs(f"{A}/{sub}",exist_ok=True)
    os.makedirs(f"{D}/loot_table/blocks",exist_ok=True)
    img=icon(rgb)
    img.save(f"{A}/textures/item/{bid}.png"); img.save(f"{A}/textures/block/{bid}.png")
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":f"eyeofsauron:item/{bid}"}},
              open(f"{A}/models/item/{bid}.json","w"),indent=2)
    json.dump({"textures":{"particle":f"eyeofsauron:block/{bid}"}},open(f"{A}/models/block/{bid}.json","w"),indent=2)
    json.dump({"variants":{"":{"model":f"eyeofsauron:block/{bid}"}}},open(f"{A}/blockstates/{bid}.json","w"),indent=2)
    json.dump({"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":f"eyeofsauron:{bid}"}],
              "conditions":[{"condition":"minecraft:survives_explosion"}]}],"random_sequence":f"eyeofsauron:blocks/{bid}"},
              open(f"{D}/loot_table/blocks/{bid}.json","w"),indent=2)
    pretty=" ".join(p.capitalize() for p in name.split("_"))
    lang[f"block.eyeofsauron.{bid}"]=f"{pretty} Eye of Sauron"
os.makedirs(f"{A}/lang",exist_ok=True)
json.dump(lang,open(f"{A}/lang/en_us.json","w"),indent=2)
# pickaxe-mineable tag
os.makedirs(f"{ROOT}/data/minecraft/tags/block/mineable",exist_ok=True)
json.dump({"values":[f"eyeofsauron:{n}_eye_of_sauron" for n in COLORS]},
          open(f"{ROOT}/data/minecraft/tags/block/mineable/pickaxe.json","w"),indent=2)
# preview sheet (not shipped)
sheet=Image.new("RGBA",(16*16*8,16*8),(30,30,30,255))
for i,(n,rgb) in enumerate(COLORS.items()):
    sheet.paste(icon(rgb).resize((128,128),Image.NEAREST),(i*128,0),icon(rgb).resize((128,128),Image.NEAREST))
sheet.save("tools/icon_preview.png")
print("ok")

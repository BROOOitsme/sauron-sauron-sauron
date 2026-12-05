"""Generates the eye resource pack's models and seamlessly looping animated textures.

Writes src/resourcepack/ (pack.mcmeta, ender_eye.json overrides, 16 flat eye models and 16
animated textures). The textures are the HDR eye from preview_hdr.py, tone-mapped with ACES into
a straight-alpha PNG, so players without the mod see the same fire, just without real bloom.
Run: python3 -I tools/gen_pack_textures.py
"""
import json, os, re, sys
import numpy as np
from PIL import Image
sys.path.insert(0, os.path.dirname(__file__))
from preview_hdr import body_hdr, aces

SIZE, FRAMES, FRAMETIME, LOOP = 128, 16, 3, 2.4   # 16 frames x 3 ticks = 2.4 s loop
ROOT = "src/resourcepack"

def colours():
    src = open("src/main/java/dev/eyeofsauron/EyeColor.java").read()
    return [(n, int(h, 16)) for n, h in re.findall(r'\w+\("(\w+)", 0x([0-9A-Fa-f]{6})', src)]

def frame(C, t, seed):
    # Seamless loop: cross-fade the fire at t with the fire one loop earlier.
    w = t / LOOP
    e1, a1 = body_hdr(SIZE, C, t + seed)
    e0, a0 = body_hdr(SIZE, C, t - LOOP + seed)
    E = e1 * (1 - w) + e0 * w
    A = a1 * (1 - w) + a0 * w
    # A soft glow inside the texture (no real bloom without the mod).
    u = (np.arange(SIZE) + .5) / SIZE
    X, Y = np.meshgrid(u, u[::-1]); r = np.hypot((X - .5) * 2, (Y - .5) * 2)
    Cl = np.array(C) ** 2.2
    glow = Cl * (0.9 * np.exp(-(r / .55) ** 2) * np.maximum(0, 1 - r * r) ** 2)[..., None]
    mapped = aces(E + glow * (1 - A[..., None]))
    glow_alpha = np.clip(mapped.max(-1) * 1.2, 0, 1)
    alpha = np.clip(np.maximum(A, glow_alpha), 0, 1)
    straight = np.where(alpha[..., None] > 1e-4, mapped / np.maximum(alpha[..., None], 1e-4), 0)
    rgb = np.clip(straight, 0, 1) ** (1 / 2.2)
    return np.dstack([rgb, alpha])

def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f: json.dump(data, f, indent=2)

def flat_model(name):
    face = {"texture": "#eye", "shade": False}
    return {
        "textures": {"eye": f"eyeofsauron:item/eye_{name}", "particle": f"eyeofsauron:item/eye_{name}"},
        "gui_light": "front",
        "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "shade": False, "faces": {
            "south": dict(face, uv=[0, 0, 16, 16]), "north": dict(face, uv=[16, 0, 0, 16])}}],
        "display": {
            "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
            "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
        },
    }

def main():
    cols = colours(); assert len(cols) == 16
    write_json(f"{ROOT}/pack.mcmeta", {"pack": {"pack_format": 34,
        "description": "Eye of Sauron - eye textures for players without the mod"}})
    write_json(f"{ROOT}/assets/minecraft/models/item/ender_eye.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/ender_eye"},
        "overrides": [{"predicate": {"custom_model_data": i + 1}, "model": f"eyeofsauron:item/eye_{n}"}
                      for i, (n, _) in enumerate(cols)]})
    for i, (name, hexv) in enumerate(cols):
        C = ((hexv >> 16 & 255) / 255, (hexv >> 8 & 255) / 255, (hexv & 255) / 255)
        frames = [frame(C, k * LOOP / FRAMES, 3.0 + i * 1.37) for k in range(FRAMES)]
        strip = (np.clip(np.concatenate(frames, axis=0), 0, 1) * 255).astype(np.uint8)
        tex = f"{ROOT}/assets/eyeofsauron/textures/item/eye_{name}.png"
        os.makedirs(os.path.dirname(tex), exist_ok=True)
        Image.fromarray(strip, "RGBA").save(tex, optimize=True)
        write_json(tex + ".mcmeta", {"animation": {"frametime": FRAMETIME, "interpolate": True}})
        write_json(f"{ROOT}/assets/eyeofsauron/models/item/eye_{name}.json", flat_model(name))
        print(name, os.path.getsize(tex) // 1024, "KB")

if __name__ == "__main__":
    main()

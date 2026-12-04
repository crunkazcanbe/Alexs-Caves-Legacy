#!/usr/bin/env python3
"""Forlorn Hollows asset fixes run after convert_assets.py: 1.12 blockstates for walls/buttons, dreadbow + beholder item
models, the original structure templates converted to 1.12 block names, the ruins loot table and the watcher shader."""
import json, os, gzip
import nbtlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = ROOT + '/src/main/resources/assets/alexscaves'
REF = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources')

def load(p): return json.load(open(p))
def save(p, d):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(d, open(p, 'w'), indent=1)

# ---- walls: 1.20 north=low|tall -> 1.12 boolean north=true (tall variant dropped)
for wall in ['guanostone_wall', 'guanostone_brick_wall', 'coprolith_wall', 'smooth_coprolith_wall']:
    p = f'{A}/blockstates/{wall}.json'
    if not os.path.exists(p): continue
    d = load(p); parts = []
    for part in d['multipart']:
        w = part.get('when', {})
        if any(v == 'tall' for v in w.values()): continue
        part['when'] = {k: ('true' if v == 'low' else v) for k, v in w.items()}
        parts.append(part)
    d['multipart'] = parts; save(p, d)

# ---- button: face=floor|wall|ceiling + facing -> 1.12 facing (6 way) + powered
p = f'{A}/blockstates/thornwood_button.json'
if os.path.exists(p):
    d = load(p); v = d['variants']; out = {}
    for f in ['north', 'south', 'east', 'west', 'up', 'down']:
        for pw in ['false', 'true']:
            key = f'face=wall,facing={f},powered={pw}' if f not in ('up', 'down') else f"face={'floor' if f == 'up' else 'ceiling'},facing=north,powered={pw}"
            if key in v: out[f'facing={f},powered={pw}'] = v[key]
    d['variants'] = out; save(p, d)

# ---- dreadbow: 2D sprite with 1.12 pull overrides (the original renders a 3D model in hand)
I = f'{A}/models/item'
save(f'{I}/dreadbow.json', {'parent': 'item/bow', 'textures': {'layer0': 'alexscaves:item/dreadbow'}, 'overrides': [
    {'predicate': {'pulling': 1}, 'model': 'alexscaves:item/dreadbow_pulling_0'},
    {'predicate': {'pulling': 1, 'pull': 0.5}, 'model': 'alexscaves:item/dreadbow_pulling_1'},
    {'predicate': {'pulling': 1, 'pull': 0.9}, 'model': 'alexscaves:item/dreadbow_pulling_2'}]})
for i in range(3): save(f'{I}/dreadbow_pulling_{i}.json', {'parent': 'item/bow', 'textures': {'layer0': f'alexscaves:item/dreadbow_pulling_{i}'}})
# beholder item renders through its TileEntityItemStackRenderer
p = f'{I}/beholder.json'
if os.path.exists(p):
    d = load(p); d['parent'] = 'builtin/entity'; d.pop('textures', None); d['textures'] = {'particle': 'alexscaves:entity/beholder'}; save(p, d)

# ---- structures: 1.20 templates -> 1.12 block names (assets/alexscaves/structures/*.nbt)
def S(**k): return {k2: nbtlib.String(v) for k2, v in k.items()}
def conv(name, props):
    pr = {k: str(v) for k, v in props.items() if k != 'waterlogged'}
    n = name.split(':', 1)[1] if name.startswith('minecraft:') else None
    if name.startswith('alexscaves:'):
        b = name.split(':', 1)[1]
        if b.endswith('_wall'): pr = {k: ('false' if v == 'none' else 'true' if v in ('low', 'tall') else v) for k, v in pr.items()}
        if b == 'potted_thornwood_sapling': return 'minecraft:flower_pot', {}, None
        if b in ('forsaken_idol', 'thornwood_branch', 'guano_layer'): pr = {k: v for k, v in pr.items() if k in ('facing', 'layers')}
        if b == 'thornwood_door' or b == 'thornwood_trapdoor': pr.pop('powered', None)
        return name, pr, None
    T = {'barrel': ('minecraft:chest', {'facing': pr.get('facing', 'north') if pr.get('facing') in ('north', 'south', 'east', 'west') else 'north'}),
         'chain': ('minecraft:iron_bars', {}), 'cobweb': ('minecraft:web', {}), 'composter': ('minecraft:cauldron', {}), 'loom': ('minecraft:crafting_table', {}),
         'dark_oak_planks': ('minecraft:planks', {'variant': 'dark_oak'}), 'packed_mud': ('minecraft:dirt', {'variant': 'coarse_dirt'}),
         'mud_bricks': ('alexscaves:smooth_coprolith', {}), 'red_carpet': ('minecraft:carpet', {'color': 'red'})}
    if n in T: return T[n][0], T[n][1], None
    if n in ('dark_oak_log', 'stripped_dark_oak_log'): return 'minecraft:log2', {'variant': 'dark_oak', 'axis': pr.get('axis', 'y')}, None
    if n == 'dark_oak_slab':
        t = pr.get('type', 'bottom')
        return ('minecraft:double_wooden_slab', {'variant': 'dark_oak'}, None) if t == 'double' else ('minecraft:wooden_slab', {'variant': 'dark_oak', 'half': t}, None)
    if n == 'dark_oak_trapdoor': return 'minecraft:trapdoor', {k: pr[k] for k in ('facing', 'half', 'open') if k in pr}, None
    if n == 'mud_brick_stairs': return 'alexscaves:smooth_coprolith_stairs', pr, None
    if n == 'mud_brick_wall': return 'alexscaves:smooth_coprolith_wall', {'up': 'true'}, None
    if n in ('candle', 'red_candle'): return ('minecraft:torch', {'facing': 'up'}, None) if pr.get('lit') == 'true' else ('minecraft:air', {}, None)
    if n == 'red_wall_banner': return 'minecraft:wall_banner', {'facing': pr.get('facing', 'north')}, {'id': nbtlib.String('minecraft:banner'), 'Base': nbtlib.Int(1)}
    if n == 'skeleton_skull': return 'minecraft:skull', {'facing': 'up', 'nodrop': 'false'}, {'id': nbtlib.String('minecraft:skull'), 'SkullType': nbtlib.Byte(0), 'Rot': nbtlib.Byte(int(pr.get('rotation', '0')))}
    return name, pr, None

SD = f'{REF}/data/alexscaves/structures'
os.makedirs(f'{A}/structures', exist_ok=True)
for f in sorted(os.listdir(SD)):
    if not f.startswith('forlorn_'): continue
    src = nbtlib.load(f'{SD}/{f}')
    pal, extra = [], []
    for e in src['palette']:
        nm, pr, te = conv(str(e['Name']), dict(e.get('Properties', {})))
        c = nbtlib.Compound({'Name': nbtlib.String(nm)})
        if pr: c['Properties'] = nbtlib.Compound({k: nbtlib.String(v) for k, v in pr.items()})
        pal.append(c); extra.append(te)
    blocks = []
    for b in src['blocks']:
        st = int(b['state'])
        nb = nbtlib.Compound({'pos': b['pos'], 'state': nbtlib.Int(st)})
        name = str(pal[st]['Name'])
        if extra[st] is not None: nb['nbt'] = nbtlib.Compound(extra[st])
        elif name == 'minecraft:structure_block' and 'nbt' in b:
            nb['nbt'] = nbtlib.Compound({'id': nbtlib.String('minecraft:structure_block'), 'mode': nbtlib.String('DATA'), 'metadata': b['nbt'].get('metadata', nbtlib.String(''))})
        elif name == 'minecraft:chest':
            nb['nbt'] = nbtlib.Compound({'id': nbtlib.String('minecraft:chest'), 'Items': nbtlib.List[nbtlib.Compound]([])})
        blocks.append(nb)
    out = nbtlib.File({'size': src['size'], 'palette': nbtlib.List[nbtlib.Compound](pal), 'blocks': nbtlib.List[nbtlib.Compound](blocks),
                       'entities': nbtlib.List[nbtlib.Compound]([]), 'author': nbtlib.String('AlexModGuy (converted)'), 'DataVersion': nbtlib.Int(1343)}, gzipped=True)
    out.save(f'{A}/structures/{f}')

# ---- loot: chests/forlorn_ruins (1.12 format, only items that exist in the port)
pool = [('alexscaves:moth_ball', 15, 1, 3), ('minecraft:book', 20, 1, 3), ('minecraft:bone', 40, 1, 3), ('minecraft:string', 40, 1, 3),
        ('alexscaves:burrowing_arrow', 15, 1, 8), ('alexscaves:peering_coprolith', 6, 1, 2), ('alexscaves:occult_gem', 6, 1, 1), ('alexscaves:guano', 40, 1, 2), ('alexscaves:dark_tatters', 30, 1, 3)]
save(f'{A}/loot_tables/chests/forlorn_ruins.json', {'pools': [{'name': 'main', 'rolls': {'min': 8, 'max': 10}, 'entries': [
    {'type': 'item', 'name': n, 'weight': w, 'functions': [{'function': 'set_count', 'count': {'min': a, 'max': b}}]} for n, w, a, b in pool]}]})

# ---- watcher_perspective post shader (GLSL 120 port; program lives in the minecraft domain so 1.12 can find it)
save(f'{A}/shaders/post/watcher_perspective.json', {'targets': ['swap', 'largeBlur', 'temp'], 'passes': [
    {'name': 'blur', 'intarget': 'minecraft:main', 'outtarget': 'swap', 'uniforms': [{'name': 'BlurDir', 'values': [1.0, 0.0]}, {'name': 'Radius', 'values': [15.0]}]},
    {'name': 'blur', 'intarget': 'swap', 'outtarget': 'largeBlur', 'uniforms': [{'name': 'BlurDir', 'values': [0.0, 1.0]}, {'name': 'Radius', 'values': [15.0]}]},
    {'name': 'alexscaves_watcher_blur', 'intarget': 'minecraft:main', 'outtarget': 'temp', 'auxtargets': [{'name': 'BlurSampler', 'id': 'largeBlur'}]},
    {'name': 'blit', 'intarget': 'temp', 'outtarget': 'minecraft:main', 'uniforms': [{'name': 'ColorModulate', 'values': [1.0, 0.6, 0.4, 1.0]}]}]})
MP = ROOT + '/src/main/resources/assets/minecraft/shaders/program'
save(f'{MP}/alexscaves_watcher_blur.json', {'blend': {'func': 'add', 'srcrgb': 'one', 'dstrgb': 'zero'}, 'vertex': 'alexscaves_watcher_blur', 'fragment': 'alexscaves_watcher_blur',
    'attributes': ['Position'], 'samplers': [{'name': 'DiffuseSampler'}, {'name': 'BlurSampler'}],
    'uniforms': [{'name': 'ProjMat', 'type': 'matrix4x4', 'count': 16, 'values': [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]},
                 {'name': 'InSize', 'type': 'float', 'count': 2, 'values': [1.0, 1.0]}, {'name': 'OutSize', 'type': 'float', 'count': 2, 'values': [1.0, 1.0]},
                 {'name': 'ScreenSize', 'type': 'float', 'count': 2, 'values': [1.0, 1.0]}, {'name': '_FOV', 'type': 'float', 'count': 1, 'values': [70.0]}]})
open(f'{MP}/alexscaves_watcher_blur.vsh', 'w').write("""#version 120
attribute vec4 Position;
uniform mat4 ProjMat;
uniform vec2 OutSize;
varying vec2 texCoord;
void main() {
    vec4 outPos = ProjMat * vec4(Position.xy, 0.0, 1.0);
    gl_Position = vec4(outPos.xy, 0.2, 1.0);
    texCoord = Position.xy / OutSize;
}
""")
open(f'{MP}/alexscaves_watcher_blur.fsh', 'w').write("""#version 120
// Port of Alex's Caves watcher_blur.fsh: sharp centre, blurred edges (radial vignette blur)
uniform sampler2D DiffuseSampler;
uniform sampler2D BlurSampler;
uniform vec2 OutSize;
uniform float _FOV;
varying vec2 texCoord;
void main() {
    vec4 sharp = texture2D(DiffuseSampler, texCoord);
    vec4 blur = texture2D(BlurSampler, texCoord);
    float d = length(vec3(1.0, (2.0 * texCoord - 1.0) * vec2(OutSize.x / OutSize.y, 1.0) * tan(radians(_FOV / 2.0))));
    gl_FragColor = vec4((sharp - blur + blur * d * d).rgb, 1.0);
}
""")
print('post_forlorn done')

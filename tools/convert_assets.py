#!/usr/bin/env python3
"""Copy + convert Alex's Caves 1.20 assets for the 1.12 port (blockstates, models, textures, sounds, lang)."""
import json, os, re, shutil, sys
SRC = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/assets/alexscaves')
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DST = ROOT + '/src/main/resources/assets/alexscaves'
JAVA = ROOT + '/src/main/java/com/pride/alexscaves'

def reg_names(path, pat):
    return re.findall(pat, open(path).read())

blocks = reg_names(JAVA + '/registry/ACBlocks.java', r'reg(?:NoItem)?\("([a-z_0-9]+)"')
paint = re.search(r'paintings\(([^)]*)\)', open(JAVA + '/registry/ACBlocks.java').read()).group(1)
blocks += ['cave_painting_' + n for n in re.findall(r'"([a-z_0-9]+)"', paint)]
items = reg_names(JAVA + '/registry/ACItems.java', r'reg\("([a-z_0-9]+)"')
# phase 2+: blocks/items registered from other classes via ACBlocks.reg(...) / ACItems.reg(...)
for _r, _, _fs in os.walk(JAVA):
    for _f in sorted(_fs):
        if not _f.endswith('.java') or _f in ('ACBlocks.java', 'ACItems.java'): continue
        _t = open(os.path.join(_r, _f)).read()
        blocks += re.findall(r'ACBlocks\.reg(?:NoItem)?\("([a-z_0-9]+)"', _t)
        items += re.findall(r'ACItems\.reg\("([a-z_0-9]+)"', _t)

PARENT_MAP = {'block/orientable_with_bottom': 'alexscaves:block/orientable_with_bottom', 'block/slab': 'block/half_slab', 'block/slab_top': 'block/upper_slab', 'block/cube_column_horizontal': 'block/cube_column',
              'block/template_fence_post': 'block/fence_post', 'block/template_fence_side': 'block/fence_side', 'block/fence_inventory': 'block/fence_inventory',
              'block/template_wall_post': 'block/wall_post', 'block/template_wall_side': 'block/wall_side', 'block/template_wall_side_tall': 'block/wall_side', 'block/template_torch': 'block/torch', 'block/template_torch_wall': 'block/torch_wall', 'block/template_rail_raised_ne': 'block/rail_raised_ne', 'block/template_rail_raised_sw': 'block/rail_raised_sw'}
VANILLA_TEX = {'grass_block_top': 'grass_top', 'grass_block_side': 'grass_side', 'dirt': 'dirt', 'stone': 'stone', 'deepslate': 'stone', 'iron_ore': 'iron_ore',
               'chain': 'iron_bars', 'oak_planks': 'planks_oak', 'jungle_log': 'log_jungle', 'jungle_log_top': 'log_jungle_top', 'sandstone': 'sandstone_normal'}

def fix_ref(ref, is_parent=False):
    ns, path = (ref.split(':', 1) + [None])[:2] if ':' in ref else ('minecraft', ref)
    if path is None: ns, path = 'minecraft', ref
    if ns == 'minecraft':
        if is_parent:
            return PARENT_MAP.get(path, path)
        if path.startswith('block/'):
            n = path[6:]; return 'minecraft:blocks/' + VANILLA_TEX.get(n, n)
        if path.startswith('item/'):
            n = path[5:]; return 'minecraft:items/' + {'bucket': 'bucket_empty'}.get(n, n)
    return ns + ':' + path

# items drawn by a TileEntityItemStackRenderer keep the original builtin/entity model + display transforms
copied_models = set()
KEEP_BUILTIN = {'item/resistor_shield', 'raygun', 'siren_light'}  # TEISR-rendered items keep builtin/entity + display transforms
def copy_model(ref):
    if ':' not in ref or not ref.startswith('alexscaves:'): return
    path = ref.split(':', 1)[1]
    if path in copied_models: return
    copied_models.add(path)
    src = f'{SRC}/models/{path}.json'
    if not os.path.exists(src):
        print('MISSING model', ref); return
    txt = open(src).read()
    try:
        m = json.loads(txt)
    except json.JSONDecodeError:
        m, _ = json.JSONDecoder().raw_decode(txt)
    m.pop('render_type', None); m.pop('loader', None)
    if 'parent' in m:
        par = m['parent']
        if par.startswith('alexscaves:'): copy_model(par)
        m['parent'] = fix_ref(par, True)
        if (m['parent'] == 'builtin/entity' and path not in KEEP_BUILTIN and path.split('/')[-1] not in KEEP_BUILTIN) or 'template_spawn_egg' in m['parent']: m['parent'] = 'item/generated'
    for k, v in list(m.get('textures', {}).items()):
        if isinstance(v, str) and not v.startswith('#'): m['textures'][k] = fix_ref(v)
    for el in m.get('elements', []):
        r = el.get('rotation')
        if r and r.get('angle') not in (-45, -22.5, 0, 22.5, 45):
            r['angle'] = min((-45, -22.5, 0, 22.5, 45), key=lambda a: abs(a - r['angle']))
        for f in el.get('faces', {}).values():
            f.pop('render_type', None)
    m.pop('overrides', None)
    os.makedirs(os.path.dirname(f'{DST}/models/{path}.json'), exist_ok=True)
    json.dump(m, open(f'{DST}/models/{path}.json', 'w'), indent=1)

def sort_key(k):
    if k == '': return 'normal'
    return ','.join(sorted(k.split(',')))

def walk_models(v):
    if isinstance(v, list):
        for x in v: walk_models(x)
    elif isinstance(v, dict) and 'model' in v:
        copy_model(v['model'] if ':' in v['model'] else 'alexscaves:' + v['model'])
        # 1.12 vanilla blockstates resolve models relative to models/block/
        m = v['model']
        if m.startswith('alexscaves:block/'): v['model'] = 'alexscaves:' + m[len('alexscaves:block/'):]
        elif m.startswith('minecraft:block/'): v['model'] = m[len('minecraft:block/'):]

HANDMADE = {}  # filled below: blocks whose 1.12 blockstates come from vanilla 1.12 templates
def _hm(name, vstate, prefix, newprefix, tex, inv):
    HANDMADE[name] = (vstate, prefix, newprefix, tex, inv)
_P = 'alexscaves:block/pewen/pewen_planks'
for _n, _t in (('limestone_wall', 'limestone'), ('smooth_limestone_wall', 'smooth_limestone'), ('galena_wall', 'galena'), ('galena_brick_wall', 'galena_bricks')):
    _hm(_n, 'cobblestone_wall', 'cobblestone_wall', _n, {'wall': 'alexscaves:block/' + _t}, 'block/' + _n + '_inventory')
_hm('pewen_door', 'wooden_door', 'wooden_door', 'pewen_door', {'bottom': 'alexscaves:block/pewen/pewen_door_bottom', 'top': 'alexscaves:block/pewen/pewen_door_top'}, None)
_hm('pewen_trapdoor', 'trapdoor', 'wooden_trapdoor', 'pewen_trapdoor', {'texture': 'alexscaves:block/pewen/pewen_trapdoor'}, 'block/pewen_trapdoor_bottom')
_hm('pewen_button', 'wooden_button', 'wooden_button', 'pewen_button', {'texture': _P}, 'block/pewen_button_inventory')
_hm('pewen_pressure_plate', 'wooden_pressure_plate', 'wooden_pressure_plate', 'pewen_pressure_plate', {'texture': _P}, 'block/pewen_pressure_plate_up')
_hm('pewen_fence_gate', 'fence_gate', 'oak_', 'pewen_', {'texture': _P}, 'block/pewen_fence_gate_closed')
_T = 'alexscaves:block/thornwood/thornwood_planks'
_hm('thornwood_door', 'wooden_door', 'wooden_door', 'thornwood_door', {'bottom': 'alexscaves:block/thornwood/thornwood_door_bottom', 'top': 'alexscaves:block/thornwood/thornwood_door_top'}, None)
_hm('thornwood_trapdoor', 'trapdoor', 'wooden_trapdoor', 'thornwood_trapdoor', {'texture': 'alexscaves:block/thornwood/thornwood_trapdoor'}, 'block/thornwood_trapdoor_bottom')
_hm('thornwood_fence_gate', 'fence_gate', 'oak_', 'thornwood_', {'texture': _T}, 'block/thornwood_fence_gate_closed')
VAN_JAR = os.path.expanduser('~/.gradle/caches/forge_gradle/minecraft_repo/versions/1.12.2/client-extra.jar')
def _handmade(b):
    import zipfile
    vstate, prefix, newprefix, tex, inv = HANDMADE[b]
    z = zipfile.ZipFile(VAN_JAR)
    st = json.loads(z.read(f'assets/minecraft/blockstates/{vstate}.json'))
    names = set()
    def fix(v):
        if isinstance(v, list): [fix(x) for x in v]
        elif isinstance(v, dict) and 'model' in v:
            names.add(v['model']); v['model'] = 'alexscaves:' + v['model'].replace(prefix, newprefix)
    for v in st.get('variants', {}).values(): fix(v)
    for p in st.get('multipart', []): fix(p['apply'])
    if inv: names.add(inv.split('/')[1].replace(newprefix, prefix))
    for m in names:
        mj = json.loads(z.read(f'assets/minecraft/models/block/{m}.json'))
        mj['textures'] = {k: tex.get(k, v) for k, v in mj.get('textures', {}).items()}
        json.dump(mj, open(f'{DST}/models/block/{m.replace(prefix, newprefix)}.json', 'w'), indent=1)
    json.dump(st, open(f'{DST}/blockstates/{b}.json', 'w'), indent=1)
    if inv: json.dump({'parent': 'alexscaves:' + inv}, open(f'{DST}/models/item/{b}.json', 'w'))

SIMPLE = {'pewen_sign': _P, 'pewen_wall_sign': _P}  # TESR-rendered: particle-only model, state mapper ignores the properties

MANUAL = ROOT + '/tools/manual_blockstates'
for b in blocks:
    if b in HANDMADE: _handmade(b); continue
    if b in SIMPLE:
        json.dump({'variants': {'normal': {'model': 'alexscaves:' + b}}}, open(f'{DST}/blockstates/{b}.json', 'w'))
        json.dump({'textures': {'particle': SIMPLE[b]}}, open(f'{DST}/models/block/{b}.json', 'w'))
        continue
    src = f'{SRC}/blockstates/{b}.json'
    if os.path.exists(f'{MANUAL}/{b}.json'):  # hand-written 1.12 blockstate (e.g. torch facings, invisible blocks)
        d = json.load(open(f'{MANUAL}/{b}.json'))
        for _v in d.get('variants', {}).values(): walk_models(_v)
        os.makedirs(f'{DST}/blockstates', exist_ok=True)
        json.dump(d, open(f'{DST}/blockstates/{b}.json', 'w'), indent=1)
        if os.path.exists(f'{SRC}/models/item/{b}.json'): copy_model('alexscaves:item/' + b)
        continue
    if not os.path.exists(src): print('MISSING blockstate', b); continue
    d = json.load(open(src))
    if 'variants' in d:
        nv = {}
        for k, v in d['variants'].items():
            k2 = sort_key(k)
            # drop waterlogged variants (no waterlogging in 1.12)
            if 'waterlogged=true' in k2: continue
            k2 = ','.join(x for x in k2.split(',') if not x.startswith('waterlogged='))
            nv[k2 if k2 else 'normal'] = v
            walk_models(v)
        d['variants'] = nv
        if b == 'potted_flytrap': d['variants'] = {'normal': nv['open=false']}
    else:
        for part in d['multipart']:
            walk_models(part['apply'])
            w = part.get('when')
            if w:
                for c in (w.get('OR') or [w]): c.pop('waterlogged', None)
    os.makedirs(f'{DST}/blockstates', exist_ok=True)
    json.dump(d, open(f'{DST}/blockstates/{b}.json', 'w'), indent=1)
    if b + '' not in ('archaic_vine_plant',):
        im = f'{SRC}/models/item/{b}.json'
        if os.path.exists(im): copy_model('alexscaves:item/' + b)
        else:
            os.makedirs(f'{DST}/models/item', exist_ok=True)
            json.dump({'parent': 'alexscaves:block/' + b}, open(f'{DST}/models/item/{b}.json', 'w'))
            copy_model('alexscaves:block/' + b)

for i in items:
    if i in ('cave_map',):  # builtin-entity in 1.20 (map ISTER); 1.12 shows the item sprite
        json.dump({'parent': 'item/generated', 'textures': {'layer0': 'alexscaves:item/' + i}}, open(f'{DST}/models/item/{i}.json', 'w')); continue
    name = {'limestone_spear': 'limestone_spear_inventory', 'primitive_club': 'primitive_club_inventory', 'sea_staff': 'sea_staff_inventory', 'ortholance': 'ortholance_inventory'}.get(i, i)
    if os.path.exists(f'{SRC}/models/item/{name}.json'):
        copy_model('alexscaves:item/' + name)
        if name != i: shutil.copy(f'{DST}/models/item/{name}.json', f'{DST}/models/item/{i}.json')
    elif os.path.exists(f'{SRC}/textures/item/{i}.png'):
        json.dump({'parent': 'item/generated', 'textures': {'layer0': 'alexscaves:item/' + i}}, open(f'{DST}/models/item/{i}.json', 'w'))
    else: print('MISSING item model', i)

# textures: copy everything needed (block, item, entity, particle, armor, misc) - all of it (6 MB)
for sub in ['block', 'item', 'entity', 'particle', 'armor', 'mob_effect', 'gui']:
    s = f'{SRC}/textures/{sub}'
    if os.path.isdir(s): shutil.copytree(s, f'{DST}/textures/{sub}', dirs_exist_ok=True)
# cave book texts + spelunkery table word lists
for sub in ['books', 'minigame']:
    shutil.copytree(f'{SRC}/{sub}', f'{DST}/{sub}', dirs_exist_ok=True)
# 1.12 animated textures: .mcmeta frametime/interpolate are compatible

# sounds: only the events the port uses
_src = '\n'.join(open(os.path.join(r, f)).read() for r, _, fs in os.walk(JAVA) for f in fs if f.endswith('.java') and f != 'ACSoundList.java')
names = sorted(set(re.findall(r'"([a-z_0-9]+)"', _src)) & set(json.load(open(f'{SRC}/sounds.json')).keys()))
# block sound groups built by concatenation (name + "_break" ...)
_sj = json.load(open(f'{SRC}/sounds.json')).keys()
_lits = set(re.findall(r'"([a-z_0-9]+)"', _src))
names = sorted(set(names) | {k for k in _sj for suf in ('_break', '_step', '_place', '_breaking', '_hit', '_fall') if k.endswith(suf) and k[:-len(suf)] in _lits})
extra = []
for b in ['magnetic_caves', 'primordial_caves', 'toxic_caves', 'abyssal_chasm', 'forlorn_hollows', 'candy_cavity']:
    extra += [b + '_music', b + '_ambience', b + '_ambience_additions', b + '_ambience_mood']
names = sorted(set(names + extra + ['luxtructosaurus_boss_music']) | set(_sj))  # all events: names built by concatenation (deep_one + "_idle") were missed
sj = json.load(open(f'{SRC}/sounds.json'))
out = {}
for n in names:
    if n not in sj: print('MISSING sound', n); continue
    ev = dict(sj[n]); out[n] = ev
    for s in ev['sounds']:
        nm = s if isinstance(s, str) else s['name']
        if isinstance(s, dict) and s.get('type') == 'event': continue
        rel = nm.split(':', 1)[1]
        src = f'{SRC}/sounds/{rel}.ogg'
        if not os.path.exists(src) and 'breathe' in rel:
            rel = rel.replace('breathe', 'breath'); src = f'{SRC}/sounds/{rel}.ogg'
            if isinstance(s, dict): s['name'] = 'alexscaves:' + rel
        if os.path.exists(src):
            os.makedirs(os.path.dirname(f'{DST}/sounds/{rel}.ogg'), exist_ok=True)
            shutil.copy(src, f'{DST}/sounds/{rel}.ogg')
        else: print('MISSING ogg', rel)
_t = json.dumps(out, indent=1).replace('luxtructosaurus_breathe_', 'luxtructosaurus_breath_')
open(f'{DST}/sounds.json', 'w').write(_t)
with open(JAVA + '/registry/ACSoundList.java', 'w') as f:
    f.write('package com.pride.alexscaves.registry;\n\n/** Generated by tools/convert_assets.py */\nfinal class ACSoundList {\n    static final String[] NAMES = {\n')
    f.write(',\n'.join('        "%s"' % n for n in out) + '\n    };\n    private ACSoundList() {}\n}\n')

# lang
lj = json.load(open(f'{SRC}/lang/en_us.json'))
lines = []
for k, v in lj.items():
    v = v.replace('\n', '\\n')
    m = re.match(r'(block|item|entity|effect)\.alexscaves\.([a-z_0-9]+)$', k)
    if m:
        t, n = m.groups()
        if t == 'block': lines.append(f'tile.alexscaves.{n}.name={v}')
        elif t == 'item': lines.append(f'item.alexscaves.{n}.name={v}')
        elif t == 'entity': lines.append(f'entity.alexscaves.{n}.name={v}')
        else: lines.append(f'effect.alexscaves.{n}={v}')
    else:
        lines.append(f'{k}={v}')
_have = set(l.split('=', 1)[0] for l in lines)
for _i in items:  # block items of 1.20 that are plain items here (door, sign...)
    if f'item.alexscaves.{_i}.name' not in _have and f'tile.alexscaves.{_i}.name' in _have:
        lines.append(f'item.alexscaves.{_i}.name=' + lj['block.alexscaves.' + _i])
lines += ['itemGroup.alexscaves=Alex\'s Caves', 'key.categories.alexscaves=Alex\'s Caves', 'key.alexscaves.special_ability=Mount ability (roar)', 'entity.alexscaves.atlatitan.stomp_ready=Stomp ready! Press the mount ability key (R)']
os.makedirs(f'{DST}/models/block', exist_ok=True)
json.dump({'parent': 'block/cube', 'textures': {'particle': '#front', 'down': '#bottom', 'up': '#top', 'north': '#front', 'south': '#side', 'east': '#side', 'west': '#side'}}, open(f'{DST}/models/block/orientable_with_bottom.json', 'w'), indent=1)
os.makedirs(f'{DST}/lang', exist_ok=True)
open(f'{DST}/lang/en_us.lang', 'w').write('\n'.join(lines) + '\n')
print('blocks', len(blocks), 'items', len(items), 'models', len(copied_models), 'sounds', len(out))

# ---------------- recipes (crafting) -> 1.12 json recipes in assets/alexscaves/recipes
RD = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/data/alexscaves/recipes')
ours = set(blocks + items)
TAGS = {'forge:ingots/iron': {'type': 'forge:ore_dict', 'ore': 'ingotIron'}, 'forge:gravel': {'type': 'forge:ore_dict', 'ore': 'gravel'},
        'forge:gems/diamond': {'type': 'forge:ore_dict', 'ore': 'gemDiamond'}, 'forge:nuggets/gold': {'type': 'forge:ore_dict', 'ore': 'nuggetGold'}, 'forge:rods/wooden': {'type': 'forge:ore_dict', 'ore': 'stickWood'},
        'forge:raw_materials/iron': {'type': 'forge:ore_dict', 'ore': 'oreIron'}, 'alexscaves:ferns': {'item': 'alexscaves:curly_fern'},
        'alexscaves:pewen_logs': {'item': 'alexscaves:pewen_log'},
        'forge:glass/colorless': {'type': 'forge:ore_dict', 'ore': 'blockGlassColorless'}, 'forge:storage_blocks/redstone': {'type': 'forge:ore_dict', 'ore': 'blockRedstone'}, 'forge:ingots/iron': {'type': 'forge:ore_dict', 'ore': 'ingotIron'}}
VAN = {'minecraft:magma_block': 'minecraft:magma', 'minecraft:chain': 'minecraft:iron_bars'}
# 1.13+ item ids: map to 1.12 item + data, or None = drop the recipe
VAN_DATA = {'minecraft:bone_meal': ('minecraft:dye', 15), 'minecraft:skeleton_skull': ('minecraft:skull', 0), 'minecraft:wither_skeleton_skull': ('minecraft:skull', 1)}
VAN_NONE = {'minecraft:smoker', 'minecraft:dried_kelp', 'minecraft:blue_ice'}
def ing(x):
    if isinstance(x, list): return [ing(i) for i in x]
    if 'tag' in x: return TAGS.get(x['tag'])
    if x['item'] in VAN_NONE: return None
    if x['item'] in VAN_DATA: return {'item': VAN_DATA[x['item']][0], 'data': VAN_DATA[x['item']][1]}
    it = VAN.get(x['item'], x['item'])
    if it.startswith('alexscaves:') and it.split(':')[1] not in ours: return None
    return {'item': it}
os.makedirs(f'{DST}/recipes', exist_ok=True)
n = 0
for f in sorted(os.listdir(RD)):
    if not f.endswith('.json'): continue
    d = json.load(open(os.path.join(RD, f)))
    r = d.get('result'); rid = r if isinstance(r, str) else (r or {}).get('item', '')
    if rid.replace('alexscaves:', '') not in ours or d['type'] not in ('minecraft:crafting_shaped', 'minecraft:crafting_shapeless'): continue
    out = {'type': d['type'], 'result': {'item': rid, 'count': r.get('count', 1) if isinstance(r, dict) else 1}}
    ok = True
    if d['type'].endswith('shaped'):
        out['pattern'] = d['pattern']; out['key'] = {}
        for k, v in d['key'].items():
            out['key'][k] = ing(v); ok &= out['key'][k] is not None and (not isinstance(out['key'][k], list) or all(out['key'][k]))
    else:
        out['ingredients'] = [ing(v) for v in d['ingredients']]; ok &= all(out['ingredients'])
    if ok:
        json.dump(out, open(f'{DST}/recipes/{f}', 'w'), indent=1); n += 1
print('recipes', n)

# ---------------- per-biome post steps (tools/post_*.py: blockstate fixes, structures, loot, shaders)
import glob as _glob, runpy as _runpy
for _p in sorted(_glob.glob(os.path.join(ROOT, 'tools', 'post_*.py'))):
    _runpy.run_path(_p, run_name='__main__')

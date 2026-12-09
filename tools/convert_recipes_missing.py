#!/usr/bin/env python3
"""Adds the upstream crafting recipes convert_assets.py dropped (unmapped tags / 1.13 item ids). Only writes files that don't exist yet.
Usage: tools/convert_recipes_missing.py <registry dump: lines 'item <id>'> """
import json, os, re, sys
UP = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/data')
RD = f'{UP}/alexscaves/recipes'
DST = os.path.join(os.path.dirname(__file__), '../src/main/resources/assets/alexscaves/recipes')
ours = {l.split()[1] for l in open(sys.argv[1]) if l.startswith('item ')}
DYES = ['white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black']
def camel(s): return ''.join(w.capitalize() for w in s.split('_'))
ORE = {'forge:ingots/iron': 'ingotIron', 'forge:nuggets/iron': 'nuggetIron', 'forge:storage_blocks/gold': 'blockGold',
       'forge:storage_blocks/iron': 'blockIron', 'forge:storage_blocks/redstone': 'blockRedstone', 'forge:gravel': 'gravel',
       'forge:gems/diamond': 'gemDiamond', 'forge:nuggets/gold': 'nuggetGold', 'forge:rods/wooden': 'stickWood',
       'forge:raw_materials/iron': 'oreIron', 'forge:glass/colorless': 'blockGlassColorless'}
ORE.update({f'forge:dyes/{d}': 'dye' + camel(d) for d in DYES})
# 1.13+ vanilla ids -> 1.12 (item, data); approximations noted
VAN = {'minecraft:bone_meal': ('minecraft:dye', 15), 'minecraft:lime_dye': ('minecraft:dye', 10), 'minecraft:red_dye': ('minecraft:dye', 1),
       'minecraft:black_wool': ('minecraft:wool', 15), 'minecraft:magma_block': ('minecraft:magma', 0), 'minecraft:chain': ('minecraft:iron_bars', 0),
       'minecraft:skeleton_skull': ('minecraft:skull', 0), 'minecraft:wither_skeleton_skull': ('minecraft:skull', 1),
       'minecraft:smoker': ('minecraft:furnace', 0), 'minecraft:blast_furnace': ('minecraft:furnace', 0),   # no smoker/blast furnace in 1.12
       'minecraft:blue_ice': ('minecraft:packed_ice', 0), 'minecraft:dried_kelp': ('minecraft:waterlily', 0)}  # no blue ice / kelp in 1.12
SPECIAL = {'forge:barrels/wooden': [{'item': 'minecraft:chest'}],  # no barrel in 1.12
           'forge:concrete': [{'item': 'minecraft:concrete', 'data': 32767}]}
def tag_items(t):
    ns, path = t.split(':')
    f = f'{UP}/{ns}/tags/items/{path}.json'
    if not os.path.exists(f): return None
    out = []
    for v in json.load(open(f))['values']:
        v = v if isinstance(v, str) else v['id']
        if v.startswith('#'):
            sub = tag_items(v[1:]);
            if sub: out += sub
        else:
            r = item(v)
            if r: out.append(r)
    return out or None
NOT112 = {'minecraft:sweet_berries', 'minecraft:glow_berries'}  # 1.14+ only
def item(i):
    if i in NOT112: return None
    if i in VAN: it, d = VAN[i]; return {'item': it, 'data': d} if d else {'item': it}
    if i.startswith('alexscaves:'): return {'item': i} if i.split(':')[1] in ours else None
    return {'item': i}
def ing(x):
    if isinstance(x, list):
        r = [] ;
        for i in x:
            v = ing(i)
            if v is None: continue
            r += v if isinstance(v, list) else [v]
        return r or None
    if 'tag' in x:
        t = x['tag']
        if t in ORE: return {'type': 'forge:ore_dict', 'ore': ORE[t]}
        if t in SPECIAL: return SPECIAL[t]
        return tag_items(t)
    return item(x['item'])
n = 0
for f in sorted(os.listdir(RD)):
    if not f.endswith('.json') or os.path.exists(f'{DST}/{f}'): continue
    d = json.load(open(f'{RD}/{f}'))
    if d['type'] not in ('minecraft:crafting_shaped', 'minecraft:crafting_shapeless'): print('skip type', f, d['type']); continue
    r = d['result']; rid = r if isinstance(r, str) else r['item']
    res = item(rid)
    if not res: print('skip result', f, rid); continue
    out = {'type': d['type'], 'result': dict(res, count=r.get('count', 1) if isinstance(r, dict) else 1)}
    if d['type'].endswith('shaped'):
        out['pattern'] = d['pattern']; out['key'] = {k: ing(v) for k, v in d['key'].items()}; bad = [k for k, v in out['key'].items() if not v]
    else:
        out['ingredients'] = [ing(v) for v in d['ingredients']]; bad = [i for i, v in enumerate(out['ingredients']) if not v]
    if bad: print('skip ingredient', f, bad, json.dumps(d)[:200]); continue
    json.dump(out, open(f'{DST}/{f}', 'w'), indent=1); n += 1
print('added', n)

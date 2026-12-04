#!/usr/bin/env python3
"""Convert Alex's Caves 1.20 structure templates (+ their chest loot tables) to 1.12 Template NBT / loot json.
Usage: convert_structures.py <glob> [<loot_table_name> ...]   e.g. 'toxic_ruins_*' chests/toxic_ruins
Unknown vanilla 1.20 blocks are mapped to the closest 1.12 block; unregistered alexscaves blocks via ALEX_MAP."""
import glob, json, os, re, sys
import nbtlib
from nbtlib import Compound, List, String, Int
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REF = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/data/alexscaves')
DST = ROOT + '/src/main/resources/assets/alexscaves'
COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple', 'blue', 'brown', 'green', 'red', 'black']

def vmap(name, props):
    n = name.split(':', 1)[1]
    p = dict(props)
    for c in COLORS:
        if n == c + '_concrete': return 'minecraft:concrete', {'color': c.replace('light_gray', 'silver')}
        if n == c + '_terracotta': return 'minecraft:stained_hardened_clay', {'color': c.replace('light_gray', 'silver')}
        if n == c + '_stained_glass': return 'minecraft:stained_glass', {'color': c.replace('light_gray', 'silver')}
        if n == c + '_bed': return 'minecraft:bed', {k: p[k] for k in ('part', 'facing', 'occupied') if k in p}
        if n == c + '_wool': return 'minecraft:wool', {'color': c.replace('light_gray', 'silver')}
    if 'copper' in n:
        col = 'cyan' if 'oxidized' in n else 'green' if 'weathered' in n else 'orange' if 'exposed' not in n else 'brown'
        if n.endswith('_stairs'): return 'minecraft:stone_brick_stairs', {k: p[k] for k in ('facing', 'half', 'shape') if k in p}
        if n.endswith('_slab'): return 'minecraft:stone_slab', {'half': 'top' if p.get('type') == 'top' else 'bottom', 'variant': 'stone_brick'}
        return 'minecraft:stained_hardened_clay', {'color': col}
    simple = {'stone_bricks': ('minecraft:stonebrick', {'variant': 'stonebrick'}), 'cracked_stone_bricks': ('minecraft:stonebrick', {'variant': 'cracked_stonebrick'}),
              'mossy_stone_bricks': ('minecraft:stonebrick', {'variant': 'mossy_stonebrick'}), 'smooth_stone': ('minecraft:double_stone_slab', {'variant': 'stone', 'seamless': 'true'}),
              'tuff': ('alexscaves:radrock', {}), 'mud': ('minecraft:dirt', {'variant': 'coarse_dirt'}), 'packed_mud': ('minecraft:dirt', {'variant': 'coarse_dirt'}),
              'smithing_table': ('minecraft:crafting_table', {}), 'blast_furnace': ('minecraft:furnace', {'facing': p.get('facing', 'north')}),
              'lantern': ('minecraft:glowstone', {}), 'chain': ('minecraft:iron_bars', {}), 'cave_air': ('minecraft:air', {}),
              'deepslate': ('minecraft:stone', {}), 'cobbled_deepslate': ('minecraft:cobblestone', {}), 'dirt_path': ('minecraft:grass_path', {}),
              'oak_planks': ('minecraft:planks', {'variant': 'oak'}), 'spruce_planks': ('minecraft:planks', {'variant': 'spruce'}), 'dark_oak_planks': ('minecraft:planks', {'variant': 'dark_oak'}),
              'calcite': ('minecraft:stone', {'variant': 'diorite'}), 'polished_andesite': ('minecraft:stone', {'variant': 'smooth_andesite'})}
    if n in simple: return simple[n]
    if n == 'stone_brick_slab':
        if p.get('type') == 'double': return 'minecraft:double_stone_slab', {'variant': 'stone_brick'}
        return 'minecraft:stone_slab', {'half': p.get('type', 'bottom'), 'variant': 'stone_brick'}
    if n.endswith('_stairs'): return name, {k: p[k] for k in ('facing', 'half', 'shape') if k in p}
    if n == 'iron_door': return name, {k: p[k] for k in ('facing', 'half', 'hinge', 'open', 'powered') if k in p}
    if n == 'structure_block': return name, {'mode': 'data'}
    return name, {k: v for k, v in p.items() if k != 'waterlogged'}

ALEX_MAP = {'rusty_rebar': ('minecraft:iron_bars', {}), 'metal_rebar': ('minecraft:iron_bars', {}),
            'rusty_scaffolding': ('alexscaves:rusty_scrap_metal_plate', {}), 'metal_scaffolding': ('alexscaves:scrap_metal_plate', {})}

def amap(name, props):
    n = name.split(':', 1)[1]
    if n in ALEX_MAP: return ALEX_MAP[n]
    p = {k: v for k, v in props.items() if k not in ('waterlogged', 'liquid_logged', 'smoke_type', 'spawning_particles')}
    if n.endswith('_slab'): return name, {'type': p.get('type', 'bottom')}
    return name, p

def convert(path):
    r = nbtlib.load(path)
    pal = List[Compound]()
    for e in r['palette']:
        name = str(e['Name']); props = {k: str(v) for k, v in e.get('Properties', {}).items()}
        nn, pp = vmap(name, props) if name.startswith('minecraft:') else amap(name, props)
        c = Compound({'Name': String(nn)})
        if pp: c['Properties'] = Compound({k: String(v) for k, v in pp.items()})
        pal.append(c)
    blocks = List[Compound]()
    for b in r['blocks']:
        c = Compound({'pos': b['pos'], 'state': b['state']})
        if 'nbt' in b and str(b['nbt'].get('id', '')) == 'minecraft:structure_block':
            c['nbt'] = Compound({'id': String('minecraft:structure_block'), 'mode': String('DATA'), 'metadata': String(str(b['nbt'].get('metadata', ''))), 'name': String(''),
                                 'posX': Int(0), 'posY': Int(1), 'posZ': Int(0), 'sizeX': Int(0), 'sizeY': Int(0), 'sizeZ': Int(0)})
        blocks.append(c)
    out = nbtlib.File(Compound({'DataVersion': Int(1343), 'author': String('AlexModGuy'), 'size': r['size'], 'palette': pal, 'blocks': blocks, 'entities': List[Compound]()}), root_name='')
    os.makedirs(DST + '/structures', exist_ok=True)
    out.save(DST + '/structures/' + os.path.basename(path), gzipped=True)

def fix_loot(o):
    if isinstance(o, dict):
        o = {k: fix_loot(v) for k, v in o.items()}
        for k in ('type', 'function', 'condition'):
            if isinstance(o.get(k), str) and o[k].startswith('minecraft:'): o[k] = o[k][10:]
        return o
    if isinstance(o, list): return [fix_loot(x) for x in o]
    return o

if __name__ == '__main__':
    for f in sorted(glob.glob(REF + '/structures/' + sys.argv[1] + '.nbt')): convert(f); print('structure', os.path.basename(f))
    for lt in sys.argv[2:]:
        d = fix_loot(json.load(open(REF + '/loot_tables/' + lt + '.json')))
        for pool in d.get('pools', []):
            pool.setdefault('name', 'main')
            pool['entries'] = [e for e in pool['entries'] if e.get('type') != 'item' or not e['name'].startswith('alexscaves:') or os.path.exists(DST + '/models/item/' + e['name'][11:] + '.json')]
            for e in pool['entries']:
                e['functions'] = [fn for fn in e.get('functions', []) if fn.get('function') != 'set_nbt']
                if not e['functions']: e.pop('functions')
        os.makedirs(DST + '/loot_tables/' + os.path.dirname(lt), exist_ok=True)
        json.dump(d, open(DST + '/loot_tables/' + lt + '.json', 'w'), indent=1); print('loot', lt)

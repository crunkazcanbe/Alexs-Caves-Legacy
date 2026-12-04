#!/usr/bin/env python3
"""Convert Alex's Caves 1.20 structure .nbt templates (Candy Cavity) to a small 1.12-readable format.
Output: assets/alexscaves/structures/<name>.nbt (gzip) = {size:[x,y,z], palette:[{Name,Properties}], blocks:[{pos:[x,y,z], state:i, marker?:str}]}
Vanilla 1.13+ block names are mapped to 1.12 equivalents; structure_block data markers keep their metadata string."""
import os, sys, glob, nbtlib
from nbtlib import tag
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/data/alexscaves/structures')
DST = ROOT + '/src/main/resources/assets/alexscaves/structures'
NAMES = ['gingerbread_house_%d' % i for i in range(10)] + ['gingerbread_town_center', 'licowitch_tower', 'soda_bottle', 'soda_bottle_side',
         'chocolate_bar_0', 'chocolate_bar_1'] + ['big_lollipop_top_%d' % i for i in range(5)] + ['small_lollipop_top_%d' % i for i in range(4)]

def keep(props, *names):
    return {k: v for k, v in props.items() if k in names}

def vanilla(name, p):
    n = name.split(':', 1)[1]
    simple = {'air': 'air', 'cave_air': 'air', 'bricks': 'brick_block', 'coal_block': 'coal_block', 'brewing_stand': 'brewing_stand',
              'decorated_pot': 'flower_pot', 'potted_brown_mushroom': 'flower_pot', 'potted_red_mushroom': 'flower_pot', 'lectern': 'bookshelf',
              'magenta_candle': 'torch', 'campfire': 'magma', 'structure_block': 'air'}
    if n in simple: return 'minecraft:' + simple[n], {}
    if n == 'chain': return 'minecraft:iron_bars', {}
    if n == 'lantern': return 'minecraft:end_rod', {'facing': 'down' if p.get('hanging') == 'true' else 'up'}
    if n in ('barrel', 'chest'):
        f = p.get('facing', 'north')
        return 'minecraft:chest', {'facing': f if f in ('north', 'south', 'east', 'west') else 'north'}
    if n == 'smoker': return 'minecraft:furnace', keep(p, 'facing')
    if n.endswith('_carpet'): return 'minecraft:carpet', {'color': n[:-7]}
    if n.endswith('_concrete'): return 'minecraft:concrete', {'color': n[:-9]}
    if n == 'oak_fence': return 'minecraft:fence', {}
    if n == 'oak_log': return 'minecraft:log', {'variant': 'oak', 'axis': p.get('axis', 'y')}
    if n == 'spruce_planks': return 'minecraft:planks', {'variant': 'spruce'}
    if n == 'spruce_slab':
        if p.get('type') == 'double': return 'minecraft:double_wooden_slab', {'variant': 'spruce'}
        return 'minecraft:wooden_slab', {'variant': 'spruce', 'half': p.get('type', 'bottom')}
    if n in ('spruce_stairs', 'brick_stairs'): return 'minecraft:' + n, keep(p, 'facing', 'half', 'shape')
    if n == 'spruce_trapdoor': return 'minecraft:trapdoor', keep(p, 'facing', 'half', 'open')
    if n == 'ladder': return 'minecraft:ladder', keep(p, 'facing')
    if n == 'cake': return 'minecraft:cake', keep(p, 'bites')
    if n == 'skeleton_skull': return 'minecraft:skull', {'facing': 'up'}
    if n == 'water_cauldron': return 'minecraft:cauldron', {'level': '3'}
    print('  unmapped vanilla', name); return 'minecraft:air', {}

os.makedirs(DST, exist_ok=True)
for name in NAMES:
    n = nbtlib.load(f'{SRC}/{name}.nbt')
    pal = n.get('palette') or n['palettes'][0]
    newpal = []
    for e in pal:
        nm = str(e['Name']); props = {k: str(v) for k, v in e.get('Properties', {}).items()}
        props.pop('waterlogged', None)
        if nm.startswith('minecraft:'): nm, props = vanilla(nm, props)
        newpal.append(tag.Compound({'Name': tag.String(nm), 'Properties': tag.Compound({k: tag.String(v) for k, v in props.items()})}))
    blocks = []
    for b in n['blocks']:
        c = {'pos': tag.List[tag.Int]([tag.Int(int(v)) for v in b['pos']]), 'state': tag.Int(int(b['state']))}
        if 'nbt' in b and str(b['nbt'].get('id', '')) == 'minecraft:structure_block':
            c['marker'] = tag.String(str(b['nbt'].get('metadata', '')))
        blocks.append(tag.Compound(c))
    out = nbtlib.File({'size': tag.List[tag.Int]([tag.Int(int(v)) for v in n['size']]), 'palette': tag.List[tag.Compound](newpal), 'blocks': tag.List[tag.Compound](blocks)}, gzipped=True)
    out.save(f'{DST}/{name}.nbt')
print('converted', len(NAMES))

#!/usr/bin/env python3
"""Convert Alex's Caves 1.20 structure .nbt files (caveman houses, underground cabins) and their chest loot tables to
1.12: structures become JSON {size, palette:[1.12 state strings], blocks:[[x,y,z,i],...], loot:[[x,y,z],...]} that
ACStructures places at runtime; loot tables get 1.12 entry types / count ranges and drop items 1.12 does not have."""
import glob, json, os, re, zipfile
import nbtlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REF = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/data/alexscaves')
DST = ROOT + '/src/main/resources/assets/alexscaves'
VAN_JAR = os.path.expanduser('~/.gradle/caches/forge_gradle/minecraft_repo/versions/1.12.2/client-extra.jar')

# 1.20 vanilla block -> 1.12 block (+ fixed props). Properties kept unless listed in DROP.
VANILLA = {
    'oak_planks': 'planks[variant=oak]', 'oak_log': 'log[variant=oak]', 'stripped_oak_log': 'log[variant=oak]', 'jungle_log': 'log[variant=jungle]',
    'oak_slab': 'wooden_slab[variant=oak]', 'oak_fence': 'fence', 'oak_trapdoor': 'trapdoor', 'cobweb': 'web', 'grass_block': 'grass',
    'smooth_stone': 'stone', 'sandstone_slab': 'stone_slab[variant=sand]', 'cobblestone_stairs': 'stone_stairs', 'mossy_cobblestone_stairs': 'stone_stairs',
    'black_bed': 'bed', 'brown_bed': 'bed', 'gray_bed': 'bed', 'barrel': 'chest', 'blast_furnace': 'furnace', 'campfire': 'torch[facing=up]',
    'candle': 'air', 'amethyst_cluster': 'air', 'large_amethyst_bud': 'air', 'medium_amethyst_bud': 'air', 'chain': 'iron_bars',
    'chiseled_bookshelf': 'bookshelf', 'composter': 'cauldron', 'grindstone': 'air', 'hanging_roots': 'air', 'lantern': 'glowstone',
    'moss_carpet': 'carpet[color=green]', 'packed_mud': 'hardened_clay', 'skeleton_skull': 'skull[facing=up]', 'stonecutter': 'air',
    'powered_rail': 'golden_rail', 'structure_block': 'air',
}
# properties 1.12 does not have (or computes itself)
DROP = {'waterlogged', 'lit', 'signal_fire', 'occupied', 'snowy', 'candles', 'hanging', 'unstable', 'face', 'rotation', 'level',
        'north', 'south', 'east', 'west', 'up', 'age', 'powered', 'open_' }


def state(p):
    name = str(p['Name'])
    props = {k: str(v) for k, v in p.get('Properties', {}).items()}
    ns, path = name.split(':')
    if ns == 'minecraft' and path in VANILLA:
        m = re.match(r'([a-z_]+)(?:\[(.*)\])?', VANILLA[path])
        path = m.group(1)
        if m.group(2):
            for kv in m.group(2).split(','): k, v = kv.split('='); props[k] = v
        if path in ('chest', 'furnace') and props.get('facing') in ('up', 'down'): props['facing'] = 'north'
        if path in ('wooden_slab', 'stone_slab') and 'type' in props: props['half'] = props.pop('type')
        if path == 'stone_button': props.pop('face', None)
    if path == 'chest': props.pop('type', None); props.pop('open', None)
    keep = {k: v for k, v in props.items() if k not in DROP}
    if path == 'air': return 'minecraft:air'
    return f'{ns}:{path}' + ('[' + ','.join(f'{k}={v}' for k, v in sorted(keep.items())) + ']' if keep else '')


def convert_structure(f, out):
    n = nbtlib.load(f)
    pal = [state(p) for p in n['palette']]
    blocks, loot = [], []
    markers = set()
    for b in n['blocks']:
        x, y, z = (int(v) for v in b['pos'])
        nm = str(n['palette'][int(b['state'])]['Name'])
        if nm == 'minecraft:structure_block' and 'nbt' in b and str(b['nbt'].get('metadata', '')) == 'loot_chest':
            markers.add((x, y - 1, z))
    for b in n['blocks']:
        x, y, z = (int(v) for v in b['pos'])
        i = int(b['state'])
        if pal[i] == 'minecraft:air' and str(n['palette'][i]['Name']) != 'minecraft:air':
            i = pal.index('minecraft:air') if 'minecraft:air' in pal else i
        blocks.append([x, y, z, i])
        if pal[i].startswith('minecraft:chest') and ((x, y, z) in markers or str(n['palette'][int(b['state'])]['Name']) == 'minecraft:barrel'):
            loot.append([x, y, z])
    json.dump({'size': [int(v) for v in n['size']], 'palette': pal, 'blocks': blocks, 'loot': loot}, open(out, 'w'), separators=(',', ':'))
    return len(blocks), len(loot)


def our_names():
    java = ROOT + '/src/main/java'
    names = set()
    for r, _, fs in os.walk(java):
        for fn in fs:
            if fn.endswith('.java'):
                names |= set(re.findall(r'reg(?:NoItem)?\("([a-z_0-9]+)"', open(os.path.join(r, fn)).read()))
    return names


ITEM_MAP = {'minecraft:charcoal': ('minecraft:coal', 1), 'minecraft:raw_iron': ('minecraft:iron_ore', 0)}


def convert_loot(src, out, ours, vanilla):
    d = json.load(open(src))
    for pi, pool in enumerate(d.get('pools', [])):
        pool.setdefault('name', 'pool%d' % pi)
        pool.pop('bonus_rolls', None)
        keep = []
        for e in pool.get('entries', []):
            t = e.get('type', '').replace('minecraft:', '')
            e['type'] = t
            if t == 'item':
                name = e['name']
                if name in ITEM_MAP:
                    e['name'], meta = ITEM_MAP[name]
                    if meta: e.setdefault('functions', []).append({'function': 'set_data', 'data': meta})
                ns, path = e['name'].split(':')
                if (ns == 'alexscaves' and path not in ours) or (ns == 'minecraft' and path not in vanilla): continue
            fns = []
            for fn in e.get('functions', []):
                fname = fn['function'].replace('minecraft:', '')
                if fname not in ('set_count', 'set_nbt', 'set_data', 'enchant_with_levels', 'enchant_randomly', 'set_damage'): continue
                fn['function'] = fname
                c = fn.get('count')
                if isinstance(c, dict) and 'type' in c:
                    if 'binomial' in c['type']: fn['count'] = {'min': 0, 'max': c.get('n', 1)}
                    else: c.pop('type')
                lv = fn.get('levels')
                if isinstance(lv, dict): lv.pop('type', None)
                fns.append(fn)
            if fns: e['functions'] = fns
            else: e.pop('functions', None)
            e.pop('conditions', None)
            keep.append(e)
        pool['entries'] = keep
        r = pool.get('rolls')
        if isinstance(r, dict): r.pop('type', None)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    json.dump(d, open(out, 'w'), indent=1)


if __name__ == '__main__':
    os.makedirs(DST + '/structures', exist_ok=True)
    for f in sorted(glob.glob(REF + '/structures/caveman_house_*.nbt') + glob.glob(REF + '/structures/underground_cabin_*.nbt')):
        name = os.path.basename(f)[:-4]
        print(name, convert_structure(f, f'{DST}/structures/{name}.json'))
    z = zipfile.ZipFile(VAN_JAR)
    vanilla = {os.path.basename(p)[:-5] for p in z.namelist() if p.startswith('assets/minecraft/models/item/')} | {'coal', 'iron_ore'}
    ours = our_names()
    for f in sorted(glob.glob(REF + '/loot_tables/chests/underground_cabin*.json')) + [REF + '/loot_tables/chests/caveman_house.json']:
        convert_loot(f, f'{DST}/loot_tables/chests/{os.path.basename(f)}', ours, vanilla)
    print('loot ok')

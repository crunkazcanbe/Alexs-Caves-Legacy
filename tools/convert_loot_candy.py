#!/usr/bin/env python3
"""Copy the Candy Cavity chest loot tables to 1.12 (assets/alexscaves/loot_tables/chests): unknown items dropped,
1.13+ function forms simplified. Valid vanilla names come from the 1.12.2 client jar's item/block models."""
import json, os, zipfile, glob
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/resources/data/alexscaves/loot_tables/chests')
DST = ROOT + '/src/main/resources/assets/alexscaves/loot_tables/chests'
jar = os.path.expanduser('~/.gradle/caches/forge_gradle/minecraft_repo/versions/1.12.2/client.jar')
van = {n.split('/')[-1][:-5] for n in zipfile.ZipFile(jar).namelist() if n.startswith('assets/minecraft/models/item/')}
ours = {os.path.basename(p)[:-5] for p in glob.glob(ROOT + '/src/main/resources/assets/alexscaves/models/item/*.json')}
RENAME = {'cookie': 'cookie', 'bread': 'bread'}
def ok(name):
    ns, n = name.split(':') if ':' in name else ('minecraft', name)
    return (n in ours) if ns == 'alexscaves' else (n in van)
os.makedirs(DST, exist_ok=True)
for f, out in [('gingerbread_town', 'gingerbread_town'), ('licowitch_tower', 'licowitch_tower'), ('licowitch_tower_secret', 'secret_licowitch_tower')]:
    d = json.load(open(f'{SRC}/{f}.json'))
    for i, pool in enumerate(d['pools']):
        pool.setdefault('name', f'{out}_{i}')
        ents = []
        for e in pool['entries']:
            e['type'] = e['type'].replace('minecraft:', '')
            if e['type'] == 'item' and not ok(e['name']): continue
            e.setdefault('entryName', e.get('name', 'empty') + str(len(ents)))
            e['functions'] = [fn for fn in e.get('functions', []) if fn['function'].replace('minecraft:', '') in ('set_count', 'set_data', 'enchant_randomly', 'enchant_with_levels', 'set_damage')]
            for fn in e['functions']:
                fn['function'] = fn['function'].replace('minecraft:', '')
                if isinstance(fn.get('count'), dict): fn['count'] = {'min': fn['count'].get('min', 1), 'max': fn['count'].get('max', 1)}
            ents.append(e)
        pool['entries'] = ents
        if isinstance(pool.get('rolls'), dict): pool['rolls'] = {'min': pool['rolls'].get('min', 1), 'max': pool['rolls'].get('max', 1)}
    json.dump(d, open(f'{DST}/{out}.json', 'w'), indent=1)
    print(out, sum(len(p['entries']) for p in d['pools']), 'entries')

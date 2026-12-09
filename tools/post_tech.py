#!/usr/bin/env python3
"""Tech blocks (rebar, scaffolding, walls, quarry...) asset fixes run after convert_assets.py: 1.12 blockstates."""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = ROOT + '/src/main/resources/assets/alexscaves'

def load(p): return json.load(open(p))
def save(p, d):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    json.dump(d, open(p, 'w'), indent=1)

# walls: 1.20 north=low|tall -> 1.12 boolean north=true (tall variant dropped); abyssmarine bricks keep active=true glow parts
for wall in ['abyssmarine_wall', 'abyssmarine_brick_wall', 'cinder_block_wall', 'radrock_wall', 'radrock_brick_wall', 'smooth_bone_wall']:
    p = f'{A}/blockstates/{wall}.json'
    if not os.path.exists(p): continue
    d = load(p); parts = []
    for part in d['multipart']:
        w = part.get('when', {})
        if any(v == 'tall' for v in w.values()): continue
        part['when'] = {k: ('true' if v == 'low' else v) for k, v in w.items()}
        parts.append(part)
    d['multipart'] = parts; save(p, d)

# rebar: JSON booleans -> strings
for b in ['metal_rebar', 'rusty_rebar']:
    p = f'{A}/blockstates/{b}.json'
    if not os.path.exists(p): continue
    d = load(p)
    for part in d['multipart']:
        if 'when' in part: part['when'] = {k: str(v).lower() for k, v in part['when'].items()}
    save(p, d)

# scaffolding: distance (0-12, metadata) has no model effect -> spell out every variant
for b in ['metal_scaffolding', 'rusty_scaffolding']:
    p = f'{A}/blockstates/{b}.json'
    if not os.path.exists(p): continue
    v = load(p)['variants']
    save(p, {'variants': {f'bottom={bt},distance={i}': v[f'bottom={bt}'] for bt in ('false', 'true') for i in range(13)}})

# siren light: rendered by its TESR; the block model is only the particle texture
save(f'{A}/blockstates/siren_light.json', {'variants': {f'facing={f},powered={p}': {'model': 'alexscaves:siren_light'} for f in ('down', 'up', 'north', 'south', 'west', 'east') for p in ('false', 'true')}})
save(f'{A}/models/block/siren_light.json', {'textures': {'particle': 'alexscaves:block/nuclear_siren'}})

# holocoder: bound variant via 1.12 item property override
p = f'{A}/models/item/holocoder.json'
if os.path.exists(p):
    d = load(p); d['overrides'] = [{'predicate': {'alexscaves:bound': 1}, 'model': 'alexscaves:item/holocoder_bound'}]; save(p, d)
    if not os.path.exists(f'{A}/models/item/holocoder_bound.json'):
        save(f'{A}/models/item/holocoder_bound.json', {'parent': 'item/generated', 'textures': {'layer0': 'alexscaves:item/holocoder_bound'}})

#!/usr/bin/env python3
"""Markdown registry parity table: upstream (tools/upstream_registry.py json) vs our /alexscaves dump.
usage: parity_table.py upstream.json alexscaves_dump.txt"""
import json, sys
u = json.load(open(sys.argv[1]))
d = open(sys.argv[2]).read().split('\n')
ours = lambda k: set(l.split()[1] for l in d if l.startswith(k + ' '))
# 1.12 equivalents that are not same-id registry entries
EQUIV = {'item': {i for i in u['items'] if i.startswith('spawn_egg_')},  # minecraft:spawn_egg + EntityTag
         }
TECH = {'advancement_tab_icon', 'cave_map_inventory', 'cave_map_loading', 'cave_map_filled', 'dreadbow_inventory', 'dreadbow_pulling_0_inventory',
        'dreadbow_pulling_1_inventory', 'dreadbow_pulling_2_inventory', 'extinction_spear_inventory', 'frostmint_spear_inventory', 'limestone_spear_inventory',
        'ortholance_inventory', 'primitive_club_inventory', 'sea_staff_inventory', 'sugar_staff_inventory', 'spawn_egg_'}
rows = []
for k, uk in [('block', 'blocks'), ('item', 'items'), ('entity', 'entities'), ('sound', 'sounds'), ('effect', 'effects'), ('enchantment', 'enchantments'), ('potion', 'potions')]:
    up = set(u[uk]) if k != 'item' else set(u['items']) | (set(u['blocks']) - set(u['block_no_item']))
    o = ours(k)
    miss = sorted(up - o - EQUIV.get(k, set()) - TECH)
    eq = sorted((up - o) & (EQUIV.get(k, set()) | TECH))
    rows.append((k, len(up), len(up & o), len(eq), miss, sorted(o - up)))
print('| Registry | Upstream | Same id here | 1.12 equivalent / technical | Missing | Extra (ours only) |')
print('|---|---|---|---|---|---|')
for k, n, same, eq, miss, extra in rows:
    print(f'| {k} | {n} | {same} | {eq} | {len(miss)}: {", ".join(miss) or "-"} | {len(extra)}: {", ".join(extra[:25]) or "-"} |')
tm = [l.split(None, 2)[1:] for l in d if l.startswith('tabmissing ')]
print('\n| Creative tab | Upstream entries | Present | Missing |\n|---|---|---|---|')
for tab, L in u['tabs'].items():
    L = list(dict.fromkeys(L))
    m = [e for t, e in tm if t == tab]
    print(f'| {tab} | {len(L)}{" + jelly beans" if tab == "candy_cavity" else ""} | {len(L) - len(m)} | {", ".join(m) or "-"} |')

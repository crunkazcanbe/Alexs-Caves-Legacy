#!/usr/bin/env python3
"""Convert Alex's Caves (1.20 Citadel) Java entity models to the 1.12 port's Citadel-compatible API.
Mechanical rewrite; methods that touch PoseStack (renderToBuffer, translateToHand...) are removed and
listed so they can be hand-ported."""
import re, sys, os
SRC = os.path.expanduser('~/mc-mods/refs/AlexsCaves/src/main/java/com/github/alexmodguy/alexscaves/client/model')
DST = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src/main/java/com/pride/alexscaves/client/model')
IMPORTS = """import com.pride.alexscaves.citadel.*;
import com.pride.alexscaves.entity.*;
import com.pride.alexscaves.world.ACMath;
import com.google.common.collect.ImmutableList;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
"""
SUBS = [
    (r'\bBasicModelPart\b', 'AdvancedModelBox'),
    (r'entity\.tickCount', 'entity.ticksExisted'),
    (r'entity\.yBodyRotO', 'entity.prevRenderYawOffset'),
    (r'entity\.yBodyRot', 'entity.renderYawOffset'),
    (r'entity\.xo\b', 'entity.prevPosX'), (r'entity\.zo\b', 'entity.prevPosZ'),
    (r'entity\.getX\(\)', 'entity.posX'), (r'entity\.getZ\(\)', 'entity.posZ'), (r'entity\.getY\(\)', 'entity.posY'),
    (r'entity\.isVehicle\(\)', 'entity.isBeingRidden()'), (r'entity\.isAlive\(\)', 'entity.isEntityAlive()'),
    (r'entity\.isBaby\(\)', 'entity.isChild()'),
    (r'Mth\.PI', '(float) Math.PI'), (r'Mth\.approachDegrees', 'ACMath.approachDegrees'), (r'Mth\.lerp', 'ACMath.lerp'),
    (r'Mth\.', 'MathHelper.'),
    (r'\bVec3\b', 'Vec3d'),
    (r'\bLegSolverQuadruped\b', 'LegSolver.Quadruped'), (r'\bLuxtructosaurusLegSolver\b', 'LegSolver.Quadruped'), (r'\bRandomSource\b', 'java.util.Random'),
]
STRIP_METHODS = ['animateSpirit', 'renderSpiritToBuffer', 'renderToBuffer', 'translateToHand', 'translateToMouth', 'translateToHead', 'translateToBody']

def strip_method(src, name, removed):
    out = src
    while True:
        m = re.search(r'\n([ \t]*)(@Override\s*\n[ \t]*)?(public|private|protected)[^\n;{]*\b' + name + r'\s*\(', out)
        if not m: return out
        start = m.start()
        i = out.index('{', m.end())
        depth = 0
        j = i
        while True:
            if out[j] == '{': depth += 1
            elif out[j] == '}':
                depth -= 1
                if depth == 0: break
            j += 1
        removed.append(out[start:j + 1])
        out = out[:start] + '\n' + out[j + 1:]

def convert(name):
    src = open(os.path.join(SRC, name + '.java')).read()
    src = re.sub(r'package [^;]+;', 'package com.pride.alexscaves.client.model;', src, count=1)
    src = re.sub(r'^import [^\n]+\n', '', src, flags=re.M)
    src = src.replace('package com.pride.alexscaves.client.model;', 'package com.pride.alexscaves.client.model;\n\n' + IMPORTS, 1)
    for a, b in SUBS: src = re.sub(a, b, src)
    removed = []
    for n in STRIP_METHODS: src = strip_method(src, n, removed)
    os.makedirs(DST, exist_ok=True)
    open(os.path.join(DST, name + '.java'), 'w').write(src)
    return removed

if __name__ == '__main__':
    for n in sys.argv[1:]:
        r = convert(n)
        print(n, 'removed:', [re.search(r'\b(' + '|'.join(STRIP_METHODS) + r')\b', x).group(1) for x in r])

#!/usr/bin/env python3
"""Copies the numbers in model.json into the app's Signals.kt so the phone uses the model you just trained."""
import json, os, re, sys
HERE = os.path.dirname(os.path.abspath(__file__))
KT = os.path.join(HERE, '..', 'app', 'src', 'main', 'java', 'com', 'tradequest', 'data', 'Signals.kt')
m = json.load(open(os.path.join(HERE, 'model.json')))
arr = lambda a: ', '.join(repr(round(x, 6)) for x in a)
s = open(KT, encoding='utf-8').read(); o = s
for name, vals in (('MEAN', arr(m['mean'])), ('SCALE', arr(m['scale'])), ('COEF', arr(m['coef'])),
                   ('BIN', ', '.join(map(str, m['breakout_bins']))), ('BPROB', ', '.join(map(str, m['breakout_prob'])))):
    s, n = re.subn(r'(private val %s = doubleArrayOf\()[^)]*(\))' % name, lambda mo: mo.group(1) + vals + mo.group(2), s)
    if n != 1: sys.exit(f'Could not find {name} in Signals.kt')
s, n = re.subn(r'(private const val B0 = )[^\n]*', lambda mo: mo.group(1) + repr(round(m['intercept'], 6)), s)
if n != 1: sys.exit('Could not find B0 in Signals.kt')
if len(m['mean']) != 10: sys.exit('Signals.kt expects the 10 volatility features. If you changed the features, update Signals.kt as well.')
open(KT, 'w', encoding='utf-8', newline='').write(s)
print('Signals.kt updated.' if s != o else 'Signals.kt already matches model.json.')

# also refresh the Windows app's copy of the model
import subprocess
sm = os.path.join(HERE, '..', 'desktop', 'tools', 'sync_model.py')
if os.path.exists(sm): subprocess.run([sys.executable, sm], check=False)

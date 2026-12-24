#!/usr/bin/env python3
"""Copies ml/model.json into web/js/model.js so the desktop app uses the same trained model as the phone app."""
import json, os
here = os.path.dirname(os.path.abspath(__file__))
src = next(p for p in (os.path.join(here, '..', 'model.json'), os.path.join(here, '..', '..', 'ml', 'model.json')) if os.path.exists(p))
m = json.load(open(src))
js = 'var TQ_MODEL = ' + json.dumps({k: m[k] for k in ('mean', 'scale', 'coef', 'intercept', 'breakout_bins', 'breakout_prob')}) + ';\nif (typeof module !== "undefined") module.exports = TQ_MODEL;\n'
open(os.path.join(here, '..', 'web', 'js', 'model.js'), 'w').write(js); print('model.js written from', os.path.relpath(src))

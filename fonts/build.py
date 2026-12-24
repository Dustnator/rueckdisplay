#!/usr/bin/env python3
"""Baut die Schriften der App und der Uhr (assets/schriften) aus frei lizenzierten Originalen.

Vorher holen und entpacken (npm pack legt je ein .tgz an, der Inhalt gehoert nach QUELLE/<name>):
  npm pack @fontsource/{outfit,fredoka,bebas-neue,dm-serif-display,caveat,michroma,pixelify-sans,tilt-neon}
  npm pack @fontsource-variable/doto dseg inter-ui
  pip install fonttools brotli skia-pathops
Aufruf: python3 fonts/build.py QUELLE [Name ...]
Jede Datei enthaelt nur die noetigen Zeichen und traegt einen eigenen Namen, wie es die OFL fuer geaenderte Fassungen verlangt.
"""
import os, sys
from fontTools import subset
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.recordingPen import RecordingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from fontTools.ttLib.removeOverlaps import removeOverlaps
from fontTools.varLib import instancer

SRC, OUT = sys.argv[1], os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'assets', 'schriften')
DIGITS = '0123456789:. AMPamp'
TEXT = DIGITS + ''.join(map(chr, range(0x21, 0x7F))) + 'ÀÁÂÃÄÅÆÇÈÉÊËÌÍÎÏÑÒÓÔÕÖØÙÚÛÜÝßàáâãäåæçèéêëìíîïñòóôõöøùúûüýÿ·–’'
APP = ''.join(map(chr, [*range(0x20, 0x7F), *range(0xA0, 0x180)])) + '–—‘’‚“”„•…‹›€−×→←↑↓✓○'
W = lambda n, w: f'{n}/files/{n}-latin-{w}-normal.woff'
FONTS = {  # Ziel: Quelle, Zeichen
    'kraeftig': (W('outfit', 800), DIGITS), 'text': (W('outfit', 600), TEXT), 'weich': (W('fredoka', 600), TEXT),
    'schmal': (W('bebas-neue', 400), TEXT), 'elegant': (W('dm-serif-display', 400), TEXT), 'hand': (W('caveat', 700), TEXT),
    'zukunft': (W('michroma', 400), TEXT), 'punkte': ('doto-v/files/doto-latin-full-normal.woff2', DIGITS),
    'pixel': (W('pixelify-sans', 500), TEXT), 'digital': ('dseg/fonts/DSEG7-Classic/DSEG7Classic-Bold.ttf', '0123456789:'),
    'neon': (W('tilt-neon', 400), TEXT),
    'app-titel': ('inter-ui/display/InterDisplay-SemiBold.woff2', APP), 'app-fest': ('inter-ui/web/Inter-SemiBold.woff2', APP), 'app-text': ('inter-ui/web/Inter-Regular.woff2', APP),
}
for name, (path, chars) in FONTS.items():
    if sys.argv[2:] and name not in sys.argv[2:]: continue
    f = TTFont(os.path.join(SRC, path)); f.flavor = None
    if 'fvar' in f: f = instancer.instantiateVariableFont(f, {'wght': 900, 'ROND': 100})
    o = subset.Options(); o.layout_features = ['kern']; o.hinting = False; o.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14]; o.notdef_outline = True; o.drop_tables += ['DSIG', 'STAT', 'MVAR', 'meta']
    s = subset.Subsetter(o); s.populate(text=chars); s.subset(f)
    if name == 'kraeftig' and 'glyf' in f: removeOverlaps(f)  # sonst zeigt die Kontur innere Linien
    if name == 'punkte':  # zwei einzelne Punkte statt zweier Kreuze
        gs, cmap = f.getGlyphSet(), f.getBestCmap()
        r = RecordingPen(); gs[cmap[ord('1')]].draw(r)
        dots, one = [], []
        for op in r.value:
            one.append(op)
            if op[0] in ('closePath', 'endPath'): dots.append(one); one = []
        def box(d): p = [q for _, a in d for q in a if q]; return min(q[0] for q in p), min(q[1] for q in p), max(q[0] for q in p), max(q[1] for q in p)
        dots.sort(key=lambda d: box(d)[1]); b = box(dots[0]); size = b[2] - b[0]; top = box(dots[-1])[3]
        pen = TTGlyphPen(None); wide = round(size * 2.4)
        for share in (.29, .71):
            t = TransformPen(pen, (1, 0, 0, 1, (wide - size) / 2 - b[0], top * share - size / 2 - b[1])); c = RecordingPen(); c.value = dots[0]; c.replay(Cu2QuPen(t, 1) if any(o[0] == 'curveTo' for o in dots[0]) else t)
        g = cmap[ord(':')]; f['glyf'][g] = pen.glyph(); f['hmtx'][g] = (wide, round((wide - size) / 2))
    title = 'Rueckdisplay ' + name.replace('-', ' ').title()
    for i, v in ((1, title), (3, title + ' 1'), (4, title), (6, title.replace(' ', '-'))): f['name'].setName(v, i, 3, 1, 0x409)
    f['name'].names = [n for n in f['name'].names if n.platformID == 3]
    f['name'].setName('Regular', 2, 3, 1, 0x409)
    f.save(os.path.join(OUT, name + '.ttf'))
    print('%-10s %3d Zeichen %6d B' % (name, len(f.getBestCmap()), os.path.getsize(os.path.join(OUT, name + '.ttf'))))

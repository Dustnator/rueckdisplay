import re,sys,os
D=__import__("os").path.dirname(__import__("os").path.dirname(__import__("os").path.abspath(__file__)))+"/";base=open(D+"scenes/base.js",encoding="utf-8").read()
zeit=open(D+"scenes/zeit.js",encoding="utf-8").read()
for n in ("fuchs","quallen","sterne","meteore","galaxie","seide","nordlicht","schnee","feuerwerk","wal","neon","gluehwurm"):
    p=D+f"scenes/{n}.js"
    if not os.path.exists(p): continue
    s=open(p,encoding="utf-8").read()
    if n in ("fuchs",): s=zeit+s
    html=f'<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>{n}</title><style>html,body{{margin:0;height:100%;background:#000;overflow:hidden}}canvas{{display:block}}</style></head><body><canvas id="c"></canvas><script>\n{base}{s}resize();requestAnimationFrame(loop);\n</script></body></html>\n'
    open(D+f"assets/s_{n}.html","w",encoding="utf-8").write(html);print(n,len(html))

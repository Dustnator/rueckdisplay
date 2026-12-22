# Macht aus einer Szene eine einzelne HTML-Datei für den eigenen Ordner, mit Titel, Uhrposition und Vorschaubild
import sys,io,base64
from playwright.sync_api import sync_playwright
from PIL import Image
D=__import__("os").path.dirname(__import__("os").path.dirname(__import__("os").path.abspath(__file__)))+"/";name,titel,uhr,steps=sys.argv[1:5]
base=open(D+"scenes/base.js",encoding="utf-8").read();s=open(D+f"scenes/{name}.js",encoding="utf-8").read()
def page(pic): return f'<!doctype html><html lang="de"><head><meta charset="utf-8"><title>{titel}</title><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="uhr" content="{uhr}">'+(f'<meta name="vorschau" content="data:image/jpeg;base64,{pic}">' if pic else '')+f'<style>html,body{{margin:0;height:100%;background:#000;overflow:hidden}}canvas{{display:block}}</style></head><body><canvas id="c"></canvas><script>\n{base}{s}resize();requestAnimationFrame(loop);\n</script></body></html>\n'
out=D+f"szenen/{titel}.html";open(out,"w",encoding="utf-8").write(page(""))
with sync_playwright() as p:
    b=p.chromium.launch(args=["--no-sandbox"]);pg=b.new_context(viewport={"width":347,"height":212},device_scale_factor=2.8125).new_page();e=[];pg.on("pageerror",lambda x:e.append(str(x)));pg.goto("file://"+out+"?hold=1");n=0
    for x in steps.split():
        if x=="!": n+=1;pg.evaluate("()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");im=Image.open(io.BytesIO(pg.screenshot())).convert("RGB");im.save(D+f"szenen/bild{n}.png")
        elif "," in x: a,c=x.split(",");pg.evaluate(f"()=>tap({a}*W,{c}*H)")
        else: pg.evaluate("(s)=>{for(let i=0;i<s/.03;i++)draw(T+=.03,.03)}",float(x))
    ms=pg.evaluate("(()=>{const t=performance.now();for(let i=0;i<40;i++)draw(T+=.03,.03);return ((performance.now()-t)/40).toFixed(1)})()");b.close()
o=io.BytesIO();Image.open(D+"szenen/bild1.png").resize((488,298),Image.LANCZOS).save(o,"JPEG",quality=80,optimize=True);open(out,"w",encoding="utf-8").write(page(base64.b64encode(o.getvalue()).decode()));print(titel,"Fehler",e,"ms/Bild",ms,len(open(out,encoding="utf-8").read())//1024,"KB")

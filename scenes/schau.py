# Bilder zu festen Zeitpunkten: name?query | Schritte: Zahl = Sekunden vorspulen, x,y = antippen (Anteile), ! = Bild
import sys,io
from playwright.sync_api import sync_playwright
from PIL import Image
D=__import__("os").path.dirname(__import__("os").path.dirname(__import__("os").path.abspath(__file__)))+"/";args=sys.argv[1:];out=args.pop(0);cols=2;pics=[]
with sync_playwright() as p:
    b=p.chromium.launch(args=["--no-sandbox","--use-gl=angle","--use-angle=swiftshader","--enable-unsafe-swiftshader"])
    for a in args:
        n,st=a.split("|");n,_,q=n.partition("?");c=b.new_context(viewport={"width":347,"height":212},device_scale_factor=2.8125);pg=c.new_page();e=[];pg.on("pageerror",lambda x:e.append(str(x)));pg.on("console",lambda m:e.append(m.text) if m.type=="error" else None)
        pg.goto(f"file://{D}assets/s_{n}.html?hold=1&{q}");pg.wait_for_timeout(150)
        for s in st.split():
            if s=="!": pg.evaluate("()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");pics.append(Image.open(io.BytesIO(pg.screenshot())).convert("RGB").resize((650,397),Image.LANCZOS))
            elif "," in s: x,y=s.split(",");pg.evaluate(f"()=>tap({x}*W,{y}*H)")
            else: pg.evaluate("(s)=>{const n=Math.max(1,Math.round(s/.03));for(let i=0;i<n;i++)draw(T+=.03,.03)}",float(s))
        print(n,q,"Fehler",e);c.close()
    b.close()
W=Image.new("RGB",(650*cols,397*((len(pics)+cols-1)//cols)))
for i,im in enumerate(pics): W.paste(im,((i%cols)*650,(i//cols)*397))
W.save(D+"scenes/"+out)

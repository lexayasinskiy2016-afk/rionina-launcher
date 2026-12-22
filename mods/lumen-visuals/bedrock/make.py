"""Собирает «Lumen Bedrock.mcpack»: солнце, луна, прицел, сердца, рамка слота, блеск зачарования."""
import io,json,math,sys,zipfile
from PIL import Image,ImageDraw,ImageFilter,ImageChops
A,B=(76,211,255),(125,92,255)
def mix(a,b,t): return tuple(int(x+(y-x)*t) for x,y in zip(a,b))
f={}
def put(n,im): b=io.BytesIO(); im.save(b,'PNG'); f[n]=b.getvalue()
def glow(n,r,c,power,shape=None):
    im=Image.new('RGB',(n,n)); p=im.load(); m=(n-1)/2
    for y in range(n):
        for x in range(n):
            d=math.hypot(x-m,y-m)/m; k=max(0,1-d)**power; p[x,y]=tuple(int(v*k*.75) for v in c)
    ImageDraw.Draw(im).rounded_rectangle([m-r,m-r,m+r,m+r],r*.34,fill=c); return im
# Небесные тела рисуются сложением, поэтому фон чёрный.
put('textures/environment/sun.png',glow(128,26,(255,236,190),2.2))
moon=Image.new('RGB',(512,256))
for i in range(8):
    t=glow(128,24,(222,236,255),2.6); d=ImageDraw.Draw(t); s=[0,14,24,36,60,36,24,14][i]
    if i==4: t=Image.eval(t,lambda v:int(v*.16))
    elif s: d.rectangle([39,38,39+s,90] if i>4 else [89-s,38,89,90],fill=(14,16,30))
    moon.paste(t,(i%4*128,i//4*128))
put('textures/environment/moon_phases.png',moon)
c=Image.new('RGBA',(32,32)); d=ImageDraw.Draw(c)
for box in ([15,5,16,11],[15,20,16,26],[5,15,11,16],[20,15,26,16],[15,15,16,16]): d.rectangle(box,fill=(255,255,255,255))
put('textures/ui/cross_hair.png',c)
H=["01100110","12211221","12222221","12222221","01222210","00122100","00011000"]
def heart(half,k=4):
    im=Image.new('RGBA',(9*k,9*k)); p=im.load()
    for y,row in enumerate(H):
        for x,v in enumerate(row):
            if v=='0' or half and x>3: continue
            col=mix((255,120,170),(255,52,92),y/6) if v=='2' else mix((214,40,90),(150,16,60),y/6)
            if (x,y)==(2,1) or (x,y)==(1,2): col=(255,214,230)
            for q in range(k*k): p[int((x+.5)*k)+q%k,(y+1)*k+q//k]=col+(255,)
    return im
put('textures/ui/heart.png',heart(False)); put('textures/ui/heart_half.png',heart(True))
s=Image.new('RGBA',(96,96)); p=s.load()
m=Image.new('L',(96,96)); ImageDraw.Draw(m).rounded_rectangle([3,3,92,92],14,outline=255,width=8); q=m.load()
for y in range(96):
    for x in range(96):
        if q[x,y]: p[x,y]=mix(A,B,(x+y)/190)+(255,)
put('textures/ui/selected_hotbar_slot.png',s)
g=Image.new('RGB',(64,64)); p=g.load()
for y in range(64):
    for x in range(64):
        k=max(0,math.sin((x+y)/64*2*math.pi*2)); p[x,y]=tuple(int(v*k*.6) for v in mix(A,B,(math.sin(x/64*2*math.pi)+1)/2))
put('textures/misc/enchanted_item_glint.png',g)
put('pack_icon.png',Image.open('winres/icon.png').convert('RGBA'))
f['manifest.json']=json.dumps({"format_version":2,"header":{"name":"Lumen Visuals Bedrock","description":"Солнце, луна, прицел, сердца и блеск в стиле Lumen","uuid":"5b0f1c5e-6b0a-4f0e-9d53-0c1d6a7b2e41","version":[1,0,0],"min_engine_version":[1,21,0]},"modules":[{"type":"resources","uuid":"c2a7f3d4-18be-4a55-8f8e-2f6f0b9a7d13","version":[1,0,0]}]},ensure_ascii=False,indent=1).encode()
with zipfile.ZipFile('assets/lumen-bedrock.mcpack','w',zipfile.ZIP_DEFLATED) as z:
    for n,b in f.items(): z.writestr(n,b)
sheet=Image.new('RGB',(1000,200),(70,110,160)); X=10
for n in ('textures/environment/sun.png','textures/environment/moon_phases.png','textures/ui/cross_hair.png','textures/ui/heart.png','textures/ui/heart_half.png','textures/ui/selected_hotbar_slot.png','textures/misc/enchanted_item_glint.png'):
    im=Image.open(io.BytesIO(f[n])).convert('RGBA'); im=im.resize((int(im.width*120/im.height),120),0); sheet.paste(im,(X,40),im); X+=im.width+12
sheet.save('bedrock/preview.png')

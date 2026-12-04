import json, math, collections
from PIL import Image
Image.MAX_IMAGE_PIXELS=None
im=Image.open('m_2ndFleetv20b/images/map.gif').convert('RGB'); px=im.load()
cells={tuple(map(int,k.split(','))):v for k,v in json.load(open('zones_raw.json'))['cells'].items()}
def near(p): return min(cells,key=lambda c:math.dist(cells[c],p))
def step(c,d):
    col,row=c; odd=col%2
    if d=='S': return (col,row+1)
    if d=='N': return (col,row-1)
    if d=='NE': return (col+1,row-1+odd)
    if d=='SE': return (col+1,row+odd)
def colour(c):
    x,y=cells[c]; cnt=collections.Counter(px[int(x+dx),int(y+dy)] for dx in range(-20,21,5) for dy in range(-20,21,5) if 0<=x+dx<im.width and 0<=y+dy<im.height)
    return cnt.most_common(1)[0][0]
out={}
def walk(o,dirs):
    c=o
    for d in dirs: c=step(c,d)
    return c
def add(c,name,want=(255,255,255)):
    col=colour(c)
    if want and col!=want: print('MISMATCH',name,c,col)
    out[f'{c[0]},{c[1]}']=name
def tf(side,p):
    o=near(p)
    for r in range(8):
        for k in range(12):
            add(walk(o,['S']*r+['NE']*k),f'{side} Task Force Display, TF{r+1} box {k+1}')
def cap(side,p,n):
    o=near(p)
    for r,rn in enumerate(['On CAP','Return to Base']):
        for k in range(n):
            add(walk(o,['S']*r+['NE']*k),f'{side} CAP Display, {rn} {k+1}')
tf('NATO',(150,820)); tf('Soviet',(3900,1416))
cap('NATO',(260,1965),8); cap('Soviet',(4190,2440),6)
for n,p in [('Roosevelt (US)',(260,2370)),('Coral Sea (US)',(640,2370)),('Independence (US)',(1020,2370)),('Invincible (UK)',(260,2820)),('Illustrious (UK)',(640,2820)),('Kiev',(4100,3050)),('Baku',(4480,3050)),('Kremlin',(4860,3050))]:
    o=near(p); add(o,f'{n} Carrier Display',(0,0,0))
    for d in ['N','S','NE','SE']: add(step(o,d),f'{n} Carrier Display',(0,0,0))
    col,row=o; odd=col%2
    for c in [(col-1,row-1+odd),(col-1,row+odd)]: add(c,f'{n} Carrier Display',(0,0,0))
o=near((530,5516))
for t in range(1,37):
    g,k=divmod(t-1,3); add(walk(o,['NE']*g+['SE']*k),f'Game Turn {t} ({["AM","PM","Night"][k]})',None)
for name,p,labels in [('Time of Year',(60,5640),['1 (Jan-Feb)','2 (Mar-Apr, Nov-Dec)','3 (May-Jun, Sep-Oct)','4 (Jul-Aug)']),
    ('Soviet Strategy Track',(260,5110),['Defensive','Restricted','Unrestricted','World War 3']),
    ('Armistice Track',(1420,5650),['Start','Negotiations Begin','Negotiations Progress','Armistice']),
    ('Actions',(1594,5770),['1','2','3','4','5','6'])]:
    o=near(p)
    for k,l in enumerate(labels): add(walk(o,['NE']*k),f'{name}: {l}')
print(len(out))
json.dump(out,open('/home/claude/fleet/src/displays.json','w'),indent=0)
from PIL import ImageDraw
d=ImageDraw.Draw(im)
for k,n in out.items():
    c=tuple(map(int,k.split(','))); x,y=cells[c]; d.ellipse([x-15,y-15,x+15,y+15],fill=(255,0,255))
im.resize((im.width//5,im.height//5)).save('disp_check.png')

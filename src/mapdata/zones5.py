import json, collections, math
from PIL import Image
Image.MAX_IMAGE_PIXELS=None
im=Image.open('m_2ndFleetv20b/images/map.gif').convert('RGB'); px=im.load()
cells={tuple(map(int,k.split(','))):v for k,v in json.load(open('zones_raw.json'))['cells'].items()}
comp={tuple(map(int,k.split(','))):v for k,v in json.load(open('comp2.json')).items()}
seeds={'Svalbard Zone':(2100,500),'Barents Sea Zone':(3500,500),'Greenland Sea Zone':(2000,1500),
 'Norwegian Sea Zone':(3100,2000),'Iceland Zone':(2300,2600),'British Isles Zone':(3200,3700),
 'North Atlantic Zone':(2300,4200),'Labrador Sea Zone':(700,4000)}
def nearest(p): return min(cells,key=lambda c:math.dist(cells[c],p))
name={}
for n,p in seeds.items():
    k=comp[nearest(p)]; assert k not in name, (n,k); name[k]=n
zone={c:name[k] for c,k in comp.items() if k in name}
print(collections.Counter(zone.values()), len(name), set(comp.values())-set(name))
def nbrs(c,r):
    d=[(0,-1),(0,1),(1,-1),(1,0),(-1,-1),(-1,0)] if c%2==0 else [(0,-1),(0,1),(1,0),(1,1),(-1,0),(-1,1)]
    return [(c+a,r+b) for a,b in d]
def colour(c):
    x,y=cells[c]; cnt=collections.Counter(px[int(x+dx),int(y+dy)] for dx in range(-20,21,5) for dy in range(-20,21,5) if 0<=x+dx<im.width and 0<=y+dy<im.height)
    return cnt.most_common(1)[0][0]
LAND={(255,255,254),(22,204,0),(255,207,127),(204,128,0),(204,192,0),(0,0,0),(255,0,4),(255,0,0)}
added=1
while added:
    added=0
    for c in cells:
        if c in zone: continue
        col=colour(c)
        if col==(160,160,164): continue
        nz=collections.Counter(zone[n] for n in nbrs(*c) if n in zone)
        if col not in LAND and col!=(139,127,255) and col!=(0,128,0) and col!=(170,242,255) and col!=(0,0,255): continue
        if nz: zone[c]=nz.most_common(1)[0][0]; added+=1
print(collections.Counter(zone.values()))
json.dump({f'{c[0]},{c[1]}':z for c,z in sorted(zone.items())},open('zones_final.json','w'))
from PIL import ImageDraw
d=ImageDraw.Draw(im); pal={n:(i*30%255,(i*80)%255,(i*140)%255) for i,n in enumerate(seeds)}
for c,z in zone.items():
    x,y=cells[c]; d.ellipse([x-22,y-22,x+22,y+22],fill=pal[z])
im.resize((im.width//6,im.height//6)).save('final.png')
un=collections.Counter()
for c in cells:
    if c in zone: continue
    col=colour(c)
    if col in ((160,160,164),(255,255,255)): continue
    un[col]+=1
    if col!=(0,0,0): print('unassigned',c,cells[c],col)
print(un)

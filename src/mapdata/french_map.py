"""See README.md (step 7)."""
import sys, json, collections
from PIL import Image, ImageDraw
import numpy as np
from scipy import ndimage
import os
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')); import layout as L
Image.MAX_IMAGE_PIXELS=None
base, exp, out_png, out_json = sys.argv[1:5]
a=np.asarray(Image.open(base).convert('RGB')); b=np.asarray(Image.open(exp).convert('RGB'))
col={tuple(map(int,k.split(','))):tuple(v) for k,v in json.load(open('cols.json')).items()}
biscay=set(map(tuple,json.load(open('biscay_sea.json'))))
GREY=(165,162,165)
def nbrs(c,r):
    d=[(0,-1),(0,1),(1,-1),(1,0),(-1,-1),(-1,0)] if c%2==0 else [(0,-1),(0,1),(1,0),(1,1),(-1,0),(-1,1)]
    return [(c+x,r+y) for x,y in d]
zone={}
for c in biscay: zone[c]='Biscay Zone'
for c,z in L.ZONES.items():
    if c not in zone and col.get(c)!=GREY: zone[c]=z
play={c for c,v in col.items() if v!=GREY and c not in L.DISPLAYS and (c in L.ZONES or L.hex_centre(*c)[1]>3300)}
todo=play-set(zone)
wall={(tuple(a),tuple(b)) for a,b in json.load(open('edges.json'))}
changed=True
while changed:
    changed=False
    for c in sorted(todo):
        if c in zone: continue
        nz=collections.Counter(zone[n] for n in nbrs(*c) if n in zone and (c,n) not in wall)
        if nz: zone[c]=nz.most_common(1)[0][0]; changed=True
left=play-set(zone); print('unassigned',sorted(left))
print(collections.Counter(zone.values()))
dropped=[c for c in L.ZONES if c not in zone]; print('base zone hexes dropped', dropped)
json.dump({f'{c[0]},{c[1]}':z for c,z in sorted(zone.items())},open(out_json,'w'),indent=0)
# picture: the base map, with every Biscay hex and every hex new to the expansion taken from the expansion map
paste={c for c,z in zone.items() if z=='Biscay Zone' or c not in L.ZONES}
mask=Image.new('L',(L.MAP_W,L.MAP_H),0); d=ImageDraw.Draw(mask)
for h in paste: d.polygon([(x/2,y/2) for x,y in L.hex_corners(*h)],fill=255,outline=255)
m=ndimage.binary_dilation(np.asarray(mask)>0,iterations=3)
# place labels that run off the play area onto the grey margin (Cherbourg, Lann-Bihoue)
ag=np.abs(a.astype(int)-[160,160,164]).sum(2)<8
bg=np.abs(b.astype(int)-[165,162,165]).sum(2)<8
bx=np.zeros_like(ag); bx[3500:5000,4560:5000]=True
m|=bx&ag&~bg
out=a.copy(); out[m]=b[m]
Image.fromarray(out).save(out_png, optimize=True)
im=Image.fromarray(out); dr=ImageDraw.Draw(im)
pal={'Biscay Zone':(255,0,255),'British Isles Zone':(0,160,0),'North Atlantic Zone':(255,140,0)}
for c,z in zone.items():
    if z in pal and c[1]>30:
        x,y=L.hex_centre(*c); dr.ellipse([x-15,y-15,x+15,y+15],fill=pal[z])
im.crop((1800,3000,5120,5940)).resize((830,735)).save('check.png')

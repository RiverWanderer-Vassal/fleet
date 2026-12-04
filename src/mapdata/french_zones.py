"""See README.md (step 6)."""
import sys, json, math, collections
from PIL import Image, ImageDraw
import numpy as np
import os
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')); import layout as L
Image.MAX_IMAGE_PIXELS=None
im=Image.open(sys.argv[1]).convert('RGB'); W,H=im.size; px=im.load()
R=L.DX*2/3
def dark(x,y):
    x,y=int(x),int(y)
    return 0<=x<W and 0<=y<H and sum(px[x,y])<120
def thick(x,y,nx,ny): return sum(dark(x+nx*t,y+ny*t) for t in (-3,-1,0,1,3))>=4
cells={}
for c in range(0,54):
    for r in range(0,56):
        x,y=L.hex_centre(c,r)
        if 0<=x<W and 0<=y<H: cells[(c,r)]=(x,y)
def nbrs(c,r):
    d=[(0,-1),(0,1),(1,-1),(1,0),(-1,-1),(-1,0)] if c%2==0 else [(0,-1),(0,1),(1,0),(1,1),(-1,0),(-1,1)]
    return [(c+a,r+b) for a,b in d]
def border(a,b):
    (x,y),(x2,y2)=cells[a],cells[b]; mx,my=(x+x2)/2,(y+y2)/2
    vx,vy=x2-x,y2-y; l=math.hypot(vx,vy); nx,ny=vx/l,vy/l; ex,ey=-ny,nx
    pts=[(mx+ex*R/2*f,my+ey*R/2*f) for f in (-0.7,-0.35,0,0.35,0.7)]
    return sum(thick(p,q,nx,ny) for p,q in pts)>=int(sys.argv[2])
def colour(c):
    x,y=cells[c]; cnt=collections.Counter(px[int(x+dx),int(y+dy)] for dx in range(-20,21,5) for dy in range(-20,21,5) if 0<=x+dx<W and 0<=y+dy<H)
    return cnt.most_common(1)[0][0]
SEA=(173,243,255); GREY=(165,162,165)
col={c:colour(c) for c in cells}
seed=min(cells,key=lambda c:math.dist(cells[c],(2900,5300)))
zone=set(); st=[seed]
while st:
    d=st.pop()
    if d in zone: continue
    zone.add(d)
    for e in nbrs(*d):
        if e in cells and e not in zone and col[e]!=GREY and (L.hex_centre(*e)[1]>3300) and not border(d,e): st.append(e)
print('biscay sea hexes',len(zone))
json.dump(sorted(zone),open('biscay_sea.json','w'))
json.dump({f'{c[0]},{c[1]}':list(v) for c,v in col.items()},open('cols.json','w'))
dr=ImageDraw.Draw(im)
for c in zone:
    x,y=cells[c]; dr.ellipse([x-22,y-22,x+22,y+22],fill=(255,0,255))
im.crop((1800,3300,5120,5940)).resize((830,660)).save('biscay.png')
edges=[]
for c in cells:
    if L.hex_centre(*c)[1]<=3300 or col[c]==GREY: continue
    for e in nbrs(*c):
        if e in cells and col[e]!=GREY and border(c,e): edges.append([c,e])
json.dump(edges,open('edges.json','w'))

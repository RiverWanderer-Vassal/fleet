from PIL import Image
import math, collections, json
Image.MAX_IMAGE_PIXELS=None
im=Image.open('m_2ndFleetv20b/images/map.gif').convert('RGB')
W,H=im.size; px=im.load()
DX,DY,X0,Y0=96.0,109.0,64,0
# flat-top hex columns: centre of col c,row r
def centre(c,r):
    return X0+c*DX, Y0+r*DY+(DY/2 if c%2 else 0)
R=DX*2/3  # circumradius for flat top: dx = 1.5R
cols=int(W/DX)+2; rows=int(H/DY)+2
def dark(x,y):
    x,y=int(x),int(y)
    if not(0<=x<W and 0<=y<H): return False
    p=px[x,y]; return sum(p)<120
def thick(x,y,nx,ny):
    # dark across ~ +-3px normal
    return sum(dark(x+nx*t,y+ny*t) for t in (-3,-1,0,1,3))>=4
cells={}
for c in range(-1,cols):
    for r in range(-1,rows):
        x,y=centre(c,r)
        if 0<=x<W and 0<=y<H: cells[(c,r)]=(x,y)
def nbrs(c,r):
    if c%2==0: d=[(0,-1),(0,1),(1,-1),(1,0),(-1,-1),(-1,0)]
    else: d=[(0,-1),(0,1),(1,0),(1,1),(-1,0),(-1,1)]
    return [(c+a,r+b) for a,b in d]
border=set()
for (c,r),(x,y) in cells.items():
    for n in nbrs(c,r):
        if n not in cells or (n,(c,r)) in border: continue
        x2,y2=cells[n]; mx,my=(x+x2)/2,(y+y2)/2
        vx,vy=x2-x,y2-y; L=math.hypot(vx,vy); nx,ny=vx/L,vy/L
        ex,ey=-ny,nx  # edge direction
        half=R/2
        pts=[(mx+ex*half*f,my+ey*half*f) for f in (-0.7,-0.35,0,0.35,0.7)]
        if sum(thick(a,b,nx,ny) for a,b in pts)>=4: border.add(((c,r),n))
json.dump({'cells':{f'{c},{r}':v for (c,r),v in cells.items()},'border':[[list(a),list(b)] for a,b in border]},open('zones_raw.json','w'))
print(len(cells),len(border))
# draw debug
from PIL import ImageDraw
d=ImageDraw.Draw(im)
for a,b in border:
    (x,y),(x2,y2)=cells[a],cells[b]
    d.line([(x,y),(x2,y2)],fill=(255,0,0),width=8)
im.resize((W//6,H//6)).save('borders.png')

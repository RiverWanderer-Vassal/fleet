from PIL import Image, ImageDraw
import numpy as np, json, collections, random
from scipy import ndimage
Image.MAX_IMAGE_PIXELS=None
im=Image.open('m_2ndFleetv20b/images/map.gif').convert('RGB'); a=np.asarray(im).astype(int)
red=(a[:,:,0]>200)&(a[:,:,1]<60)&(a[:,:,2]<60)
blk=a.sum(2)<150
up=np.zeros_like(blk);dn=np.zeros_like(blk)
for k in range(4,12):
    up[k:,:]|=blk[:-k,:]; dn[:-k,:]|=blk[k:,:]
black=blk|(red&up&dn)
thick=ndimage.binary_opening(black,structure=np.ones((4,4)))
thick=ndimage.binary_dilation(thick,iterations=2)
grey=(abs(a[:,:,0]-160)<6)&(abs(a[:,:,2]-164)<6)&(abs(a[:,:,1]-160)<6)
def near(c,t=10): return (abs(a[:,:,0]-c[0])<t)&(abs(a[:,:,1]-c[1])<t)&(abs(a[:,:,2]-c[2])<t)
land=near((255,207,127))|near((204,128,0))|near((204,192,0))
free=~thick & ~grey & ~land
free[:60,:]=False; free[:,:40]=False; free[:,-40:]=False; free[-60:,:]=False
lab,n=ndimage.label(free)
sizes=np.bincount(lab.ravel()); print(n)
cells={tuple(map(int,k.split(','))):v for k,v in json.load(open('zones_raw.json'))['cells'].items()}
comp={}
for c,(x,y) in cells.items():
    x,y=int(x),int(y); cnt=collections.Counter()
    for dx in range(-30,31,6):
        for dy in range(-30,31,6):
            yy,xx=y+dy,x+dx
            if 0<=yy<lab.shape[0] and 0<=xx<lab.shape[1] and lab[yy,xx]: cnt[lab[yy,xx]]+=1
    if cnt:
        k=cnt.most_common(1)[0][0]
        if sizes[k]>200000: comp[c]=int(k)
big=collections.Counter(comp.values()); print(big.most_common(30))
d=ImageDraw.Draw(im); random.seed(3); pal={k:tuple(random.randint(0,255) for _ in range(3)) for k in big}
for c,k in comp.items():
    x,y=cells[c]; d.ellipse([x-25,y-25,x+25,y+25],fill=pal[k]); d.text((x-10,y-5),str(k),fill=(0,0,0))
im.resize((im.width//6,im.height//6)).save('comps.png')
json.dump({f'{c[0]},{c[1]}':k for c,k in comp.items()},open('comp.json','w'))

from PIL import Image, ImageDraw
import json, collections, random
Image.MAX_IMAGE_PIXELS=None
im=Image.open('m_2ndFleetv20b/images/map.gif').convert('RGB')
z=json.load(open('zones_raw.json'))
cells={tuple(map(int,k.split(','))):v for k,v in z['cells'].items()}
border=set()
for a,b in z['border']: border.add((tuple(a),tuple(b))); border.add((tuple(b),tuple(a)))
pc={tuple(map(int,k.split(','))):v for k,v in json.load(open('comp.json')).items()}
DISPLAY=collections.Counter(pc.values()).most_common()
# play components = those that are not the display comp (1) 
px=im.load()
def white(c):
    x,y=cells[c]; cnt=collections.Counter(px[int(x+dx),int(y+dy)] for dx in range(-20,21,5) for dy in range(-20,21,5) if 0<=x+dx<im.width and 0<=y+dy<im.height)
    return cnt.most_common(1)[0][0]==(255,255,255)
byk=collections.defaultdict(list)
for c,k in pc.items(): byk[k].append(c)
disp={k for k,l in byk.items() if sum(white(c) for c in l)>0.5*len(l)}
print('display comps',len(disp))
play={c for c,k in pc.items() if k not in disp}
def nbrs(c,r):
    d=[(0,-1),(0,1),(1,-1),(1,0),(-1,-1),(-1,0)] if c%2==0 else [(0,-1),(0,1),(1,0),(1,1),(-1,0),(-1,1)]
    return [(c+a,r+b) for a,b in d]
comp={};n=0
for c in sorted(play):
    if c in comp: continue
    n+=1; st=[c]
    while st:
        d=st.pop()
        if d in comp: continue
        comp[d]=n
        for e in nbrs(*d):
            if e in play and e not in comp and (d,e) not in border and pc[e]==pc[d]: st.append(e)
sz=collections.Counter(comp.values()); print(sz.most_common(30))
dr=ImageDraw.Draw(im); random.seed(5); pal={k:tuple(random.randint(0,255) for _ in range(3)) for k in sz}
for c,k in comp.items():
    x,y=cells[c]; dr.ellipse([x-25,y-25,x+25,y+25],fill=pal[k]); dr.text((x-8,y-5),str(k),fill=(0,0,0))
im.resize((im.width//6,im.height//6)).save('comps2.png')
json.dump({f'{c[0]},{c[1]}':k for c,k in comp.items()},open('comp2.json','w'))

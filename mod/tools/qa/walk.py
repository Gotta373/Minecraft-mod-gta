import sky, collections, sys
from collections import deque
PASS={'door','carpet','light'}
DIRS={'N':(0,-1),'S':(0,1),'W':(-1,0),'E':(1,0)}
OPP={'N':'S','S':'N','E':'W','W':'E'}
def passable(b,p):
    v=b.get(p); return v is None or v[1] in PASS
def stand(b,x,y,z):
    s=b.get((x,y-1,z))
    return s is not None and s[1] not in PASS and passable(b,(x,y,z)) and passable(b,(x,y+1,z))
def bfs(b,start,lo,hi,jump=False):
    seen={start}; q=deque([start])
    while q:
        x,y,z=q.popleft()
        for dn,(dx,dz) in DIRS.items():
            nx,nz=x+dx,z+dz
            if not(lo[0]<=nx<=hi[0] and lo[1]<=nz<=hi[1]): continue
            cand=[]
            if stand(b,nx,y,nz): cand.append((nx,y,nz))
            blk=b.get((nx,y,nz))
            if blk and blk[1]=='stair' and blk[2]['facing']!=OPP[dn] and stand(b,nx,y+1,nz) and passable(b,(x,y+2,z)): cand.append((nx,y+1,nz))
            elif jump and blk and blk[1] not in PASS and stand(b,nx,y+1,nz) and passable(b,(x,y+2,z)): cand.append((nx,y+1,nz))
            if passable(b,(nx,y,nz)) and passable(b,(nx,y+1,nz)):
                for dy in (1,2,3):
                    if stand(b,nx,y-dy,nz): cand.append((nx,y-dy,nz)); break
                    if not passable(b,(nx,y-dy,nz)): break
            for c in cand:
                if c not in seen: seen.add(c); q.append(c)
    return seen
fix=len(sys.argv)>1
prob=collections.Counter(); ex={}
n=0
for (w,d,fl) in [(18,12,f) for f in range(14,23)]+[(12,12,f) for f in range(9,16)]:
  for style in range(6):
    for v in range(3):
        c=sky.C(); x1,z1=0,0
        roof=sky.build(c,x1,z1,w,d,fl,style,v,seed=n*7919,fix=fix); n+=1
        b=c.b; x2=x1+w-1
        doorX=x1+(x2-x1+1)//2
        start=(doorX,0,z1-1)
        seen=bfs(b,start,(x1-1,z1-1),(x2+1,z1+d))
        def miss(tag,p):
            if p not in seen: prob[tag]+=1; ex.setdefault(tag,(w,fl,style,v,p))
        for k in range(1,fl):
            y=4*k
            if sky.resident(k): miss('npc_home_unreachable',(x1+4,y,z1+5))
            else: miss('flat_door_unreachable',(x1+4,y,z1+5)); miss('flat_inside_unreachable',(x1+5,y,z1+5))
        miss('roof_unreachable',(x1+1,roof,z1+6))
        # floating antenna
        ax,az=x1+w//2,z1+d//2
        ys=[p[1] for p in b if p[0]==ax and p[2]==az and b[p][0]=='antenna']
        if ys and (ax,min(ys)-1,az) not in b: prob['antenna_floating']+=1; ex.setdefault('antenna_floating',(w,fl,style,v,min(ys)-roof))
print('towers',n)
for k,v in prob.items(): print(v,k,ex[k])

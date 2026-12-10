import interiors as I, random, collections, sys
I.FIXED_RUG = len(sys.argv)>1
SOLID={'furn','upper','raised','light'}
def conflicts(c):
    out=[]
    for op,pos,old,new in c.log:
        if old is None: continue
        ok,nk=old[1],new[1]
        if ok in ('furn','upper','raised','onfurn') and new[0]!=old[0]:
            out.append((op,old[0],new[0]))
    # raised things need a piece under them
    for pos,(n,k,kw) in c.b.items():
        if k in('raised','onfurn','upper'):
            under=c.b.get((pos[0],pos[1]-1,pos[2]))
            if under is None or under[1] in('carpet',): out.append(('floating',n,under and under[0]))
        if n in('bed_head','bed_foot'):
            o=kw['pair']; other=c.b.get((o[0],pos[1],o[1]))
            if other is None or not other[0].startswith('bed'): out.append(('half_bed',n,other and other[0]))
    return out
stats=collections.Counter(); ex={}
rnd=random.Random(1); N=0
for kind in ['BEDROOM','LIVING','KITCHEN','BATH','STUDY','STORAGE']:
    for w in range(2,10):
        for d in range(2,10):
            for wealth in range(3):
                for s in range(15):
                    c=I.Canvas(); c.op=kind
                    I.furnish(c,kind,0,0,w-1,d-1,0,3,wealth,rnd.getrandbits(40),[])
                    N+=1
                    for cf in conflicts(c):
                        key=(kind,)+cf; stats[key]+=1; ex.setdefault(key,(w,d,wealth))
# skyscraper flats: room x from doorX(+1) to fx2-1, z1+1..fz2-1
for W in (12,18):
  for ins in range(0,6):
    for dz in (0,1,2):
      for res in (True,False):
        for wealth in (2,):
          for s in range(200):
            x1=0; z1=0; fx2=W-1-ins; fz2=11-dz; doorX=4; doorZ=5
            if fx2-1 < doorX+2: continue
            c=I.Canvas()
            doors=[(doorX,doorZ,1,0),(doorX,z1+2,1,0)] if res else [(doorX+1,doorZ,1,0)]
            clear=I.flat(c,doorX if res else doorX+1,z1+1,fx2-1,fz2-1,4,6,wealth,rnd.getrandbits(40),doors)
            N+=1
            for cf in conflicts(c):
                key=('SKY',)+cf; stats[key]+=1; ex.setdefault(key,(W,ins,dz,res))
            for (x,z) in clear:
                for yy in (4,5):
                    b=c.b.get((x,yy,z))
                    if b and b[1] not in('carpet','light') and x<=fx2-1 and 1<=z<=fz2-1:
                        key=('SKY','door_blocked',b[0]); stats[key]+=1; ex.setdefault(key,(W,ins,dz,res,x,z))
print('rooms tested',N)
for k,v in stats.most_common(): print(v,k,ex[k])

import interiors as I
from jrand import JRandom
I.FIXED_RUG=True
class C(I.Canvas):
    def fill(s,x1,y1,z1,x2,y2,z2,name,kind='solid',**kw):
        for x in range(min(x1,x2),max(x1,x2)+1):
            for y in range(min(y1,y2),max(y1,y2)+1):
                for z in range(min(z1,z2),max(z1,z2)+1):
                    if name=='air': s.b.pop((x,y,z),None)
                    else: s.b[(x,y,z)]=(name,kind,kw)
    def walls(s,x1,y1,z1,x2,y2,z2,name):
        s.fill(x1,y1,z1,x2,y2,z1,name); s.fill(x1,y1,z2,x2,y2,z2,name); s.fill(x1,y1,z1,x1,y2,z2,name); s.fill(x2,y1,z1,x2,y2,z2,name)
    def put(s,x,y,z,name,kind='solid',**kw):
        if name=='air': s.b.pop((x,y,z),None)
        else: s.b[(x,y,z)]=(name,kind,kw)
    def stairs(s,x,y,z,facing): s.put(x,y,z,'stair','stair',facing=facing)
    def door(s,x,y,z): s.put(x,y,z,'door','door'); s.put(x,y+1,z,'door','door')
def insetE(style,w,floors,k):
    if style==1: return (4 if w>=16 else 2) if k>=floors*2//3 else 0
    if style==4: return (5 if w>=16 else 3) if k>=floors*3//4 else ((2 if w>=16 else 1) if k>=floors//2 else 0)
    if style==3: return 3 if (k>=floors-3 and w>=16) else 0
    return 0
def insetS(style,floors,k):
    if style==1: return 2 if k>=floors*2//3 else 0
    if style==4: return 2 if k>=floors*3//4 else (1 if k>=floors//2 else 0)
    return 0
def resident(k): return k>0 and k%3==1
def build(c,x1,z1,w,d,floors,style,v,seed=1,fix=False):
    x2,z2=x1+w-1,z1+d-1; roof=4*floors
    c.fill(x1-1,-1,z1-1,x2+1,-1,z2+1,'stone')
    for k in range(floors):
        y=4*k; fx2=x2-insetE(style,w,floors,k); fz2=z2-insetS(style,floors,k)
        c.walls(x1,y,z1,fx2,y+3,fz2,'facade')
        c.fill(x1+1,y+3,z1+1,fx2-1,y+3,fz2-1,'slab')
        if k<floors-1:
            nx2=x2-insetE(style,w,floors,k+1); nz2=z2-insetS(style,floors,k+1)
            if fx2>nx2:
                for z in range(z1,fz2+1): c.put(fx2,y+4,z,'railglass')
            if fz2>nz2:
                for x in range(x1,fx2+1): c.put(x,y+4,fz2,'railglass')
        xs=x1+1
        for i in range(4): c.stairs(xs,y+i,z1+1+i,'S')
        for i in (1,2,3): c.put(xs,y+3,z1+i,'air')
        c.stairs(xs,y+3,z1+4,'S')
        if k==0: lobby(c,x1,z1,fx2,fz2)
        else:
            doorX=x1+4; doorZ=z1+5
            if resident(k):
                I.flat(c,doorX,z1+1,fx2-1,fz2-1,y,y+2,2,seed+k,[(doorX,doorZ,1,0),(doorX,z1+2,1,0)])
            else:
                I.flat(c,doorX+1,z1+1,fx2-1,fz2-1,y,y+2,2,seed+k,[(doorX+1,doorZ,1,0)])
                c.fill(doorX,y,z1+1,doorX,y+2,fz2-1,'flatwall')
                c.door(doorX,y,doorZ); c.put(doorX,y+2,doorZ,'sign')
        for x in range(x1+5,fx2,4):
            for z in range(z1+3,fz2,4): c.put(x,y+3,z,'froglight')
        if z1+8<fz2: c.put(x1+2,y+3,z1+8,'froglight')
    fx2=x2-insetE(style,w,floors,floors-1); fz2=z2-insetS(style,floors,floors-1)
    for x in range(x1,fx2+1): c.put(x,roof,z1,'parapet'); c.put(x,roof,fz2,'parapet')
    for z in range(z1,fz2+1): c.put(x1,roof,z,'parapet'); c.put(fx2,roof,z,'parapet')
    c.walls(x1,roof,z1,x1+2,roof+2,z1+5,'stairhouse'); c.fill(x1+1,roof,z1+1,x1+1,roof+2,z1+4,'air')
    c.fill(x1,roof+3,z1,x1+2,roof+3,z1+5,'slabtop'); c.put(x1+1,roof+2,z1+2,'froglight'); c.door(x1+1,roof,z1+5)
    top=crown(c,x1,z1,fx2,fz2,roof,style,v)
    ax,az=x1+w//2,z1+d//2
    lo=min(top+1,roof+10)
    if fix: lo=antenna_base(c,ax,az,roof,lo)
    c.fill(ax,lo,az,ax,roof+13,az,'antenna'); c.put(ax,roof+14,az,'red'); c.put(ax,roof+15,az,'lamp')
    return roof
def antenna_base(c,ax,az,roof,lo):
    y=lo
    while y>roof and (ax,y-1,az) not in c.b: y-=1
    return y
def lobby(c,x1,z1,x2,z2):
    doorX=x1+(x2-x1+1)//2
    c.fill(doorX-1,0,z1,doorX+1,2,z1,'glass'); c.fill(doorX,0,z1,doorX,1,z1,'air'); c.door(doorX,0,z1)
    for x in range(doorX+2,min(doorX+4,x2-2)+1): c.put(x,0,z1+4,'desk')
    c.stairs(min(doorX+3,x2-2),0,z1+6,'N')
    for x in range(x1+5,min(x1+8,x2-1)+1): c.put(x,0,z2-1,'barrel')
    if doorX+1<x2-1:
        c.stairs(x2-1,0,z2-3,'E'); c.stairs(x2-1,0,z2-4,'E'); c.put(x2-2,0,z2-3,'carpet','carpet'); c.put(x2-2,0,z2-4,'carpet','carpet')
    c.put(x2-1,0,z1+1,'pot'); c.put(x2-1,0,z2-1,'pot'); c.put(x1+4,0,z2-1,'pot'); c.put(doorX-2,0,z1+1,'pot')
    return doorX
def crown(c,x1,z1,x2,z2,roof,style,v):
    cx1,cz1,cx2,cz2=x1+4,z1+2,x2-2,z2-2
    if cx2-cx1<2 or cz2-cz1<2: return roof
    kind=(style*2+v)%5
    if kind==0:
        c.walls(cx1,roof,cz1,cx2,roof+3,cz2,'g'); c.fill(cx1,roof+4,cz1,cx2,roof+4,cz2,'f'); return roof+4
    if kind==1:
        s=0
        while cx1+s<=cx2-s and cz1+s<=cz2-s and s<5:
            c.walls(cx1+s,roof+s,cz1+s,cx2-s,roof+s,cz2-s,'g'); s+=1
        c.fill(cx1+s,roof+s,cz1+s,cx2-s,roof+s,cz2-s,'sea') if (cx1+s<=cx2-s and cz1+s<=cz2-s) else None
        return roof+s
    if kind==2:
        y=roof;i=0
        while i<3 and cx1+i*2<=cx2-i*2 and cz1+i*2<=cz2-i*2:
            bx1,bz1,bx2,bz2=cx1+i*2,cz1+i*2,cx2-i*2,cz2-i*2
            c.walls(bx1,y,bz1,bx2,y+1,bz2,'g'); c.fill(bx1,y+2,bz1,bx2,y+2,bz2,'f'); y+=3;i+=1
        return y-1
    if kind==3:
        for x in range(x1+3,x2+1,3):
            c.fill(x,roof+1,z1,x,roof+4,z1,'f'); c.put(x,roof+5,z1,'sea'); c.fill(x,roof+1,z2,x,roof+4,z2,'f'); c.put(x,roof+5,z2,'sea')
        for z in range(z1+3,z2,3): c.fill(x2,roof+1,z,x2,roof+4,z,'f'); c.put(x2,roof+5,z,'sea')
        c.walls(cx1,roof,cz1,cx2,roof+2,cz2,'a'); c.fill(cx1,roof+3,cz1,cx2,roof+3,cz2,'f'); return roof+5
    mid=(cx1+cx2)//2
    if mid-1-cx1>=1: c.walls(cx1,roof,cz1,mid-1,roof+2,cz2,'g'); c.fill(cx1,roof+3,cz1,mid-1,roof+3,cz2,'sea')
    if cx2-(mid+1)>=1: c.walls(mid+1,roof,cz1,cx2,roof+4,cz2,'g'); c.fill(mid+1,roof+5,cz1,cx2,roof+5,cz2,'sea')
    return roof+5

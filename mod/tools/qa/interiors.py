# Python port of com.maniaccity.world.Interiors placement logic (positions only), for geometry checks.
from jrand import JRandom
D={'N':(0,-1),'S':(0,1),'W':(-1,0),'E':(1,0)}
CW={'N':'E','E':'S','S':'W','W':'N'}; CCW={v:k for k,v in CW.items()}; OPP={'N':'S','S':'N','E':'W','W':'E'}
SIDES=['N','S','W','E']
class Canvas:
    def __init__(s): s.b={}; s.log=[]; s.op='?'
    def set(s,x,y,z,name,kind='furn',**kw):
        old=s.b.get((x,y,z))
        s.log.append((s.op,(x,y,z),old,(name,kind)))
        s.b[(x,y,z)]=(name,kind,kw)
    def get(s,x,y,z): return s.b.get((x,y,z))
class Furn:
    def __init__(f,c,x1,z1,x2,z2,y,top,wealth,seed):
        f.c=c;f.x1,f.z1,f.x2,f.z2,f.y,f.top,f.wealth=x1,z1,x2,z2,y,top,wealth
        f.r=JRandom(seed); f.used=set(); f.openNorth=False; f.bedHead=None; f.bedWall=None
        f.tone=(0 if f.r.nextBoolean() else 2) if wealth==0 else ((1 if f.r.nextBoolean() else 0) if wealth>=2 else f.r.nextInt(3))
        f.kit=(2 if f.r.nextBoolean() else 1) if wealth>=2 else f.r.nextInt(3)
    def inn(f,x,z): return f.x1<=x<=f.x2 and f.z1<=z<=f.z2
    def free(f,x,z): return f.inn(x,z) and (x,z) not in f.used
    def reserve(f,x,z):
        if f.inn(x,z): f.used.add((x,z))
    def place(f,x,z,name,**kw):
        if not f.free(x,z): return False
        f.used.add((x,z)); f.c.set(x,f.y,z,name,**kw); return True
    def w(f): return f.x2-f.x1+1
    def d(f): return f.z2-f.z1+1
    def pick(f,n): return f.r.nextInt(n)
    def fits(f,rows): return f.top>=f.y+rows-1
FIXED_RUG=False
def light(f,x,z): f.c.set(x,f.top,z,'ceiling_lamp','light')
def lights(f):
    cx,cz=(f.x1+f.x2)//2,(f.z1+f.z2)//2
    if f.w()*f.d()<=20: light(f,cx,cz)
    else:
        light(f,f.x1+f.w()//4,f.z1+f.d()//4+(0 if f.d()>4 else 1)); light(f,f.x2-f.w()//4,f.z2-f.d()//4)
    if f.free(f.x1,f.z1):
        if f.wealth>=1 and f.fits(2): tall(f,f.x1,f.z1,'floor_lamp')
        else:
            f.place(f.x1,f.z1,'fence'); f.c.set(f.x1,f.y+1,f.z1,'lantern','onfurn')
def bed(f,hx,hz,wall):
    dx,dz=D[wall]; fx,fz=hx-dx,hz-dz
    if not f.free(hx,hz) or not f.free(fx,fz): return False
    f.place(hx,hz,'bed_head',pair=(fx,fz)); f.place(fx,fz,'bed_foot',pair=(hx,hz))
    if f.bedHead is None: f.bedHead=(hx,hz); f.bedWall=wall
    return True
def bedAnywhere(f):
    start=f.pick(4)
    for i in range(4):
        wall=SIDES[(start+i)%4]
        if wall=='N' and f.openNorth: continue
        for t in range(12):
            if wall in 'NS': x=f.x1+1+t%max(1,f.w()-2); z=f.z1 if wall=='N' else f.z2
            else: z=f.z1+1+t%max(1,f.d()-2); x=f.x1 if wall=='W' else f.x2
            if bed(f,x,z,wall): return True
    return False
def tall(f,x,z,name):
    if not f.fits(2) or not f.free(x,z): return False
    f.place(x,z,name+'_low'); f.c.set(x,f.y+1,z,name+'_up','upper'); return True
def piece(f,x,z,name): return f.place(x,z,name)
def raised(f,x,z,dy,name):
    if f.top>=f.y+dy: f.c.set(x,f.y+dy,z,name,'raised')
def longPiece(f,fx,fz,facing,name):
    dx,dz=D[facing]; hx,hz=fx-dx,fz-dz
    if not f.free(fx,fz) or not f.free(hx,hz): return False
    f.place(fx,fz,name+'_foot'); f.place(hx,hz,name+'_head'); return True
def sofaRow(f,x,z,n,along,back):
    dx,dz=D[along]
    ok=[f.free(x+dx*i,z+dz*i) for i in range(n)]
    for i in range(n):
        if ok[i]: f.place(x+dx*i,z+dz*i,'sofa')
def rug(f,x1,z1,x2,z2):
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if f.inn(x,z) and (not FIXED_RUG or ((x,z) not in f.used)):
                f.c.set(x,f.y,z,'carpet','carpet')
def plant(f,x,z): piece(f,x,z,'plant')
def sofaPool(f): return [0,1,4] if f.wealth==0 else ([5,6,2,1] if f.wealth>=2 else [0,1,2,3,4])
def furnish(c,kind,x1,z1,x2,z2,y,top,wealth,seed,keep):
    f=Furn(c,x1,z1,x2,z2,y,top,wealth,seed)
    for k in keep or []: f.reserve(*k)
    f.pick(8)
    {'BEDROOM':bedroom,'LIVING':living,'KITCHEN':kitchen,'BATH':bath,'STUDY':study,'STORAGE':storage}[kind](f)
    lights(f); return f
def bedroom(f):
    f.pick(8); bedAnywhere(f); head=f.bedHead; wall=f.bedWall
    if f.w()*f.d()>=20: f.pick(8); bedAnywhere(f)
    if head and f.wealth>0:
        sx,sz=D[CW[wall]]
        if not piece(f,head[0]+sx,head[1]+sz,'nightstand'): piece(f,head[0]-sx,head[1]-sz,'nightstand')
    wardrobe(f)
    if f.wealth>0:
        cx,cz=(f.x1+f.x2)//2,(f.z1+f.z2)//2; rug(f,cx-1,cz-1,cx,cz); plant(f,f.x2,f.z2)
    if f.wealth>=2 and f.w()*f.d()>=16:
        x,z=f.x1+1,f.z2
        if f.free(x,z):
            piece(f,x,z,'desk'); raised(f,x,z,1,'computer'); f.pick(4); piece(f,x,z-1,'office_chair')
def wardrobe(f):
    for wall in SIDES:
        x=f.x1 if wall=='W' else f.x2 if wall=='E' else f.x1+1
        z=f.z1 if wall=='N' else f.z2 if wall=='S' else f.z1+1
        if tall(f,x,z,'wardrobe'): return
    for wall in SIDES:
        x=f.x1 if wall=='W' else f.x2 if wall=='E' else f.x1+1
        z=f.z1 if wall=='N' else f.z2 if wall=='S' else f.z1+1
        if f.place(x,z,'chest'): return
def living(f):
    w,d=f.w(),f.d(); hor=w>=d; pool=sofaPool(f); f.pick(len(pool))
    if hor:
        sx=f.x1+max(1,(w-3)//2); sofaRow(f,sx,f.z1,min(3,w-1),'E','N'); tz=f.z1+2
        if tz<=f.z2:
            rug(f,sx-1,f.z1+1,sx+3,min(f.z2,f.z1+3)); piece(f,sx+1,tz,'coffee_table'); piece(f,sx+3,tz,'armchair'); piece(f,sx-1,tz,'armchair')
        tv(f,sx+1,f.z2); tall(f,sx-1,f.z2,'bookshelf'); tall(f,sx+3,f.z2,'bookshelf')
    else:
        sz=f.z1+max(1,(d-3)//2); sofaRow(f,f.x1,sz,min(3,d-1),'S','W'); tx=f.x1+2
        if tx<=f.x2:
            rug(f,f.x1+1,sz-1,min(f.x2,f.x1+3),sz+3); piece(f,tx,sz+1,'coffee_table'); piece(f,tx,sz+3,'armchair'); piece(f,tx,sz-1,'armchair')
        tv(f,f.x2,sz+1); tall(f,f.x2,sz-1,'bookshelf'); tall(f,f.x2,sz+3,'bookshelf')
    if f.wealth>0: plant(f,f.x1,f.z2); plant(f,f.x2,f.z1)
    if f.wealth>=1 and f.free(f.x2,f.z2):
        if not tall(f,f.x2,f.z2,'bookshelf'): f.place(f.x2,f.z2,'chest')
    if f.wealth==0 and w*d>=12: bedAnywhere(f)
    if w*d>=30:
        tx,tz=f.x2-2,f.z1+1
        if f.free(tx,tz) and f.free(tx+1,tz):
            for (a,b,n) in [(tx,tz,'dining_table'),(tx+1,tz,'dining_table'),(tx,tz+1,'chair'),(tx+1,tz+1,'chair'),(tx,tz-1,'chair'),(tx+1,tz-1,'chair')]: piece(f,a,b,n)
def tv(f,x,z):
    if not f.free(x,z): return
    if f.wealth>=2 and f.fits(2): piece(f,x,z,'tv_stand'); raised(f,x,z,1,'tv_wall')
    else: piece(f,x,z,'tv')
def kitchen(f):
    i=0
    for x in range(f.x1,f.x2+1):
        if not f.free(x,f.z1): i+=1; continue
        step=i%6; stove=step==1; sink=step==3
        piece(f,x,f.z1,'stove' if stove else 'sink' if sink else 'counter')
        if not stove: raised(f,x,f.z1,2,'upper_cabinet')
        if not stove and not sink and f.wealth>0 and step==4: raised(f,x,f.z1,1,'microwave')
        i+=1
    fridge=False
    for cx,cz in [(f.x2,f.z2),(f.x1,f.z2)]:
        if not fridge and tall(f,cx,cz,'fridge'): fridge=True; continue
        if f.wealth>0: piece(f,cx,cz,'washing_machine')
    cx=(f.x1+f.x2)//2; cz=min(f.z2-1,f.z1+2)
    if f.w()>=3 and cz>f.z1+1 and f.free(cx,cz):
        piece(f,cx,cz,'dining_table'); piece(f,cx-1,cz,'chair'); piece(f,cx+1,cz,'chair'); piece(f,cx,cz+1,'chair')
    if f.free(f.x1,f.z2):
        if f.wealth>0: plant(f,f.x1,f.z2)
        else: f.place(f.x1,f.z2,'barrel')
def bath(f):
    piece(f,f.x1,f.z1,'toilet')
    if f.x2>f.x1 and piece(f,f.x2,f.z1,'bath_sink'): raised(f,f.x2,f.z1,1,'mirror')
    if f.d()>=3: longPiece(f,f.x1,f.z2-1,'N','bathtub')
    if f.wealth>0: piece(f,f.x2,f.z2,'washing_machine')
    elif f.free(f.x2,f.z2): f.place(f.x2,f.z2,'cauldron')
def study(f):
    for x in range(f.x1,f.x2+1): tall(f,x,f.z1,'bookshelf')
    dz=f.z2-1; dx=(f.x1+f.x2)//2
    if dz>f.z1+1 and f.free(dx,dz) and f.free(dx+1,dz):
        piece(f,dx,dz,'desk'); piece(f,dx+1,dz,'desk'); raised(f,dx,dz,1,'computer'); f.pick(4)
        piece(f,dx,dz+1 if dz+1<=f.z2 else dz,'office_chair')
    if f.free(f.x2,f.z2): plant(f,f.x2,f.z2)
    if f.wealth>0 and f.w()*f.d()>=12: rug(f,dx,f.z1+1,dx+1,f.z1+2)
    bedAnywhere(f)
def storage(f):
    for x in range(f.x1,f.x2+1):
        if f.free(x,f.z1): f.place(x,f.z1,'barrel' if x%2==0 else 'chest')
    for z in range(f.z1+1,f.z2+1):
        if f.free(f.x1,z): f.place(f.x1,z,'barrel' if z%2==0 else 'hay')
    bedAnywhere(f)
def flat(c,x1,z1,x2,z2,y,top,wealth,seed,doors):
    midZ=(z1+z2)//2; clear=[]
    for d in doors:
        for i in range(3):
            for k in (-1,0,1):
                clear.append((d[0]+d[2]*i+(k if d[2]==0 else 0), d[1]+d[3]*i+(k if d[3]==0 else 0)))
    f=Furn(c,x1,z1,x2,z2,y,top,wealth,seed); f.pick(8)
    sleep=Furn(c,x1,midZ+1,x2,z2,y,top,wealth,seed+1); sleep.openNorth=True
    for k in clear: sleep.reserve(*k)
    f.pick(8); c.op='flat.bed'; bedAnywhere(sleep)
    kit=Furn(c,x1,z1,x2,midZ-1,y,top,wealth,seed+2)
    for k in clear: kit.reserve(*k)
    c.op='flat.kitchen'; kitchen(kit)
    if x2-x1>=6:
        liv=Furn(c,x2-3,z1+2,x2,midZ,y,top,wealth,seed+3)
        for k in clear: liv.reserve(*k)
        if FIXED_RUG:
            for k in kit.used: liv.reserve(*k)
        pool=sofaPool(liv); liv.pick(len(pool)); c.op='flat.sofa'; sofaRow(liv,x2-3,midZ,3,'E','S')
        c.op='flat.rug'; rug(liv,x2-3,midZ-2,x2,midZ-1)
    c.op='flat.light'; light(f,(x1+x2)//2,midZ); light(f,(x1+x2)//2,z1+1)
    return clear

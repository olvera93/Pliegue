import math, itertools
A = 1.5; HR = 0.085; SR = 0.075; M = 0.09; SP = 0.2

def sub(a,b): return (a[0]-b[0], a[1]-b[1])
def dot(a,b): return a[0]*b[0]+a[1]*b[1]
def dist(a,b): return math.hypot(a[0]-b[0], a[1]-b[1])
def fold_frame(g,t):
    m=((g[0]+t[0])/2,(g[1]+t[1])/2); d=sub(t,g); l=math.hypot(*d); return m,(d[0]/l,d[1]/l)
def side(p,f):
    m,n=fold_frame(*f); return dot(sub(p,m),n)
def reflect(p,f):
    m,n=fold_frame(*f); s=dot(sub(p,m),n); return (p[0]-2*s*n[0], p[1]-2*s*n[1])
def line_fold(p0, ang, flap_pt):
    # crease through p0 with direction angle ang (deg); flap = side containing flap_pt
    d=(math.cos(math.radians(ang)), math.sin(math.radians(ang)))
    n=(-d[1], d[0])
    s=dot(sub(flap_pt,p0),n)
    g=flap_pt
    t=(g[0]-2*s*n[0], g[1]-2*s*n[1])
    return (g,t)

def resolve(dots, holes, stains, f):
    flap=[(i,p) for i,p in dots.items() if side(p,f)<0]
    land={i:reflect(p,f) for i,p in flap}
    free={j:h for j,h in holes.items() if side(h,f)>=0}
    cand=sorted([(dist(land[i],h),i,j) for i in land for j,h in free.items() if dist(land[i],h)<=HR])
    ud,uh,matches=set(),set(),[]
    for d_,i,j in cand:
        if i in ud or j in uh: continue
        ud.add(i); uh.add(j); matches.append((i,j))
    stained=any(dist(land[i],s)<=SR for i in land if i not in ud for s in stains)
    return matches, stained

def solve(dots, holes, stains, maxd=6):
    start=(frozenset(dots), frozenset(holes))
    frontier={start:[]}; seen={start}
    for depth in range(1,maxd+1):
        nxt={}
        for (ds,hs),path in frontier.items():
            dd={i:dots[i] for i in ds}; hh={j:holes[j] for j in hs}
            for i in ds:
                for j in hs:
                    f=(dd[i], hh[j])
                    if dist(*f)<1e-6: continue
                    m,st=resolve(dd,hh,stains,f)
                    if st or not m: continue
                    nd=ds-{a for a,_ in m}; nh=hs-{b for _,b in m}
                    key=(nd,nh)
                    if not nd: return depth, path+[(i,j,len(m))]
                    if key not in seen: seen.add(key); nxt[key]=path+[(i,j,len(m))]
        frontier=nxt
        if not frontier: return None,None
    return None,None

def check(name, dots, holes, stains, intended):
    errs=[]
    pts=list(dots)+list(holes)
    for p in pts:
        if not (M<=p[0]<=1-M and M<=p[1]<=A-M): errs.append(f"fuera {tuple(round(c,3) for c in p)}")
    for a,b in itertools.combinations(pts,2):
        if dist(a,b)<SP: errs.append(f"juntos {tuple(round(c,3) for c in a)} {tuple(round(c,3) for c in b)} {dist(a,b):.3f}")
    for s in stains:
        for h in holes:
            if dist(s,h)<HR+SR+0.02: errs.append(f"mancha cerca de hueco {s}")
        for d in dots:
            if dist(s,d)<SR+0.06: errs.append(f"mancha cerca de punto {s}")
        if not (M<=s[0]<=1-M and M<=s[1]<=A-M): errs.append(f"mancha fuera {s}")
    D={i:p for i,p in enumerate(dots)}; H={j:p for j,p in enumerate(holes)}
    par,path=solve(D,H,stains)
    # intended sequence
    dd,hh=dict(D),dict(H); ok=True
    for f in intended:
        m,st=resolve(dd,hh,stains,f)
        if st or not m: ok=False; break
        for a,b in m: dd.pop(a); hh.pop(b)
    ok = ok and not dd
    print(f"{name}: puntos={len(dots)} par={par} intencion={len(intended)} ok={ok} {'; '.join(errs)}")
    return par

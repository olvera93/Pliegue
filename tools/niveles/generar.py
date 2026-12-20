"""
Busca disposiciones para las hojas del modo Puzle.

Cada entrada de SPECS describe una hoja: los pliegues de la solución (con algo de variación al azar),
cuántos puntos lleva cada pliegue y qué manchas obligan a un orden. El script coloca puntos al azar,
pone cada hueco en el reflejo de su punto, añade las manchas y se queda con la primera disposición que:
  - respeta márgenes y distancias mínimas,
  - se resuelve en el orden previsto,
  - y cuyo mínimo de dobleces (calculado por el resolvedor) es exactamente el número de pliegues.

Uso:  python3 generar.py      (tarda unos minutos; escribe niveles_generados.kt)
"""
import sys, os, random, math; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from geometria import *

def inside(p, m=M): return m<=p[0]<=1-m and m<=p[1]<=A-m

def sample(spec_folds, counts, blocks, rng, tries=4000):
    """blocks: list of (dot_fold_index k, later_fold_index j): one dot of fold k lands on a stain under fold j."""
    for _ in range(tries):
        folds=[mk(rng) for mk in spec_folds]
        dots=[]; owner=[]
        ok=True
        for k,(f,c) in enumerate(zip(folds,counts)):
            got=0; t=0
            while got<c and t<300:
                t+=1
                p=(rng.uniform(M,1-M), rng.uniform(M,A-M))
                if side(p,f)>=0: continue
                h=reflect(p,f)
                if not inside(h): continue
                if dist(p,h)<SP: continue
                pts=dots+[reflect(d,folds[o]) for d,o in zip(dots,owner)]
                if any(dist(q,p)<SP+0.03 or dist(q,h)<SP+0.03 for q in pts): continue
                dots.append(p); owner.append(k); got+=1
            if got<c: ok=False; break
        if not ok: continue
        holes=[reflect(d,folds[o]) for d,o in zip(dots,owner)]
        stains=[]
        for k,j in blocks:
            cands=[i for i,o in enumerate(owner) if o==k and side(dots[i],folds[j])<0]
            placed=False
            for i in cands:
                s=reflect(dots[i],folds[j])
                if not inside(s, M+0.01): continue
                if any(dist(s,h)<HR+SR+0.04 for h in holes): continue
                if any(dist(s,d)<SR+0.08 for d in dots): continue
                if any(dist(s,q)<2*SR+0.03 for q in stains): continue
                stains.append(s); placed=True; break
            if not placed: ok=False; break
        if not ok: continue
        D={i:p for i,p in enumerate(dots)}; H={j:p for j,p in enumerate(holes)}
        # intended order valid
        dd,hh=dict(D),dict(H); good=True
        for k,f in enumerate(folds):
            m,st=resolve(dd,hh,stains,f)
            if st or len(m)!=counts[k]: good=False; break
            for a,b in m: dd.pop(a); hh.pop(b)
        if not good or dd: continue
        # each block must really block: the later fold done first is rejected
        for k,j in blocks:
            m,st=resolve(D,H,stains,folds[j])
            if not st: good=False
        if not good: continue
        par,_=solve(D,H,stains)
        if par!=len(folds): continue
        return dots,holes,stains,folds,par
    return None

def rot(cx,cy,ang,jit,flapdir):
    def mk(rng):
        a=ang+rng.uniform(-jit,jit); x=cx+rng.uniform(-0.04,0.04); y=cy+rng.uniform(-0.05,0.05)
        d=(math.cos(math.radians(a)),math.sin(math.radians(a)))
        fp=(x+flapdir[0]*0.3, y+flapdir[1]*0.3)
        return line_fold((x,y),a,fp)
    return mk

SPECS=[
 ("Primer doblez","Agarra un borde y lleva el punto a su hueco",[rot(0.5,0.75,90,0,(-1,0))],[1],[]),
 ("En diagonal","El pliegue puede ir en cualquier ángulo",[rot(0.5,0.9,35,8,(-1,1))],[1],[]),
 ("Dos en uno","Un solo doblez puede llevar varios puntos",[rot(0.5,0.75,90,4,(-1,0))],[2],[]),
 ("Arriba y abajo","Busca qué puntos comparten pliegue",[rot(0.5,0.72,0,5,(0,-1)),rot(0.55,0.75,90,6,(1,0))],[2,1],[]),
 ("Tres de golpe","Los tres caben en el mismo doblez",[rot(0.5,0.85,-25,8,(0,1))],[3],[]),
 ("Primera mancha","Una mancha bloquea el doblez que la cruza",[rot(0.35,0.9,90,10,(-1,0)),rot(0.5,0.75,90,4,(-1,0))],[1,2],[(0,1)]),
 ("Dos parejas","Dos dobleces, dos parejas",[rot(0.5,0.45,70,10,(-1,0)),rot(0.5,1.05,5,8,(0,1))],[2,2],[]),
 ("Esquinas","Prueba con las diagonales",[rot(0.5,0.6,45,6,(1,-1)),rot(0.5,0.9,-45,6,(-1,-1))],[2,2],[]),
 ("Orden","Quita primero lo que estorba",[rot(0.7,0.9,100,10,(1,0)),rot(0.5,0.7,0,6,(0,-1))],[1,3],[(0,1)]),
 ("Cinco","Un trío y una pareja",[rot(0.5,0.6,80,8,(-1,0)),rot(0.5,1.1,-5,8,(0,1))],[3,2],[]),
 ("Dos manchas","Cada mancha decide un orden",[rot(0.5,1.0,0,6,(0,1)),rot(0.45,0.7,90,6,(-1,0))],[3,2],[(0,1),(0,1)]),
 ("Gran pliegue","Seis puntos, la menor cantidad de dobleces",[rot(0.5,1.0,-15,12,(1,1)),rot(0.5,0.5,15,12,(-1,-1))],[3,3],[]),
]

out=[]
for idx,(name,hint,folds,counts,blocks) in enumerate(SPECS):
    res=None
    for seed in range(60):
        res=sample(folds,counts,blocks,random.Random(1000*idx+seed))
        if res: break
    if not res: print("SIN SOLUCIÓN:", name); continue
    dots,holes,stains,fs,par=res
    print(f"{idx+1:2d} {name}: puntos={len(dots)} par={par} manchas={len(stains)}")
    out.append((name,hint,dots,holes,stains,par,fs))

def v(p): return f"Vec2({p[0]:.3f}f, {p[1]:.3f}f)"
def lst(ps): return "listOf(" + ", ".join(v(p) for p in ps) + ")" if ps else "emptyList()"
kt=["// Generado por tools/niveles/generar.py: copia los niveles que quieras a un archivo ChapterN.kt",""]
for i,(name,hint,dots,holes,stains,par,_) in enumerate(out):
    kt.append(f"""PuzzleLevel(
    number = {i+1},
    title = "{name}",
    hint = "{hint}",
    par = {par},
    dots = {lst(dots)},
    holes = {lst(holes)},
    stains = {lst(stains)},
),""")
open(os.path.join(os.path.dirname(os.path.abspath(__file__)),"niveles_generados.kt"),"w").write("\n".join(kt))
print("Escrito niveles_generados.kt")

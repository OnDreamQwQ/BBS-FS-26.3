import os,re,sys,glob
ROOT=r"D:\Minecraft\_packs\bbsfs\repo" if len(sys.argv)<2 else sys.argv[1]
SH=os.path.join(ROOT,"src","main","resources","assets","bbs","shaders","core")
SRC=os.path.join(ROOT,"src","client","java","mchorse","bbs_mod","client","BBSShaders.java")
fail=[]
def scan(p):
    s=open(p,encoding="utf-8",errors="replace").read()
    return (re.findall(r"uniform\s+sampler2D\s+(\w+)\s*;",s),
            re.findall(r"layout\s*\(\s*std140\s*\)\s*uniform\s+(\w+)",s))
src=open(SRC,encoding="utf-8",errors="replace").read()
consts=dict(re.findall(r'String\s+([A-Z][A-Z0-9_]*)\s*=\s*"([^"]+)"',src))
declared=set(re.findall(r'withUniform\(\s*"(\w+)"',src))
for name in re.findall(r'withUniform\(\s*([A-Z][A-Z0-9_]*)\s*,',src):
    if name in consts: declared.add(consts[name])
for v in sorted(glob.glob(os.path.join(SH,"*.vsh"))):
    f=v[:-4]+".fsh"
    if not os.path.exists(f): continue
    vs,vb=scan(v); fs,fb=scan(f)
    base=os.path.basename(v)
    # A sampler belongs to whichever stage owns it: vanilla's entity.vsh samples Sampler1 (overlay)
    # and Sampler2 (lightmap) and ships the results to the fragment stage. Sampling in the vertex
    # stage is therefore legal - what is NOT legal is declaring the same sampler in both stages.
    for s in sorted(set(vs) & set(fs)):
        fail.append(f"{base}: sampler {s} declared in BOTH stages (the program will not link)")
    for b in vb+fb:
        if b not in declared:
            fail.append(f"{base}: std140 block {b} has no withUniform(bind group) in BBSShaders.java")
print("shader/pipeline coherence: %d issue(s)"%len(fail))
for x in fail: print("  -",x)
sys.exit(1 if fail else 0)


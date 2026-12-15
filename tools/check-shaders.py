import os,re,sys,glob
ROOT=r"D:\Minecraft\_packs\bbsfs\repo" if len(sys.argv)<2 else sys.argv[1]
SH=os.path.join(ROOT,"src","main","resources","assets","bbs","shaders","core")
JAVA=[os.path.join(ROOT,"src","client","java"),os.path.join(ROOT,"src","main","java")]
fail=[]
def scan(p):
    s=open(p,encoding="utf-8",errors="replace").read()
    return (re.findall(r"uniform\s+sampler2D\s+(\w+)\s*;",s),
            re.findall(r"layout\s*\(\s*std140\s*\)\s*uniform\s+(\w+)",s))

# Bind groups used to be declared in one place (client/BBSShaders.java). Since the BBS2 render port they
# are declared by each pipeline family (BBSPipelines, ModelVAOPipeline, RegieWeltPipelines, ...), so the
# whole java tree is scanned and the String constants are resolved across files.
declared=set()
consts={}
pending=set()
for root in JAVA:
    for path in glob.glob(os.path.join(root,"**","*.java"),recursive=True):
        s=open(path,encoding="utf-8",errors="replace").read()
        consts.update(re.findall(r'String\s+([A-Z][A-Z0-9_]*)\s*=\s*"([^"]+)"',s))
        declared.update(re.findall(r'withUniform\(\s*"(\w+)"',s))
        pending.update(re.findall(r'withUniform\(\s*([A-Z][A-Z0-9_]*)\s*,',s))
for name in pending:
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
            fail.append(f"{base}: std140 block {b} is declared by no withUniform(bind group) in the java tree")
# Attribute contract (2026-12-12): every `layout(location = N) in TYPE Name;` in a vertex shader needs a
# matching element in the vertex format the pipeline is really built with. 26.3 compiles the program at
# RUNTIME, so a missing element surfaces only as a ShaderCompileException in the log
# ("attrib (Normal) does not have a matching vertex buffer element") - never at build time.
#
# Two roads lead to a format, and both are checked here:
#   * bbs:core/<name>.json    -> "attributes" list (JSON-declared pipelines)
#   * java                    -> BBSShaders.registerPicker("<name>", DefaultVertexFormat.X, ...) or
#                                ModelVAOPipeline.bauen("<name>", ...), which builds on ENTITY
# A java declaration WINS: those pipelines never read the .json attribute list.
ATTR=re.compile(r"layout\s*\(\s*location\s*=\s*\d+\s*\)\s*in\s+\w+\s+(\w+)\s*;")
# Element names of the DefaultVertexFormat constants we can name without loading the game.
FORMATS={
    "ENTITY": {"Position","Color","UV0","UV2","Normal"},
    "NEW_ENTITY": {"Position","Color","UV0","UV1","UV2","Normal"},
    "POSITION_TEX_LIGHTMAP_COLOR": {"Position","UV0","UV2","Color"},
    "POSITION_COLOR_TEX_LIGHTMAP": {"Position","Color","UV0","UV2"},
    "POSITION_TEX": {"Position","UV0"},
    "POSITION_COLOR_TEX": {"Position","Color","UV0"},
    "POSITION": {"Position"},
}
java_fmt={}
for root in JAVA:
    for path in glob.glob(os.path.join(root,"**","*.java"),recursive=True):
        s=open(path,encoding="utf-8",errors="replace").read()
        for name,fmt in re.findall(r'registerPicker\(\s*"(\w+)"\s*,\s*(?:Default)?VertexFormat\.(\w+)',s):
            java_fmt[name]=FORMATS.get(fmt)
        for name in re.findall(r'bauen\(\s*"(\w+)"',s):
            java_fmt[name]=FORMATS["ENTITY"]
for v in sorted(glob.glob(os.path.join(SH,"*.vsh"))):
    s=open(v,encoding="utf-8",errors="replace").read()
    attrs=set(ATTR.findall(s))
    name=os.path.basename(v)[:-4]
    if name in java_fmt:
        declared_attrs=java_fmt[name]
        source="java pipeline format"
        if declared_attrs is None:
            continue
    else:
        js=v[:-4]+".json"
        if not os.path.exists(js): continue
        m=re.search(r'"attributes"\s*:\s*\[(.*?)\]',open(js,encoding="utf-8",errors="replace").read(),re.S)
        declared_attrs=set(re.findall(r'"(\w+)"',m.group(1))) if m else set()
        source=os.path.basename(js)+" attributes"
    for a in sorted(attrs-declared_attrs):
        fail.append(f"{os.path.basename(v)}: vertex attribute {a} is not in {source} (ShaderCompileException at runtime)")

print("shader/pipeline coherence: %d issue(s)"%len(fail))
for x in fail: print("  -",x)
sys.exit(1 if fail else 0)

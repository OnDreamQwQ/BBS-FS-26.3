import zipfile, sys

def refs(jar, needle):
    out = []
    with zipfile.ZipFile(jar) as z:
        for e in z.namelist():
            if not e.endswith(".class"):
                continue
            if needle.encode() in z.read(e):
                out.append(e[:-6])
    return out

jar = sys.argv[1]
needle = sys.argv[2] if len(sys.argv) > 2 else "ArmorRenderer"
for n in refs(jar, needle):
    print(n)

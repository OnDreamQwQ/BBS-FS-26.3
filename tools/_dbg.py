import zipfile, sys, traceback
sys.path.insert(0, r"D:\Minecraft\_packs\bbsfs\repo\tools")
from classdiff import parse_class

jar = r"D:\Minecraft\.minecraft\versions\BBSFS26.3Test\mods\bbs-26.3-ci.jar"
z = zipfile.ZipFile(jar)
names = [n for n in z.namelist() if n.startswith("mchorse/bbs_mod/") and n.endswith(".class")]
print("entries matching:", len(names))
ok = bad = 0
first = None
for n in names[:8]:
    try:
        nm, m = parse_class(z.read(n))
        ok += 1
        print(" OK", nm, len(m))
    except Exception as e:
        bad += 1
        if first is None:
            first = (n, traceback.format_exc(limit=3))
print("ok", ok, "bad", bad)
print("first failure:", first)

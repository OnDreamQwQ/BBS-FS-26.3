import zipfile, glob, os

ours = None
for p in glob.glob(r"D:\Minecraft\_packs\bbsfs\build\*.jar"):
    ours = p
print("ours jar:", ours, os.path.getsize(ours) if ours else None)

ref = r"D:\Minecraft\_packs\bbs\fs-2.7-1.21.11.jar"
name = "mchorse/bbs_mod/ui/framework/elements/utils/InterfaceBlur.class"
for tag, p in (("ours", ours), ("ref", ref)):
    if not p:
        continue
    with zipfile.ZipFile(p) as z:
        nl = z.namelist()
        print(tag, "exists:", name in nl, "| related:",
              [n for n in nl if "InterfaceBlur" in n][:6])

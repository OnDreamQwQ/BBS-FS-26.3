import io
p = r"src/client/java/mchorse/bbs_mod/ui/framework/UIScreen.java"
t = io.open(p, encoding="utf-8").read()
for sig in ["public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta)",
            "public boolean shouldCloseOnEsc()",
            "public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta)"]:
    assert sig in t, sig
    t = t.replace("    " + sig, "    @Override\n    " + sig, 1)
io.open(p, "w", encoding="utf-8", newline="\n").write(t)
print("ok")

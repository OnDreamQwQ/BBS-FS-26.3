#!/usr/bin/env python3
"""List every raw GL read-back and the buffer it writes into, so sizes can be reviewed by eye.

Why this exists: BBSRendering.blitIntoSnapshot shipped a probe that called

    glGetTexImage(GL_TEXTURE_2D, 0, GL_RGB, GL_UNSIGNED_BYTE, stack.malloc(4))

glGetTexImage takes no destination size. It downloads the whole of level 0 - width*height*channels
bytes - so a 4-byte stack buffer is overrun by the driver, which is not a Java exception: the process
dies inside the vendor DLL (measured: EXCEPTION_ACCESS_VIOLATION, writing address, in atio6axx.dll,
on the render thread, the moment a screen opened).

The rule this tool checks for is narrow and mechanical:

  * glGetTexImage writes width*height*channels bytes of the texture currently bound to the target;
  * glReadPixels writes width*height*channels bytes of the requested rect;
  * therefore the destination must be sized from those numbers, and GL_PACK_ROW_LENGTH must be 0
    (or the row stride makes the driver write further than the buffer allows).

It is a reviewer, not a proof: the size often lives in a field set elsewhere. It prints the call site
plus the nearest buffer allocation above it, and exits 0 unless a call has no visible destination at
all. Run it before touching anything that samples the GPU.
"""
import os, re, sys

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOTS = [os.path.join(REPO, "src", "main", "java"), os.path.join(REPO, "src", "client", "java")]
CALL = re.compile(r"\b(glGetTexImage|glReadPixels)\s*\(")
ALLOC = re.compile(r"(memAlloc|memCalloc|mallocFloat|malloc|createFloatBuffer|createByteBuffer|allocateDirect|BufferUtils\.create)"
                   r"\s*\(([^;]*)\)")
TERM = re.compile(r"(stack\.malloc|MemoryUtil\.memAlloc|BufferUtils\.create|this\.\w*[Bb]uffer|this\.buffer)")

def sites():
    for root in ROOTS:
        for base, _, files in os.walk(root):
            for name in files:
                if not name.endswith(".java"):
                    continue
                path = os.path.join(base, name)
                lines = open(path, encoding="utf-8").read().splitlines()
                for i, line in enumerate(lines):
                    stripped = line.lstrip()
                    if stripped.startswith(("*", "/*", "//")):
                        continue
                    m = CALL.search(line)
                    if not m:
                        continue
                    alloc = ""
                    for back in range(i - 1, max(-1, i - 14), -1):
                        if TERM.search(lines[back]):
                            alloc = lines[back].strip()
                            break
                    yield path, i + 1, m.group(1), line.strip(), alloc

def main():
    problems = 0
    count = 0
    for path, line, fn, text, alloc in sites():
        count += 1
        if fn == "glGetTexImage" and "stack." in text:
            problems += 1
            print("OVERRUN RISK  %s:%d  %s" % (path, line, text))
            print("              glGetTexImage ignores the allocation; a memory-stack buffer is never big enough here")
        else:
            print("%s:%d  %s" % (path, line, text))
            print("    buffer: %s" % (alloc or "<not visible - check by hand>"))
    print("\n%d read-back call(s), %d obvious overrun risk(s)" % (count, problems))
    return 1 if problems else 0

if __name__ == "__main__":
    sys.exit(main())




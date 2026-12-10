# GL read-back audit (26.3)

Every place this port pulls pixels back from the GPU, and the buffer it writes into. Written after
`BBSRendering.blitIntoSnapshot` killed a session inside the AMD driver, so that the next person can
check the whole set in one screen instead of finding the next one the hard way.

## Why this list exists

A `[BBS-SNAP]` debug probe called

```java
ByteBuffer pixel = stack.malloc(4);
GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, pixel);
```

`glGetTexImage` has **no destination-size argument**: it downloads the whole of level 0 and writes
`width*height*channels` bytes. On an 854x480 frame that is ~1.2 MB into 4 bytes of memory-stack
storage. The driver is the one doing the writing, so nothing catches it in Java:

```
EXCEPTION_ACCESS_VIOLATION (0xc0000005), writing address 0x…17f000
C  [atio6axx.dll+0x2154b76]
j  GL11C.glGetTexImage(IIIILjava/nio/ByteBuffer;)V
j  BBSRendering.blitIntoSnapshot(...)+640
J  BBSRendering.captureAndRestore()V
j  UIScreen.open(UIBaseMenu)V          <- the instant a BBS screen opened
```

Two rules follow, and they are the only reason the table below has a "safe?" column:

1. size the destination from the texture (or rect) dimensions and the channel count actually asked
   for - `GL_RGB` is 3 bytes/pixel at `GL_UNSIGNED_BYTE`, not 4;
2. pin `GL_PACK_ROW_LENGTH`/`GL_PACK_ALIGNMENT` (and unbind `GL_PIXEL_PACK_BUFFER` when writing to
   client memory). Vanilla leaves a non-zero row length behind; a driver then writes `rowLength`
   pixels per row into a buffer sized for `width` of them. `PixelPackState` exists for this and every
   site below uses it.

`tools/check-gl-readbacks.py` prints this table (call site + nearest allocation above it) and fails
only on the mechanical case - a `glGetTexImage` whose visible destination is a memory-stack buffer.

## Sites (9 calls, verified 2026-12-10)

| call site | destination | verdict |
|---|---|---|
| `BBSRendering.blitIntoSnapshot` (removed) | was `stack.malloc(4)` | **the crash; deleted** |
| `FramebufferDebug:415` `glReadPixels(w,h,RGBA,UBYTE)` | `memAlloc(w*h*4)` | safe; also resets `PACK_ROW_LENGTH`, unbinds PBO |
| `ScreenPixelProbe:106` `glReadPixels(1,1,RGBA,FLOAT)` | `stack.mallocFloat(4)` | safe (1x1 => 16 bytes) |
| `Texture.pixelsFromTexture:46` `glGetTexImage(RGBA,UBYTE)` | `memAlloc(texture.width*texture.height*4)` | safe |
| `StencilFormFramebuffer:310` `glReadPixels(1,1,RGBA,FLOAT)` | `stack.mallocFloat(4)` | safe |
| `StencilFormFramebuffer:414` `glReadPixels(w,h,RGBA,FLOAT)` | `pickBuffer = createFloatBuffer(w*h*4)`, `PixelPackState` pinned | safe; the comment there records the same class of bug |
| `ScreenshotRecorder:66` `glGetTexImage(RGBA,FLOAT)` | `createFloatBuffer(w*h*4)` (= w*h*16 bytes) | safe |
| `ScreenshotRecorder:83` `glReadPixels(w,h,RGBA,FLOAT)` | same buffer | safe |
| `VideoRecorder:450` `glGetTexImage(BGR,UBYTE,0)` into PBO | `glBufferData(GL_PIXEL_PACK_BUFFER, w*h*3)` | safe; guarded by `frameFitsDestination()` |
| `VideoRecorder:505` `glGetTexImage(BGR,UBYTE)` | `memAlloc(w*h*3)` | safe; same guard |

The last two matter most in practice: BBS re-records at the export resolution, so the frame it is
downloading can be larger than the buffer. `frameFitsDestination()` refuses and drops the frame
instead of overrunning - do not "simplify" that check away.

## Rules for new code

- Never `stack.malloc(...)` for anything but a 1x1 probe, and for those prefer attaching the texture
  to a read FBO and calling `glReadPixels(1,1,...)` - it takes an explicit rect, so a wrong guess is
  a GL error, not a segfault.
- Wrap reads in `PixelPackState.push(...)`.
- When a size can change at runtime (export resolution, HiDPI, window resize), keep the guard that
  compares source and destination and skips the read instead of clamping the buffer down.

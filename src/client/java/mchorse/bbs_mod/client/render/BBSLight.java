package mchorse.bbs_mod.client.render;

/**
 * The lightmap pack convention, rebuilt locally.
 *
 * <p>26.3 removed {@code net.minecraft.client.renderer.LightmapTextureManager} entirely — its
 * {@code pack}, {@code FULL_BRIGHT} and {@code MAX_LIGHT_COORDINATE} have no successor on
 * {@code Lightmap} / {@code UiLightmap}. {@code VertexConsumer.setLight(int)} however still takes the
 * packed value, so the convention itself is alive; only the place the constants used to hang on is gone.</p>
 *
 * <p>Bit order is the 1.21.x implementation: {@code (block & 0xF) << 4 | (sky & 0xF) << 20}, which makes
 * {@code pack(15, 15) == 0xF000F0} (what {@code FULL_BRIGHT} was). If 26.3 changed the order, every lit
 * surface shifts uniformly dim/bright — that is the one thing to eyeball in game after touching this.</p>
 */
public final class BBSLight
{
    /** Block 15, sky 15 — the "fully lit" coordinate the old {@code MAX_LIGHT_COORDINATE} named. */
    public static final int FULL_BRIGHT = 0xF000F0;

    private BBSLight()
    {}

    public static int pack(int block, int sky)
    {
        return (block & 0xF) << 4 | (sky & 0xF) << 20;
    }
}

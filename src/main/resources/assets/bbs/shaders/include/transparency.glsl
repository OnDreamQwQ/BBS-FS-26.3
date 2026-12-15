/* Fragment output shared by the descriptor-driven BBS programs.
 *
 * bbs_write_color() is the single exit point so the transparency convention
 * lives in one place: these programs render into explicit render passes whose
 * target is straight alpha, so the colour is written unchanged.
 */
layout(location = 0) out vec4 fragColor;

void bbs_write_color(vec4 color)
{
    fragColor = color;
}

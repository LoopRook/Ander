// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

/**
 * Shared AGSL pieces ported from ander-fx effects/common.js. Coordinates are pixels with y pointing down, like AGSL
 * fragCoord. Outputs are premultiplied, as AGSL expects.
 */
internal const val ANDER_FX_HEAD =
    """
    uniform float2 uSize;
    uniform float uProgress;
    uniform float uDirection;
    uniform float uRole;
    uniform float uTime;
    uniform float2 uOrigin;
    """

internal const val ANDER_FX_SONG_CHANGE_HEAD =
    """
    uniform shader uCover;
    uniform float2 uSize;
    uniform float uProgress;
    uniform float uDirection;
    uniform float uRole;
    uniform float uStacked;
    uniform float uCalmTop;
    uniform float uCalmHead;
    float4 coverPremul(float2 px) { return float4(uCover.eval(clamp(px, float2(0.5), uSize - 0.5))); }
    float3 cover(float2 px) {
      float4 s = coverPremul(px);
      return s.rgb / max(s.a, 0.0001);
    }
    // A faded part of a cover has no colour to lend: reading one there falls back to the pixel's own colour, not black.
    float3 coverOr(float2 at, float3 own) {
      float4 s = coverPremul(at);
      return mix(own, s.rgb / max(s.a, 0.0001), smoothstep(0.02, 0.15, s.a));
    }
    float ownAlpha(float2 px) { return clamp(coverPremul(px).a, 0.0, 1.0); }
    // MetroLoop: T129 white text sits on a pane from uCalmTop down, and icons above uCalmHead. There an effect's paper, streaks and pale rims may not
    // get brighter than the Live Background's own ceiling, or than the picture itself where that is brighter already.
    // The floor on c is there because pow(0, x) is undefined on some phones' chips.
    float light(float3 c) { return dot(pow(clamp(c, 0.0001, 1.0), float3(2.2)), float3(0.2126, 0.7152, 0.0722)); }
    float3 calm(float3 color, float2 px) {
      float y = px.y + uOffset.y;
      float share = max(smoothstep(uCalmTop - 0.08 * uField.y, uCalmTop, y),
                        1.0 - smoothstep(uCalmHead, uCalmHead + 0.08 * uField.y, y));
      if (share <= 0.0) return color;
      color = clamp(color, 0.0, 1.0);
      float most = max(0.160, light(cover(px)));
      return color * mix(1.0, pow(min(1.0, most / max(light(color), 0.00001)), 1.0 / 2.2), share);
    }
    // Default panes are summed (BlendMode.Plus) inside an offscreen layer, so each layer contributes its own share:
    // new = a * A_new, old = (1 - a) * A_old. For equal A this equals the stacked over-composite and keeps transparent
    // panes and missing covers free of black edges or pops. The old pane uses the 8-bit complement of the new pane's
    // alpha so opaque covers reproduce the old stacked output's rounding within 1/255. A stacked pane (uStacked 1)
    // is opaque and drawn right over the old one, so it keeps the old over-composite: the outgoing cover whole, new by a.
    float4 paneColor(float3 color, float newCoverage, float2 px) {
      float cover = clamp(newCoverage, 0.0, 1.0);
      float a;
      if (uStacked > 0.5) {
        a = ownAlpha(px) * (uRole > 0.5 ? cover : 1.0);
      } else {
        float quantized = floor(cover * 255.0 + 0.5) / 255.0;
        float share = uRole > 0.5 ? cover : 1.0 - quantized;
        a = ownAlpha(px) * share;
      }
      return float4(clamp(calm(color, px), 0.0, 1.0) * a, a);
    }
    """

/**
 * MetroLoop: T129. The song change is one motion over the whole player, so every layer that takes part (the cover card, the
 * full-width art, the background) works in the same field: [uField] is its size and [uOffset] where the layer sits in it.
 * A layer on its own is its own field. Lengths are shares of the field's short side, so a tall field never stretches them.
 */
internal const val ANDER_FX_FIELD =
    """
    uniform float2 uField;
    uniform float2 uOffset;
    float unit() { return min(uField.x, uField.y); }
    """

/** Value noise, 0..1. One call is four hashes and no texture. */
internal const val ANDER_FX_NOISE =
    """
    // Four squares share each corner and each works it out for itself, so all four must get the very same number. A phone's
    // graphics chip may reorder a sum, which rounds fractions differently: the squares then do not meet and hard-edged blocks
    // show. So this only uses whole numbers under 2^24, which are exact in any order. Keep it that way when changing it.
    float scramble(float v) { return mod(v * (v * 14.0 + 337.0) + 985.0, 1024.0); }
    float hash(float2 c) {
      float h = scramble(mod(c.x, 1024.0));
      h = scramble(mod(h + c.y, 1024.0));
      return scramble(mod(h + 944.0, 1024.0)) / 1023.0;
    }
    float noise(float2 p) {
      float2 c = floor(p);
      float2 f = p - c;
      f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
      return mix(mix(hash(c), hash(c + float2(1.0, 0.0)), f.x),
                 mix(hash(c + float2(0.0, 1.0)), hash(c + float2(1.0, 1.0)), f.x), f.y);
    }
    """

/** Distance along the skip: Next runs right to left, Previous left to right. */
internal const val ANDER_FX_SWEEP =
    """
    float along(float2 u) { return uDirection > 0.0 ? 1.0 - u.x : u.x; }
    float travel(float p) {
      float q = 1.0 - p;
      return mix(p, 1.0 - q * q, 0.16) + 0.075 * sin(6.2831853 * p) * step(p, 0.9999);
    }
    """

/** Soft ceiling on luminance so white text keeps its contrast (0.160 gives at least 5:1). */
internal const val ANDER_FX_READABLE =
    """
    const float TURN = 6.2831853;
    float turn(float x) { return mod(x, TURN); }
    float3 readable(float3 c, float2 px) {
      float g = dot(c, float3(0.30, 0.59, 0.11));
      c = max(mix(float3(g), c, 1.0 + 0.45 * smoothstep(0.25, 0.85, g)), float3(0.0));
      float l = dot(pow(c, float3(2.2)), float3(0.2126, 0.7152, 0.0722));
      float x = l / 0.160;
      c *= pow(1.0 + x * x, -0.5 / 2.2);
      return c + float3((hash(floor(px)) - 0.5) / 255.0);
    }
    """

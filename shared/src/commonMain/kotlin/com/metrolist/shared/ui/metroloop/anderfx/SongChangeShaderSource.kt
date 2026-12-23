// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

/**
 * AGSL ports of ander-fx effects/change.js. The same shader runs on both stacked layers: the old cover below with
 * uRole 0 and the new cover above with uRole 1. All shaping has compact support, so progress 0 is exactly the old
 * cover and progress 1 is exactly the new one. Pixels the wave has not reached, or has left behind, return early.
 */
internal val ANDER_FX_WET_INK_SOURCE: String =
    ANDER_FX_FIELD + ANDER_FX_SONG_CHANGE_HEAD + ANDER_FX_NOISE + ANDER_FX_SWEEP +
        """
        float4 effect(float2 px) {
          float2 at = px + uOffset;
          float s = along(at / uField);
          float2 q = float2(s, at.y / unit());
          float front = mix(-0.50, 1.78, travel(uProgress)) - s;
          // The ragged part below never moves the edge by more than 0.335.
          if (front < -0.49) return uRole < 0.5 ? paneColor(cover(px), 0.0, px) : float4(0.0);
          if (front > 0.74) return paneColor(cover(px), 1.0, px);

          // The soaked edge: big tongues, smaller fingers, and paper fibre.
          float2 w = float2(noise(q * 3.0 + 7.0), noise(q * 3.0 + 31.0)) - 0.5;
          float rag = (noise(float2(2.2, 5.5) * q + w * 2.6) - 0.5) * 0.44
                    + (noise(float2(8.0, 17.0) * q + w * 5.0) - 0.5) * 0.18
                    + (noise(q * 46.0) - 0.5) * 0.05;
          float d = front - rag;
          float2 back = float2(uDirection, 0.0);
          float newA = smoothstep(0.0, 0.022, d);

          if (uRole < 0.5) {
            // Old cover: water runs ahead of the ink, drags the picture a little and darkens the paper.
            float damp = smoothstep(-0.15, 0.0, d);
            float3 c = coverOr(px + (back * 0.035 + w * 0.10) * damp * unit(), cover(px));
            return paneColor(mix(c, c * c * 0.86, damp * 0.6), newA, px);
          }

          // New cover: at the edge its colours are still running, further in they have settled into the picture.
          float wet = 1.0 - smoothstep(0.0, 0.40, d);
          float2 run = (back * (0.10 + 0.22 * wet) + float2(0.0, w.y * 0.34)) * wet * wet;
          float3 sharp = cover(px);
          float3 bled = coverOr(px + run * 0.35 * unit(), sharp) * 0.4
                      + coverOr(px + run * 0.80 * unit(), sharp) * 0.35
                      + coverOr(px + (run * 1.25 + w.yx * 0.10 * wet) * unit(), sharp) * 0.25;
          float3 c = mix(sharp, bled, smoothstep(0.0, 0.45, wet));

          // Pigment collects in a thin dark rim right at the edge, and lies thin just behind it.
          float rim = 1.0 - smoothstep(0.0, 0.055, d);
          float thin = smoothstep(0.03, 0.10, d) * (1.0 - smoothstep(0.10, 0.34, d));
          c = mix(c, c * c * 0.72, rim * 0.85);
          c = mix(c, float3(1.0) - (float3(1.0) - c) * 0.72, thin * 0.45);

          return paneColor(c, newA, px);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

internal val ANDER_FX_PRINT_DOTS_SOURCE: String =
    ANDER_FX_FIELD + ANDER_FX_SONG_CHANGE_HEAD + ANDER_FX_SWEEP +
        """
        // One ink plate: a turned grid of dots. Each dot reads the picture once, at its own centre, and its size is the
        // amount of that ink there. Returns 1 where there is ink.
        float waveAt(float2 u) {
          return mix(-0.42, 1.46, travel(uProgress)) - along(u) - 0.09 * sin(u.y * 3.1416) + 0.045;
        }
        float plate(float2 at0, float pitch, float2 rotation, float3 pick, float3 own) {
          float2 g = float2(rotation.x * at0.x + rotation.y * at0.y, rotation.x * at0.y - rotation.y * at0.x) / pitch;
          float2 c = floor(g) + 0.5;
          float2 at = float2(rotation.x * c.x - rotation.y * c.y, rotation.x * c.y + rotation.y * c.x) * pitch;
          float ink = 1.0 - dot(coverOr(at - uOffset, own), pick);
          float size = mix(0.46, 1.0, smoothstep(0.0, 0.26, abs(waveAt(at / uField))));
          // Radius that covers the right share of the cell; the last part closes the corners for full ink.
          float r = (0.564 * sqrt(ink) + 0.16 * ink * ink * ink * ink) * size;
          float soft = 0.9 / pitch;
          return (1.0 - smoothstep(r - soft, r + soft, length(g - c))) * smoothstep(0.02, 0.10, r);
        }
        float4 effect(float2 px) {
          float2 at = px + uOffset;
          float d = waveAt(at / uField);
          float3 pic = cover(px);
          if (abs(d) >= 0.36) return paneColor(pic, step(0.0, d), px);
          // Dots about 1/26 of the field's short side, never finer than 7 pixels.
          float pitch = max(unit() / 26.0, 7.0);
          float3 ink = float3(plate(at, pitch, float2(0.9659, 0.2588), float3(1.0, 0.0, 0.0), pic),
                              plate(at, pitch, float2(0.2588, 0.9659), float3(0.0, 1.0, 0.0), pic),
                              plate(at, pitch, float2(1.0, 0.0), float3(0.0, 0.0, 1.0), pic));
          // The paper keeps a stain of the picture, so a dark cover does not flash white.
          float3 paper = mix(float3(0.965, 0.955, 0.93), pic, 0.42);
          float3 print = paper * (1.0 - ink * float3(0.95, 0.92, 0.90));
          float3 c = mix(print, pic, smoothstep(0.14, 0.36, abs(d)));
          float newA = smoothstep(-0.03, 0.03, d);
          return paneColor(c, newA, px);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

internal val ANDER_FX_THICK_GLASS_SOURCE: String =
    ANDER_FX_FIELD + ANDER_FX_SONG_CHANGE_HEAD + ANDER_FX_SWEEP +
        """
        float4 effect(float2 px) {
          float2 u = (px + uOffset) / uField;
          float s = along(u);
          // The swell is a bowed bar, fatter in the middle, leaning as it travels.
          float bow = sin(u.y * 3.1416);
          float half_ = 0.17 + 0.07 * bow;
          // Start closer to the cover edge and shorten the run a little: the glass answers sooner without changing its shape.
          float front = mix(-0.30, 1.74, travel(uProgress)) + 0.10 * bow + 0.05 * (u.y - 0.5) - 0.06;
          float x = (s - front) / half_;
          // The new cover is transparent ahead of the glass; the old cover is hidden under the new one behind it.
          if (uRole > 0.5 && x >= 0.22) return float4(0.0);
          if (uRole < 0.5 && x <= -0.22) return float4(0.0);
          float inside = 1.0 - step(1.0, abs(x));
          float dome = max(1.0 - x * x, 0.0);

          // Glass: magnifies in the middle, squeezes hard at its edges. Each colour bends by its own amount.
          float3 bend = float3(0.56, 0.64, 0.72) * dome * x * half_;
          float sink = (u.y - 0.5) * dome * 0.16;
          // Behind the glass the cover still rocks a little, then lies still.
          float tail = smoothstep(-3.0, -1.0, x) * (1.0 - step(-1.0, x));
          float rock = sin((x + 1.0) * 5.2) * 0.013 * tail * tail;
          float2 flip = float2(-uDirection, 0.0);
          float2 lift = float2(0.0, -sink);
          float3 own = cover(px);
          float3 c = float3(0.0);
          c.r = coverOr(px + (flip * (rock - bend.r) + lift) * unit(), own).r;
          c.g = coverOr(px + (flip * (rock - bend.g) + lift) * unit(), own).g;
          c.b = coverOr(px + (flip * (rock - bend.b) + lift) * unit(), own).b;

          // Light: the far flank is in shade, the near flank catches two clean streaks, and the bar drops a shadow.
          float edge = pow(abs(x), 6.0) * inside;
          float shade = inside * (0.10 + 0.20 * smoothstep(-0.2, 1.0, x)) + edge * 0.30;
          // At progress 0 the old cover is still exactly the plain old cover; the shadow arrives with the first motion.
          float shadow = (smoothstep(1.75, 1.0, x) * step(1.0, x) + smoothstep(-1.5, -1.0, x) * (1.0 - step(-1.0, x)) * 0.6) * 0.30
                       * smoothstep(0.0, 0.05, uProgress);
          float streak = smoothstep(0.085, 0.0, abs(x + 0.52)) * (0.35 + 0.65 * bow) * 0.75
                       + smoothstep(0.035, 0.0, abs(x - 0.74)) * 0.45
                       + smoothstep(0.30, 0.0, abs(x + 0.50)) * 0.16;
          float ripple = cos((x + 1.0) * 5.2) * 0.07 * tail * tail;
          c = c * (1.0 - shade) * (1.0 - shadow) * (1.0 + ripple);
          c += (float3(1.0) - c) * streak * inside;

          // The covers trade places inside the glass.
          float newA = smoothstep(0.22, -0.22, x);
          return paneColor(c, newA, px);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

internal val ANDER_FX_SOFT_COLOURS_SOURCE: String =
    ANDER_FX_FIELD + ANDER_FX_SONG_CHANGE_HEAD + ANDER_FX_NOISE + ANDER_FX_SWEEP +
        """
        // The picture's colour at one fixed spot of a tilted grid.
        float3 spot(float2 g, float3 own) {
          float2 h = g / 4.2;
          return coverOr(float2(0.809 * h.x - 0.588 * h.y, 0.809 * h.y + 0.588 * h.x) * unit() + 0.5 * uField - uOffset, own);
        }
        float4 effect(float2 px) {
          float2 at = px + uOffset;
          float2 u = at / unit();
          float front = mix(-0.75, 1.75, travel(uProgress)) - along(at / uField);
          // The ragged part below never moves the wave by more than 0.22.
          if (front <= -0.75) return uRole < 0.5 ? paneColor(cover(px), 0.0, px) : float4(0.0);
          if (front >= 0.75) return uRole > 0.5 ? paneColor(cover(px), 1.0, px) : float4(0.0);
          float wx = noise(u * 2.6 + 3.0) - 0.5;
          float d = front - wx * 0.44;
          float newA = smoothstep(-0.17, 0.17, d);
          // Only the pixels around the moving wave need the pools; the plain old and new covers skip the rest.
          if (uRole > 0.5 && newA <= 0.0) return float4(0.0);
          if (uRole < 0.5 && newA >= 1.0) return float4(0.0);
          float near = 1.0 - smoothstep(0.0, 0.52, abs(d));
          if (near <= 0.001) return paneColor(cover(px), newA, px);

          float wy = noise(u * 2.6 + 19.0) - 0.5;
          float2 w = float2(wx, wy);

          // The picture itself slides and stretches before it lets go.
          float2 back = float2(uDirection, 0.0);
          float2 slide = (back * 0.16 * -sign(uRole - 0.5) + w * 0.55) * near * near;
          float3 own = cover(px);
          float3 pic = coverOr(px + slide * unit(), own);

          // Pools: nine fixed spots of the picture on a grid that the wave twists. Only single colours are read, never a bent
          // copy of the picture, so no detail shows through like glass. The quadratic B-spline weights carry both colour
          // and slope across the cells, so no blocks show either.
          float2 v = (at - 0.5 * uField) / unit() + w * float2(1.0, 1.3) * near + w.yx * 0.30 + back * d * 0.22;
          float2 g = float2(0.809 * v.x + 0.588 * v.y, 0.809 * v.y - 0.588 * v.x) * 4.2;
          float2 c = floor(g + 0.5);
          float2 f = g - c;
          float2 lo = 0.5 * (0.5 - f) * (0.5 - f);
          float2 mid = 0.75 - f * f;
          float2 hi = 0.5 * (0.5 + f) * (0.5 + f);
          float3 r0 = spot(c + float2(-1.0, -1.0), own) * lo.x + spot(c + float2(0.0, -1.0), own) * mid.x
                    + spot(c + float2(1.0, -1.0), own) * hi.x;
          float3 r1 = spot(c + float2(-1.0, 0.0), own) * lo.x + spot(c, own) * mid.x + spot(c + float2(1.0, 0.0), own) * hi.x;
          float3 r2 = spot(c + float2(-1.0, 1.0), own) * lo.x + spot(c + float2(0.0, 1.0), own) * mid.x
                    + spot(c + float2(1.0, 1.0), own) * hi.x;
          float3 pool = r0 * lo.y + r1 * mid.y + r2 * hi.y;
          float grey = dot(pool, float3(0.3, 0.55, 0.15));
          pool = clamp(mix(float3(grey), pool, 1.12), float3(0.0), float3(1.0));

          float3 col = mix(pic, pool, smoothstep(0.05, 0.62, near));
          // A breath of light rides the crest; on white it turns to a breath of shade.
          float crest = near * near * near;
          col = mix(col, col * 0.80 + 0.20 * (1.0 - grey), crest * 0.7);
          // Fine dither against bands in the soft colour pools.
          float dither = (hash(floor(px)) - 0.5) / 255.0;
          col = clamp(col + float3(dither), float3(0.0), float3(1.0));
          return paneColor(col, newA, px);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

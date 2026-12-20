// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
// Flow is ported from the owner's own Flow in Vellum (MPL-2.0), via ander-fx reference/vellum-flow.js.
// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
// If a copy of the MPL was not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
package com.metrolist.shared.ui.metroloop.anderfx

/**
 * AGSL ports of ander-fx effects/background.js. Every look ends in readable(), which keeps brightness under a fixed
 * ceiling so white text above has enough contrast whatever the cover's colours are.
 */
private const val BACKGROUND_HEAD =
    """
    uniform float2 uSize;
    uniform float uTime;
    layout(color) uniform half4 uColor0;
    layout(color) uniform half4 uColor1;
    layout(color) uniform half4 uColor2;
    layout(color) uniform half4 uColor3;
    """

private const val COLOR_HELPERS =
    """
    float3 color0() { return float3(uColor0.rgb); }
    float3 color1() { return float3(uColor1.rgb); }
    float3 color2() { return float3(uColor2.rgb); }
    float3 color3() { return float3(uColor3.rgb); }
    """

internal val ANDER_FX_FLOW_SOURCE: String =
    BACKGROUND_HEAD + ANDER_FX_NOISE + ANDER_FX_READABLE + COLOR_HELPERS +
        """
        // MPL-2.0: This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
        // If a copy of the MPL was not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
        //
        // Port of Vellum's Flow at its defaults (warp 0.6, swirl 0.1, pace 0.5, seed 0), except scale:
        // 0.2 instead of 0.5, so that a tall narrow phone shows as many folds as a wide page does.
        // Stop 0 (the canvas) is a deep shade of the cover's own colours; stops 1..4 are the four colours.
        float2 rotateBy(float a, float2 v) {
          float c = cos(a);
          float s = sin(a);
          return float2(c * v.x - s * v.y, s * v.x + c * v.y);
        }
        float2 flowShear(float2 q, float angle, float freq, float amp, float phase) {
          float2 dir = float2(cos(angle), sin(angle));
          return q + amp * sin(dot(dir, q) * freq + phase) * float2(-dir.y, dir.x);
        }
        float2 flowHook(float2 q, float2 pivot, float radius, float strength) {
          float2 d = q - pivot;
          return pivot + rotateBy(strength * exp(-dot(d, d) / (radius * radius)), d);
        }
        // Flow's order for four colours: evens, then odds.
        float3 stopAt(float k) {
          if (k < 0.5) return color0();
          if (k < 1.5) return color2();
          if (k < 2.5) return color1();
          return color3();
        }
        float4 effect(float2 px) {
          float tau = uTime * 0.5 * 0.90;
          float2 q = (px - 0.5 * uSize) / uSize.y / 0.752;

          float a1 = 0.42 + turn(tau * 0.104);
          q = flowShear(q, a1, 2.05, 0.64, turn(tau * 0.49));
          float2 piv1 = float2(0.54 * sin(turn(tau * 0.29) + 0.5), 0.35 * cos(turn(tau * 0.22) + 1.2));
          q = flowHook(q, piv1, 0.66, 2.015 * (0.82 + 0.18 * sin(turn(tau * 0.19))));
          float a2 = a1 + 1.28 + 0.34 * sin(turn(tau * 0.13));
          q = flowShear(q, a2, 2.48, 0.52, turn(-tau * 0.44) + 1.8);
          float2 piv2 = float2(-0.56 * cos(turn(tau * 0.25) + 2.1), -0.37 * sin(turn(tau * 0.20) + 0.4));
          q = flowHook(q, piv2, 0.70, -1.575 * (0.80 + 0.20 * cos(turn(tau * 0.16))));
          float a3 = a2 + 1.10 + 0.22 * cos(turn(tau * 0.12));
          q = flowShear(q, a3, 2.85, 0.16, turn(tau * 0.35) + 3.4);

          float2 m = rotateBy(0.28 + turn(tau * 0.058), q);

          // Four colours: Flow's own formulas for count = 4, worked out.
          float bandCoord = dot(m, float2(0.84, -0.54)) * 2.045
                          + 0.38 * sin(dot(m, float2(0.54, 0.84)) * 1.45 + turn(tau * 0.28))
                          + mod(tau * 0.355, 4.0);
          float wrapped = mod(bandCoord, 4.0);
          // A hair under zero rounds up to 4 itself, which is the first colour again.
          if (wrapped >= 4.0) wrapped = 0.0;
          float sA = floor(wrapped);
          float f = smoothstep(0.16, 0.84, wrapped - sA);
          float3 band = mix(stopAt(sA), stopAt(mod(sA + 1.0, 4.0)), f);

          // The canvas folds in between. Its share is 0.30, between Flow's light (0.70) and full-colour (0) settings.
          float canvasPhase = dot(m, float2(2.38, 2.58))
                            + 0.46 * sin(dot(m, float2(-1.60, 1.30)) + turn(tau * 0.27)) - turn(tau * 0.32);
          float wave = 0.5 + 0.5 * sin(canvasPhase + 0.52 * sin(canvasPhase));
          float cut = mix(-0.14, 0.74, 0.30);
          float ink = smoothstep(cut - 0.16, cut + 0.30, wave);
          float3 canvas = (color0() + color1() + color2() + color3()) * 0.25 * 0.26;
          return float4(readable(mix(canvas, band, ink), px), 1.0);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

internal val ANDER_FX_CREAM_SOURCE: String =
    BACKGROUND_HEAD + ANDER_FX_NOISE + ANDER_FX_READABLE + COLOR_HELPERS +
        """
        // The plane is a tray of slow eddies. Each step carries the point a little way round the eddy it is in, then turns and
        // shrinks the tray. Being carried through eddies inside eddies is what winds the colours into curls.
        float2 carry(float2 p, float step_, float phase) {
          float2 a = p + float2(phase, 1.7 - phase * 0.6);
          return p + step_ * float2(sin(a.x) * cos(a.y), -cos(a.x) * sin(a.y));
        }
        float4 effect(float2 px) {
          float2 p = (px - 0.5 * uSize) / uSize.y * 5.2;
          float t = uTime;
          // Big eddies: five short steps round the same eddy, quick near its heart and slow at its rim, wind a curl.
          float f1 = turn(t * 0.110);
          float f2 = 2.0 + turn(t * -0.131);
          p = float2(0.866 * p.x + 0.5 * p.y, 0.866 * p.y - 0.5 * p.x) + 0.35 * float2(sin(p.y * 0.9 + f2), cos(p.x * 0.8 + f1));
          p = carry(p, 0.72, f1);
          p = carry(p, 0.72, f1);
          p = carry(p, 0.72, f1);
          p = carry(p, 0.72, f1);
          p = carry(p, 0.72, f1);
          // Smaller ones, turned by 63 degrees, fray its arms.
          p = float2(0.60 * p.x - 1.176 * p.y, 1.176 * p.x + 0.60 * p.y);
          p = carry(p, 0.42, f2);
          p = carry(p, 0.42, f2);

          // Where the point came from decides its colour.
          float u = 0.5 + 0.5 * sin(p.x * 0.62 + turn(t * 0.09));
          float v = 0.5 + 0.5 * sin(p.y * 0.62 - turn(t * 0.07) + 1.0);
          u = smoothstep(0.15, 0.85, u);
          v = smoothstep(0.15, 0.85, v);
          float3 c = mix(mix(color0(), color1(), u), mix(color3(), color2(), u), v);
          // Deep coffee between the colours gives the curls their shape.
          float deep = 0.5 + 0.5 * sin((p.x + p.y) * 0.62 + 0.6);
          c *= mix(0.22, 1.10, smoothstep(0.05, 0.80, deep));
          return float4(readable(c, px), 1.0);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

internal val ANDER_FX_TWIN_WHIRL_SOURCE: String =
    BACKGROUND_HEAD + ANDER_FX_NOISE + ANDER_FX_READABLE + COLOR_HELPERS +
        """
        // Two wandering centres. The turn and the (log) distance seen from each one, subtracted, form a flow that leaves one
        // centre in a spiral and winds into the other. The turn is only used in whole multiples, so there is no seam.
        float4 effect(float2 px) {
          float2 z = (px - 0.5 * uSize) / uSize.y;
          float t = uTime;
          // A slow sway so that the arms are never perfect curves.
          z += 0.055 * float2(sin(z.y * 7.0 + turn(t * 0.21)), sin(z.x * 8.0 - turn(t * 0.17) + 2.0));
          float2 a = float2(0.13 * sin(turn(t * 0.083)), -0.25 + 0.10 * cos(turn(t * 0.061)));
          float2 b = float2(-0.15 * sin(turn(t * 0.071) + 1.1), 0.27 + 0.09 * sin(turn(t * 0.053)));
          float2 u = z - a;
          float2 v = z - b;
          float ru = dot(u, u);
          float rv = dot(v, v);
          float far = 0.5 * (log(ru + 0.0010) - log(rv + 0.0010));
          float round_ = atan(u.y, u.x) - atan(v.y, v.x);

          float flow = round_ + far * 1.95 + turn(t * 0.24);
          float fold = round_ - far * 0.85 - turn(t * 0.15) + 1.3;
          float k = mod(flow / TURN, 1.0) * 4.0;
          // A hair under zero rounds up to 4 itself, which is the first colour again.
          if (k >= 4.0) k = 0.0;
          float i = floor(k);
          float f = smoothstep(0.10, 0.90, k - i);
          float3 c = float3(0.0);
          if (i < 0.5) c = mix(color0(), color1(), f);
          else if (i < 1.5) c = mix(color1(), color2(), f);
          else if (i < 2.5) c = mix(color2(), color3(), f);
          else c = mix(color3(), color0(), f);
          float light = 0.5 + 0.5 * sin(fold + 0.6 * sin(flow));
          c *= mix(0.20, 1.10, smoothstep(0.0, 0.85, light));
          // At each very centre the arms melt into one calm colour, so nothing pinches to a point.
          float eye = smoothstep(0.0, 0.0026, ru) * smoothstep(0.0, 0.0026, rv);
          float3 deep = (color0() + color1() + color2() + color3()) * 0.14;
          return float4(readable(mix(deep, c, eye), px), 1.0);
        }
        half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
        """.trimIndent()

// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx round 4
package com.metrolist.shared.ui.metroloop.anderfx

/**
 * Mist: the cover itself, blurred widely and drifting slowly. It is drawn behind the full-width art, which dissolves into it;
 * below the art the picture is mirrored, so it carries straight on from what was above. Colours are darkened for white text
 * from the title down, or everywhere while no art is shown (uOpen 1: lyrics open, or Immersive off).
 * The uBlur pictures are the same cover, each blurred more than the last.
 */
internal const val ANDER_FX_MIST_SOURCE: String =
    """
    uniform shader uBlur0;
    uniform shader uBlur1;
    uniform shader uBlur2;
    uniform shader uBlur3;
    uniform float2 uSize;
    uniform float uTime;
    uniform float uArtH;
    uniform float uTitle;
    uniform float uOpen;
    uniform float uAlpha;
    uniform float2 uCrop;
    uniform float2 uLead;
    uniform float uColourful;
    uniform float uTint;
    const float GRID = 96.0;
    """ + ANDER_FX_NOISE + ANDER_FX_READABLE +
        """
        float3 oklabToSrgb(float3 v) {
          float l = v.x + 0.3963377774 * v.y + 0.2158037573 * v.z;
          float m = v.x - 0.1055613458 * v.y - 0.0638541728 * v.z;
          float s = v.x - 0.0894841775 * v.y - 1.2914855480 * v.z;
          l = l * l * l;
          m = m * m * m;
          s = s * s * s;
          float3 lin = clamp(float3(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
                                    -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
                                    -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s), 0.0, 1.0);
          float3 c = mix(1.055 * pow(lin, float3(1.0 / 2.4)) - 0.055, 12.92 * lin, step(lin, float3(0.0031308)));
          return clamp(c, 0.0, 1.0);
        }
        float3 srgbToOklab(float3 c) {
          c = clamp(c, 0.0, 1.0);
          float3 lin = mix(c / 12.92, pow((c + 0.055) / 1.055, float3(2.4)), step(float3(0.04045), c));
          float l = pow(max(dot(lin, float3(0.4122214708, 0.5363325363, 0.0514459929)), 0.0), 1.0 / 3.0);
          float m = pow(max(dot(lin, float3(0.2119034982, 0.6806995451, 0.1073969566)), 0.0), 1.0 / 3.0);
          float s = pow(max(dot(lin, float3(0.0883024619, 0.2817188376, 0.6299787005)), 0.0), 1.0 / 3.0);
          return float3(0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s);
        }
        float2 fold(float2 v) { return (1.0 - abs(mod(v, 2.0) - 1.0)) * GRID; }
        float3 soft(float2 v, float wide) {
          v = fold(v);
          return mix(float3(uBlur2.eval(v).rgb), float3(uBlur3.eval(v).rgb), wide * 0.75);
        }
        // Richer, then darkened for white text. Where opposite colours cancel to mud the cover's main colour steps in, orange
        // leans to rust and yellow to green, and brightness is pressed softly under the limit. A mostly white or grey cover
        // (uTint 0) stays grey: its few colours are neither spread nor strengthened much.
        float3 underText(float3 c, float m) {
          float3 lab = srgbToOklab(c);
          float lc = max(length(uLead), 0.001);
          float mud = (1.0 - smoothstep(0.10, 0.85, length(lab.yz) / lc)) * uColourful * uTint * smoothstep(0.30, 0.55, lab.x);
          lab.yz = mix(lab.yz, uLead, mud * m);
          float C = length(lab.yz);
          if (C > 0.0001) {
            float h = degrees(atan(lab.z, lab.y));
            float warm = smoothstep(16.0, 48.0, h) * (1.0 - smoothstep(48.0, 74.0, h));
            float yellow = smoothstep(70.0, 92.0, h) * (1.0 - smoothstep(98.0, 140.0, h));
            float gain = 1.0 + m * mix(0.35, 1.0, uTint) * (0.35 + 1.25 * (1.0 - smoothstep(0.015, 0.13, C)));
            float a = radians(h + (22.0 * yellow - 13.0 * warm) * m);
            lab.yz = min(C * gain, 0.20) * float2(cos(a), sin(a));
          }
          float3 o = oklabToSrgb(lab);
          float dl = dot(pow(o, float3(2.2)), float3(0.2126, 0.7152, 0.0722));
          float to = 0.160 * (1.0 - exp(-dl / 0.160 * 1.15));
          return o * pow(mix(dl, min(to, dl), m) / max(dl, 0.00001), 1.0 / 2.2);
        }
        half4 main(float2 px) {
          float2 uv = float2(px.x / uSize.x, px.y / uArtH);
          float2 q = 0.5 + (uv - 0.5) * uCrop;
          float3 c;
          if (px.y <= uArtH) {
            float w = max(clamp((uv.y - 0.70) / 0.30, 0.0, 1.0), uOpen);
            float2 b = clamp(q, 0.002, 0.998) * GRID;
            c = mix(mix(float3(uBlur0.eval(b).rgb), float3(uBlur1.eval(b).rgb), smoothstep(0.05, 0.6, w)),
                    float3(uBlur2.eval(b).rgb), smoothstep(0.4, 1.0, w));
          } else {
            float t = uTime;
            float depth = (px.y - uArtH) / max(uSize.y - uArtH, 1.0);
            // Two slow waves push the mirrored picture about. No push at the art's edge, so it joins the cover exactly.
            float free = smoothstep(0.0, 0.55, depth);
            float2 push = float2(sin(uv.y * 5.0 + turn(t * 0.061) + 0.6) + 0.6 * sin(uv.x * 4.0 - turn(t * 0.043)),
                                 cos(uv.x * 4.6 - turn(t * 0.053) + 1.1) + 0.6 * sin(uv.y * 3.4 + turn(t * 0.037)));
            c = soft(q + push * free * 0.08, smoothstep(0.0, 0.35, depth));
            // A second, larger and slowly turning copy drifts through, so colours from the whole cover come and go.
            float ang = turn(t * 0.012) + 2.2;
            float2 r = float2(uv.x - 0.5, uv.y - 1.35);
            float2 far = 0.5 + 0.70 * float2(r.x * cos(ang) - r.y * sin(ang), r.x * sin(ang) + r.y * cos(ang)) + push.yx * 0.07;
            float veil = 0.5 + 0.5 * sin(uv.x * 2.6 + uv.y * 2.1 + turn(t * 0.047) + push.x * 0.5);
            c = mix(c, soft(far, 1.0), free * 0.38);
            c *= 1.0 - 0.22 * free * (1.0 - veil);
          }
          // Fully dark where the title starts (uTitle), so white text is readable on a white cover too.
          float m = max(smoothstep(min(0.30 * uSize.y, 0.5 * uTitle), uTitle, px.y), uOpen);
          if (m > 0.0) c = underText(c, m);
          c = clamp(c + (hash(floor(px)) - 0.5) / 255.0, 0.0, 1.0);
          return half4(float4(c * uAlpha, uAlpha));
        }
        """

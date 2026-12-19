// MetroLoop (Metrolist fork), GPL-3.0. Own effect, ported from ander-fx
package com.metrolist.shared.ui.metroloop.anderfx

/** AGSL port of the Bloom flourish from ander-fx effects/open.js. Pure function of progress, premultiplied output. */
internal val ANDER_FX_BLOOM_SOURCE: String =
    """
    uniform float2 uSize;
    uniform float uProgress;
    uniform float2 uOrigin;
    layout(color) uniform half4 uColorA;
    layout(color) uniform half4 uColorB;

    // One ring of soft petals: n petals, opened to size, turned by turn.
    float petals(float th, float r, float n, float size, float turn) {
      float lobe = 0.5 + 0.5 * cos(n * (th + turn));
      float edge = size * (0.50 + 0.50 * sqrt(lobe));
      float x = r / max(edge, 0.001);
      float body = 1.0 - smoothstep(0.30, 1.0, x);
      return body * (0.35 + 0.65 * smoothstep(0.0, 0.9, x));
    }
    float4 effect(float2 px) {
      float2 v = (px - uOrigin) / uSize.y;
      float r = length(v);
      float th = atan(v.y, v.x);
      float p = uProgress;
      float life = smoothstep(0.0, 0.12, p) * (1.0 - smoothstep(0.42, 1.0, p));
      float open = 1.0 - (1.0 - p) * (1.0 - p);

      float turn = 0.9 * p + r * 1.1;
      float back  = petals(th, r, 7.0, 0.10 + 1.18 * open, turn);
      float mid   = petals(th, r, 6.0, 0.07 + 0.86 * open, 0.5 - turn * 1.2);
      float front = petals(th, r, 5.0, 0.05 + 0.56 * open, 1.3 + turn * 1.5);
      float heart = 1.0 - smoothstep(0.0, 0.10 + 0.26 * open, r);

      // Petals lie over each other instead of adding up, so the two colours stay themselves.
      float4 c = float4(float3(uColorA.rgb), 1.0) * back * 0.62;
      c = mix(c, float4(float3(uColorB.rgb), 1.0) * 0.80, mid * 0.80);
      c = mix(c, float4(mix(float3(uColorA.rgb), float3(1.0), 0.18), 1.0) * 0.92, front * 0.80);
      c = mix(c, float4(mix(float3(uColorB.rgb), float3(1.0), 0.55), 1.0), heart * heart * 0.75);
      return c * life * 0.82;
    }
    half4 main(float2 fragCoord) { return half4(effect(fragCoord)); }
    """.trimIndent()

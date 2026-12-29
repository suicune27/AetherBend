package com.example.game

import android.opengl.GLES30
import android.util.Log

object GlShaders {
    // 1. Real-time Directional Shadow Map Pass
    const val SHADOW_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        uniform mat4 uLightMVP;
        void main() {
            gl_Position = uLightMVP * vec4(aPos, 1.0);
        }
    """

    const val SHADOW_FRAG = """#version 300 es
        precision mediump float;
        void main() {
        }
    """

    // 1b. Classic Anime Inverted-Hull Sumi-e Ink Outline Pass (Hinokami Chronicles style!)
    const val OUTLINE_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        uniform mat4 uVP;
        uniform mat4 uModel;
        uniform float uOutlineWidth;
        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            vec3 worldN = normalize(transpose(inverse(mat3(uModel))) * aNormal);
            world.xyz += worldN * uOutlineWidth;
            gl_Position = uVP * world;
        }
    """

    const val OUTLINE_FRAG = """#version 300 es
        precision mediump float;
        uniform vec3 uOutlineColor;
        out vec4 fragColor;
        void main() {
            fragColor = vec4(uOutlineColor, 1.0);
        }
    """

    // 2. Unified Demon Slayer NPR Shader: Ukiyo-e Cel-Shading + Sumi-e Cross-Hatching + 6-Light Elemental Lighting
    const val LIT_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform mat4 uLightSpaceMatrix;
        out vec3 vNormal;
        out vec3 vWorldPos;
        out vec4 vLightSpacePos;
        out vec3 vLocalPos;
        void main() {
            vLocalPos = aPos;
            vec4 world = uModel * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(transpose(inverse(mat3(uModel))) * aNormal);
            vLightSpacePos = uLightSpaceMatrix * world;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val LIT_FRAG = """#version 300 es
        precision mediump float;
        in vec3 vNormal;
        in vec3 vWorldPos;
        in vec4 vLightSpacePos;
        in vec3 vLocalPos;

        uniform vec4 uColor;
        uniform vec3 uEmissive;
        uniform vec2 uMaterial; // x = metallic (0..1), y = roughness (0.06..1)
        uniform vec3 uLightDir;
        uniform vec3 uCameraPos;
        uniform float uFogDensity;
        uniform vec3 uFogColor;
        uniform vec3 uGlowPos;
        uniform vec3 uGlowColor;
        uniform float uGlowIntensity;
        uniform float uTime;
        uniform sampler2D uShadowMap;
        uniform float uHasShadows;
        // 0 = smooth character skin/cloth, 1 = carved ashlar stone blocks, 2 = brushed gold/metal, 3 = carved wood
        uniform float uSurfaceMode;

        // Multi-point dynamic lighting for active elemental projectiles & walls (up to 6 live lights)
        uniform int uProjLightCount;
        uniform vec3 uProjLightPos[6];
        uniform vec3 uProjLightColor[6];
        uniform float uProjLightIntensity[6];

        // -1 = PBR Three-Point + IBL temple/fighters, 0 = Fire Sculpt, 1 = Ice/Water Sculpt, 2 = Rock Sculpt, 3 = Wind Sculpt
        uniform float uToonStyle;
        // 0 = Sky Temple, 1 = Frost Peak Sanctuary, 2 = Volcanic Magma Forge
        uniform float uArenaTheme;

        out vec4 fragColor;

        const float PI = 3.14159265;

        float hash21(vec2 p) {
            p = fract(p * vec2(127.1, 311.7));
            p += dot(p, p + 34.5);
            return fract(p.x * p.y);
        }

        float ignHash(vec2 pixel) {
            return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
        }

        float valueNoise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        float fbm2(vec2 p) {
            float v = 0.0;
            float a = 0.5;
            for (int i = 0; i < 3; i++) {
                v += a * valueNoise(p);
                p *= 2.15;
                a *= 0.5;
            }
            return v;
        }

        // 16-tap Rotated Vogel-Disk Soft Shadow PCF (2048x2048 shadow map)
        float sampleShadow(vec4 lightPos, vec3 N, vec3 L) {
            if (uHasShadows < 0.5) return 0.0;
            vec3 proj = lightPos.xyz / max(lightPos.w, 0.0001);
            proj = proj * 0.5 + 0.5;
            if (proj.z > 0.998 || proj.x < 0.002 || proj.x > 0.998 || proj.y < 0.002 || proj.y > 0.998) {
                return 0.0;
            }
            float ndl = max(dot(N, L), 0.0);
            float bias = max(0.0026 * (1.0 - ndl), 0.00085);
            vec2 texelSize = vec2(1.0 / 2048.0);
            float rotAngle = ignHash(gl_FragCoord.xy) * 6.2831853;
            float cs = cos(rotAngle);
            float sn = sin(rotAngle);
            mat2 rotM = mat2(cs, -sn, sn, cs);

            float spread = 2.85;
            float shadowAcc = 0.0;
            for (int i = 0; i < 16; i++) {
                float fi = float(i);
                float r = sqrt((fi + 0.5) / 16.0);
                float theta = fi * 2.3999632; // Golden angle
                vec2 disk = rotM * (vec2(cos(theta), sin(theta)) * r * spread);
                float closest = texture(uShadowMap, proj.xy + disk * texelSize).r;
                shadowAcc += (proj.z - bias > closest) ? 1.0 : 0.0;
            }
            float edgeFade = smoothstep(0.0, 0.04, proj.x) * (1.0 - smoothstep(0.96, 1.0, proj.x))
                           * smoothstep(0.0, 0.04, proj.y) * (1.0 - smoothstep(0.96, 1.0, proj.y));
            return (shadowAcc / 16.0) * edgeFade;
        }

        // Analytic Sky-Dome Image-Based Lighting parameterized per 3D Arena Theme
        vec3 evalSkyEnv(vec3 dir, float rough) {
            vec3 d = normalize(dir);
            float h = clamp(d.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 groundBounce;
            vec3 horizonWarm;
            vec3 midTint;
            vec3 zenithCol;
            vec3 sunTint;
            vec3 fillTint;
            vec3 avgSky;

            if (uArenaTheme > 0.5 && uArenaTheme < 1.5) {
                // Frost Peak Aurora IBL
                groundBounce = vec3(0.055, 0.105, 0.165);
                horizonWarm = vec3(0.18, 0.56, 0.72);
                midTint = vec3(0.08, 0.34, 0.44);
                zenithCol = vec3(0.025, 0.075, 0.19);
                sunTint = vec3(0.78, 1.25, 1.55);
                fillTint = vec3(0.24, 0.85, 0.72);
                avgSky = vec3(0.14, 0.24, 0.34);
            } else if (uArenaTheme >= 1.5) {
                // Volcanic Magma Forge IBL
                groundBounce = vec3(0.32, 0.08, 0.025);
                horizonWarm = vec3(0.76, 0.22, 0.06);
                midTint = vec3(0.28, 0.08, 0.09);
                zenithCol = vec3(0.06, 0.035, 0.055);
                sunTint = vec3(1.65, 0.68, 0.22);
                fillTint = vec3(0.55, 0.18, 0.09);
                avgSky = vec3(0.24, 0.10, 0.08);
            } else {
                // Twilight Sky Temple IBL
                groundBounce = vec3(0.032, 0.030, 0.055);
                horizonWarm = vec3(0.58, 0.20, 0.11);
                midTint = vec3(0.20, 0.11, 0.25);
                zenithCol = vec3(0.042, 0.072, 0.19);
                sunTint = vec3(1.45, 0.74, 0.32);
                fillTint = vec3(0.22, 0.36, 0.68);
                avgSky = vec3(0.18, 0.14, 0.22);
            }

            vec3 sky = mix(groundBounce, horizonWarm, smoothstep(0.32, 0.50, h));
            sky = mix(sky, midTint, smoothstep(0.50, 0.64, h));
            sky = mix(sky, zenithCol, smoothstep(0.62, 0.94, h));

            vec3 sunDir = normalize(vec3(-0.55, 0.21, -0.80));
            float sunDot = max(dot(d, sunDir), 0.0);
            float sunPow = mix(46.0, 3.5, rough * rough);
            float sunGain = mix(1.85, 0.30, rough);
            sky += sunTint * pow(max(sunDot, 0.0001), sunPow) * sunGain;

            vec3 fillSkyDir = normalize(vec3(0.64, 0.36, 0.56));
            float fillDot = max(dot(d, fillSkyDir), 0.0);
            sky += fillTint * pow(max(fillDot, 0.0001), 3.0) * 0.38;

            return mix(sky, avgSky, rough * rough * 0.45);
        }

        vec3 evalSkyIrradiance(vec3 N) {
            float up = N.y * 0.5 + 0.5;
            vec3 groundIrr;
            vec3 horizonIrr;
            vec3 zenithIrr;
            vec3 biasTint;
            if (uArenaTheme > 0.5 && uArenaTheme < 1.5) {
                groundIrr = vec3(0.09, 0.14, 0.22);
                horizonIrr = vec3(0.16, 0.32, 0.42);
                zenithIrr = vec3(0.09, 0.22, 0.36);
                biasTint = vec3(0.14, 0.32, 0.40);
            } else if (uArenaTheme >= 1.5) {
                groundIrr = vec3(0.28, 0.08, 0.03);
                horizonIrr = vec3(0.36, 0.14, 0.06);
                zenithIrr = vec3(0.11, 0.06, 0.09);
                biasTint = vec3(0.36, 0.13, 0.04);
            } else {
                groundIrr = vec3(0.048, 0.042, 0.068);
                horizonIrr = vec3(0.26, 0.15, 0.17);
                zenithIrr = vec3(0.085, 0.125, 0.26);
                biasTint = vec3(0.24, 0.11, 0.05);
            }
            vec3 irr = mix(groundIrr, horizonIrr, smoothstep(0.15, 0.55, up));
            irr = mix(irr, zenithIrr, smoothstep(0.52, 0.95, up));
            vec3 sunDir = normalize(vec3(-0.55, 0.21, -0.80));
            float sunBias = max(dot(N, sunDir) * 0.5 + 0.5, 0.0);
            irr += biasTint * sunBias * sunBias * 0.65;
            return irr;
        }

        // Cook-Torrance GGX Specular Microfacet BRDF
        float distGGX(float ndh, float rough) {
            float a = rough * rough;
            float a2 = a * a;
            float denom = (ndh * ndh) * (a2 - 1.0) + 1.0;
            return a2 / max(PI * denom * denom, 0.0001);
        }

        float geomSchlick(float ndx, float rough) {
            float r = rough + 1.0;
            float k = (r * r) * 0.125;
            return ndx / max(ndx * (1.0 - k) + k, 0.0001);
        }

        vec3 fresnelSchlick(float cosTheta, vec3 F0) {
            return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
        }

        vec3 fresnelSchlickRough(float cosTheta, vec3 F0, float rough) {
            return F0 + (max(vec3(1.0 - rough), F0) - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
        }

        vec3 evalDirectLight(vec3 N, vec3 V, vec3 L, vec3 radiance, vec3 linearAlbedo, float metallic, float rough, vec3 F0) {
            float ndl = max(dot(N, L), 0.0);
            if (ndl <= 0.0001) return vec3(0.0);
            vec3 H = normalize(V + L);
            float ndv = max(dot(N, V), 0.001);
            float ndh = max(dot(N, H), 0.0);
            float hdv = max(dot(H, V), 0.0);

            float D = distGGX(ndh, rough);
            float G = geomSchlick(ndv, rough) * geomSchlick(ndl, rough);
            vec3 F = fresnelSchlick(hdv, F0);

            vec3 spec = (D * G * F) / max(4.0 * ndv * ndl, 0.001);
            vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
            return (kD * linearAlbedo / PI + spec) * radiance * ndl;
        }

        // Procedural Ashlar Stone Block Height & Mortar Mask (used for color + bump normal relief)
        float stoneBlockHeight(vec2 uv, out float blockId, out float mortarMask) {
            vec2 scaled = vec2(uv.x * 1.15, uv.y * 2.10);
            float rowIdx = floor(scaled.y);
            scaled.x += mod(rowIdx, 2.0) * 0.5;
            vec2 cellId = floor(scaled);
            vec2 cellUv = fract(scaled);
            blockId = hash21(cellId);

            // Beveled ashlar stone block margins + recessed mortar channel
            float edgeX = min(cellUv.x, 1.0 - cellUv.x);
            float edgeY = min(cellUv.y, 1.0 - cellUv.y);
            float mortarX = smoothstep(0.018, 0.048, edgeX);
            float mortarY = smoothstep(0.028, 0.072, edgeY);
            mortarMask = mortarX * mortarY;

            float bevelX = smoothstep(0.040, 0.120, edgeX);
            float bevelY = smoothstep(0.062, 0.165, edgeY);
            float blockFace = bevelX * bevelY;

            // Fine chiseled mineral pores & subtle weathering grain
            float mineral = fbm2(uv * 3.4 + blockId * 7.1) * 0.65 + valueNoise(uv * 11.5) * 0.35;
            return mortarMask * (0.28 + 0.52 * blockFace) + mineral * 0.22;
        }

        // Sculpted Real Elemental Shaders (Fire, Ice, Rock, Wind) with Three-Point + IBL + Soft Shadow grounding
        vec4 shadeAnimeElement(vec3 N, vec3 V, vec3 L, float style) {
            float ndv = max(dot(N, V), 0.0);
            float ndl = max(dot(N, L), 0.0);
            vec3 Lfill = normalize(vec3(0.64, 0.36, 0.56));
            vec3 Lrim = normalize(vec3(0.32, 0.44, 0.84));
            float hNorm = clamp(vLocalPos.y + 0.5, 0.0, 1.0); // 0 = base, 1 = tip

            vec3 outCol = uColor.rgb;
            float outAlpha = uColor.a;

            if (style < 0.5) {
                // SCULPTED LIVING FIRE: volumetric core-to-ember gradient, roaring animated tongues, luminous silhouette!
                vec2 fuv = vec2(vWorldPos.x * 1.9 + vWorldPos.z * 1.9, vWorldPos.y * 2.1 - uTime * 6.0);
                float n = fbm2(fuv);
                float lick = fbm2(vec2(fuv.x * 3.2 + sin(uTime * 3.4) * 0.35, fuv.y * 1.5 - uTime * 4.8));
                float curl = sin(vWorldPos.x * 4.4 - vWorldPos.y * 3.2 - uTime * 8.6 + n * 4.6) * 0.5 + 0.5;
                float facingCore = pow(ndv, 0.65);

                float baseSolid = 1.0 - smoothstep(0.20, 0.56, hNorm);
                float heat = clamp((1.0 - hNorm * 0.72) * 0.68 + n * 0.36 + lick * 0.26 + curl * 0.14 + facingCore * 0.18 - 0.12, 0.0, 1.25);

                vec3 sootInk = vec3(0.08, 0.012, 0.014);
                vec3 deepCrimson = vec3(0.46, 0.028, 0.012);
                vec3 roaringRed = vec3(1.02, 0.14, 0.018);
                vec3 blazeOrange = vec3(1.38, 0.48, 0.04);
                vec3 hotAmber = vec3(1.62, 0.92, 0.18);
                vec3 whiteCore = vec3(1.88, 1.46, 0.62);

                outCol = mix(deepCrimson, roaringRed, smoothstep(0.20, 0.42, heat));
                outCol = mix(outCol, blazeOrange, smoothstep(0.42, 0.64, heat));
                outCol = mix(outCol, hotAmber, smoothstep(0.64, 0.86, heat));
                outCol = mix(outCol, whiteCore, smoothstep(0.86, 1.08, heat) * (0.45 + 0.55 * baseSolid));

                // Hot translucent flame rim & flickering tips
                float baseChar = smoothstep(0.0, 0.12, hNorm);
                outCol = mix(deepCrimson * 0.72, outCol, 0.48 + 0.52 * baseChar);
                float tipNoise = n + lick * 0.44 + curl * 0.22;
                float tipCut = mix(smoothstep(hNorm * 0.88 - 0.10, hNorm * 0.88 + 0.16, tipNoise), 1.0, baseSolid);
                float smokeRim = smoothstep(0.10, 0.28, ndv) * smoothstep(0.08, 0.30, tipCut);
                outCol = mix(sootInk, outCol, mix(smokeRim, 1.0, baseSolid * 0.66));
                outAlpha = uColor.a * clamp(tipCut * 0.92 + baseSolid * 0.25, 0.0, 1.0);
                if (outAlpha < 0.07) discard;
            } else if (style < 1.5) {
                // SCULPTED CRYSTALLINE GLACIER ICE: refractive indigo core, IBL twilight sky reflection, razor frost facets!
                vec2 wuv = vec2(vWorldPos.x * 1.7 + vWorldPos.z * 1.7 - uTime * 0.30, vWorldPos.y * 2.2 - uTime * 0.45);
                float n = fbm2(wuv);
                float vein = abs(valueNoise(wuv * 3.8) - valueNoise(wuv * 3.8 + vec2(0.14, 0.22)));
                float crackLine = 1.0 - smoothstep(0.012, 0.040, vein);
                float strata = sin(vWorldPos.y * 8.2 + n * 4.0 + vWorldPos.x * 2.2) * 0.5 + 0.5;
                float frostCrest = smoothstep(0.66, 0.92, hNorm + n * 0.20);
                float baseFrost = 1.0 - smoothstep(0.0, 0.18, hNorm);

                vec3 deepGlacier = vec3(0.025, 0.15, 0.44);
                vec3 crystalBlue = vec3(0.07, 0.48, 0.90);
                vec3 iceAqua = vec3(0.32, 0.84, 1.18);
                vec3 frostWhite = vec3(1.20, 1.42, 1.62);

                // Smooth backlit subsurface transmittance through thin crystal edges
                float backTransmit = pow(max(dot(V, -L), 0.0), 3.0) * (1.0 - ndv * 0.5);
                float depthVal = clamp(ndl * 0.42 + max(dot(N, Lfill), 0.0) * 0.22 + strata * 0.26 + hNorm * 0.24, 0.0, 1.0);
                outCol = mix(deepGlacier, crystalBlue, smoothstep(0.18, 0.54, depthVal));
                outCol = mix(outCol, iceAqua, smoothstep(0.54, 0.86, depthVal));
                outCol += vec3(0.18, 0.72, 1.05) * backTransmit * 0.75;

                // Internal fractured frost veins + IBL sky-dome mirror reflection + GGX crystal glints
                outCol = mix(outCol, frostWhite, crackLine * 0.56 + frostCrest * 0.74 + baseFrost * 0.24);
                vec3 R = reflect(-V, N);
                vec3 envRefl = evalSkyEnv(R, 0.10);
                float fresnelIce = pow(clamp(1.0 - ndv, 0.0, 1.0), 3.0);
                outCol = mix(outCol, envRefl * 1.45 + iceAqua * 0.55, clamp(0.18 + fresnelIce * 0.62, 0.0, 0.85));

                vec3 Hkey = normalize(V + L);
                float specKey = distGGX(max(dot(N, Hkey), 0.0), 0.14) * 0.12;
                vec3 Hrim = normalize(V + Lrim);
                float specRim = pow(max(dot(N, Hrim), 0.0), 28.0) * 0.65;
                float sparkle = smoothstep(0.94, 0.99, valueNoise(vWorldPos.xz * 12.0 + vWorldPos.y * 9.0 + uTime * 0.35));
                outCol += vec3(1.05, 1.25, 1.48) * (min(specKey, 1.6) + specRim + sparkle * 0.82);

                outAlpha = clamp(uColor.a * (0.78 + frostCrest * 0.18 + fresnelIce * 0.16), 0.0, 0.97);
            } else if (style < 2.5) {
                // SCULPTED VOLCANIC BASALT & GRANITE ROCK: bump relief, three-point + IBL + soft shadows + jade fissures!
                vec3 blendW = abs(N);
                blendW = blendW / max(blendW.x + blendW.y + blendW.z, 0.001);
                vec2 uvXY = vWorldPos.xy * 1.65;
                vec2 uvZY = vWorldPos.zy * 1.65;
                vec2 uvXZ = vWorldPos.xz * 1.65;
                float rockN = fbm2(uvXY) * blendW.z + fbm2(uvZY) * blendW.x + fbm2(uvXZ) * blendW.y;
                float rockNx = fbm2(uvXY + vec2(0.06, 0.0)) * blendW.z + fbm2(uvZY + vec2(0.06, 0.0)) * blendW.x + fbm2(uvXZ + vec2(0.06, 0.0)) * blendW.y;
                float rockNy = fbm2(uvXY + vec2(0.0, 0.06)) * blendW.z + fbm2(uvZY + vec2(0.0, 0.06)) * blendW.x + fbm2(uvXZ + vec2(0.0, 0.06)) * blendW.y;
                vec3 bumpN = normalize(N + vec3(rockN - rockNx, rockN - rockNy, (rockN - rockNx) * 0.6) * 2.2);

                vec2 euv = vec2(vWorldPos.x * 2.0 + vWorldPos.z * 1.9, vWorldPos.y * 2.6);
                float grain = valueNoise(euv * 7.0);
                float strata = sin(vWorldPos.y * 7.4 + rockN * 4.2) * 0.5 + 0.5;
                float cell = abs(valueNoise(euv * 2.5) - valueNoise(euv * 2.5 + vec2(0.18, 0.14)));
                float fissure = 1.0 - smoothstep(0.012, 0.036, cell);
                float baseAo = mix(0.45, 1.0, smoothstep(0.0, 0.28, hNorm));
                float dustTop = smoothstep(0.55, 0.90, max(bumpN.y, 0.0));
                float pulse = 0.72 + 0.28 * sin(uTime * 4.2 + vWorldPos.y * 2.5);

                vec3 darkBasalt = vec3(0.09, 0.082, 0.078);
                vec3 midGranite = vec3(0.25, 0.21, 0.17);
                vec3 ochreDust = vec3(0.42, 0.35, 0.26);
                vec3 rockAlbedo = mix(darkBasalt, midGranite, clamp(strata * 0.65 + (grain - 0.5) * 0.35, 0.0, 1.0));
                rockAlbedo = mix(rockAlbedo, ochreDust, dustTop * 0.52);
                rockAlbedo *= baseAo;

                float sh = sampleShadow(vLightSpacePos, bumpN, L);
                vec3 F0 = vec3(0.04);
                vec3 rockLit = evalDirectLight(bumpN, V, L, vec3(1.62, 1.16, 0.76) * (1.0 - sh * 0.84), rockAlbedo, 0.05, 0.76, F0);
                rockLit += evalDirectLight(bumpN, V, Lfill, vec3(0.32, 0.44, 0.78), rockAlbedo, 0.05, 0.80, F0);
                rockLit += evalDirectLight(bumpN, V, Lrim, vec3(0.95, 0.56, 0.28), rockAlbedo, 0.05, 0.68, F0);
                rockLit += rockAlbedo * evalSkyIrradiance(bumpN) * 0.85;

                // Recessed glowing tectonic jade cracks carved into the basalt
                float crackEdge = 1.0 - smoothstep(0.026, 0.058, cell);
                vec3 jadeVein = vec3(0.20, 1.18, 0.42) * pulse;
                outCol = mix(rockLit, vec3(0.02, 0.02, 0.025), crackEdge * 0.62);
                outCol = mix(outCol, jadeVein, fissure * 0.88);
                outAlpha = 1.0;
            } else {
                // SCULPTED AERODYNAMIC WIND VORTEX & RIBBONS: silky spiral slipstreams + Fresnel luminous edges!
                float angleW = (dot(vLocalPos.xz, vLocalPos.xz) > 0.0001) ? atan(vLocalPos.z, vLocalPos.x) : 0.0;
                float swirl = sin(angleW * 5.0 + vWorldPos.y * 7.6 - uTime * 13.5) * 0.5 + 0.5;
                float streak = fbm2(vec2(vWorldPos.x * 3.0 + uTime * 6.2, vWorldPos.y * 5.4 - uTime * 2.6));
                float cut = smoothstep(0.36, 0.54, swirl * 0.70 + streak * 0.52);
                float fresnelW = pow(clamp(1.0 - ndv, 0.0, 1.0), 2.0);
                vec3 skyTint = evalSkyEnv(reflect(-V, N), 0.28);

                vec3 deepTeal = vec3(0.05, 0.22, 0.28);
                vec3 mintWind = vec3(0.28, 0.82, 0.78);
                vec3 bladeWhite = vec3(1.26, 1.44, 1.54);

                outCol = mix(mintWind, bladeWhite, cut);
                outCol = mix(deepTeal, outCol, smoothstep(0.12, 0.34, ndv));
                outCol += (skyTint * 0.45 + bladeWhite * 0.35) * fresnelW;
                outAlpha = uColor.a * (0.24 + cut * 0.56 + fresnelW * 0.22);
            }

            outCol += uEmissive * 0.16;

            float dist = length(uCameraPos - vWorldPos);
            float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
            vec3 fogLinear = pow(max(uFogColor, vec3(0.0001)), vec3(2.2));
            return vec4(mix(fogLinear, outCol, fogFactor), clamp(outAlpha, 0.0, 1.0));
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 Lkey = normalize(uLightDir);
            vec3 V = normalize(uCameraPos - vWorldPos);

            // Real sculpted elemental spells & barriers
            if (uToonStyle >= -0.25) {
                fragColor = shadeAnimeElement(N, V, Lkey, uToonStyle);
                return;
            }

            float metallic = clamp(uMaterial.x, 0.0, 1.0);
            float roughness = clamp(uMaterial.y, 0.06, 1.0);
            float emissiveMag = length(uEmissive);
            vec3 albedo = uColor.rgb;
            float cavityAo = 1.0;

            // Procedural Material & Triplanar Block Texture System (bump-mapped!)
            if (emissiveMag < 0.28 && uColor.a > 0.95) {
                if (uSurfaceMode > 0.5 && uSurfaceMode < 1.5) {
                    // MODE 1: CARVED TEMPLE ASHLAR STONE BLOCKS (triplanar joints + beveled edges + normal bump relief!)
                    vec3 bw = abs(N);
                    bw = pow(max(bw, vec3(0.001)), vec3(4.0));
                    bw /= (bw.x + bw.y + bw.z);

                    float idXY, mXY;
                    float hXY = stoneBlockHeight(vWorldPos.xy * 0.72, idXY, mXY);
                    float idZY, mZY;
                    float hZY = stoneBlockHeight(vWorldPos.zy * 0.72, idZY, mZY);
                    float idXZ, mXZ;
                    float hXZ = stoneBlockHeight(vWorldPos.xz * 0.62, idXZ, mXZ);

                    float hCenter = hXY * bw.z + hZY * bw.x + hXZ * bw.y;
                    float blockId = idXY * bw.z + idZY * bw.x + idXZ * bw.y;
                    float mortarMask = mXY * bw.z + mZY * bw.x + mXZ * bw.y;

                    // Finite-difference triplanar bump normal so stone block edges catch key/fill/rim specular!
                    float eps = 0.025;
                    float tmpId, tmpM;
                    float hDx = stoneBlockHeight((vWorldPos.xy + vec2(eps, 0.0)) * 0.72, tmpId, tmpM) * bw.z
                              + stoneBlockHeight((vWorldPos.zy + vec2(eps, 0.0)) * 0.72, tmpId, tmpM) * bw.x
                              + stoneBlockHeight((vWorldPos.xz + vec2(eps, 0.0)) * 0.62, tmpId, tmpM) * bw.y;
                    float hDy = stoneBlockHeight((vWorldPos.xy + vec2(0.0, eps)) * 0.72, tmpId, tmpM) * bw.z
                              + stoneBlockHeight((vWorldPos.zy + vec2(0.0, eps)) * 0.72, tmpId, tmpM) * bw.x
                              + stoneBlockHeight((vWorldPos.xz + vec2(0.0, eps)) * 0.62, tmpId, tmpM) * bw.y;

                    vec3 bumpVec = vec3((hCenter - hDx) * 2.4, (hCenter - hDy) * 1.9, (hCenter - hDx) * 1.4);
                    N = normalize(N + bumpVec * (1.0 - metallic * 0.65));

                    // Per-block warm/cool natural granite tint + mineral grain + recessed mortar darkening
                    vec3 blockTint = mix(vec3(0.91, 0.93, 0.98), vec3(1.07, 1.02, 0.95), blockId);
                    float fineGrain = (valueNoise(vWorldPos.xz * 9.5 + vWorldPos.y * 5.2) - 0.5) * 0.085;
                    albedo = clamp(albedo * blockTint + fineGrain, 0.0, 1.0);
                    albedo = mix(albedo * 0.44, albedo, mortarMask);
                    cavityAo = mix(0.55, 1.0, mortarMask);
                    roughness = clamp(roughness + (1.0 - mortarMask) * 0.24 - (hCenter - 0.5) * 0.10, 0.14, 0.96);

                    // Radial carved temple courtyard flagstones & sacred rings on horizontal arena floors
                    if (vNormal.y > 0.72) {
                        float r = length(vWorldPos.xz);
                        float ringGroove = smoothstep(0.018, 0.056, abs(fract(r * 0.56) - 0.5));
                        float spokeGroove = (r > 0.002) ? smoothstep(0.014, 0.048, abs(fract(atan(vWorldPos.z, vWorldPos.x) * 2.54648) - 0.5)) : 1.0;
                        float floorCarve = 1.0 - ringGroove * spokeGroove;
                        albedo *= (1.0 - floorCarve * 0.30);
                        cavityAo *= (1.0 - floorCarve * 0.24);
                    }
                } else if (uSurfaceMode > 1.5 && uSurfaceMode < 2.5) {
                    // MODE 2: BRUSHED ANTIQUE GOLD / FORGED METAL TRIM
                    float brush = valueNoise(vec2(vWorldPos.x * 16.0 + vWorldPos.z * 16.0, vWorldPos.y * 4.5));
                    albedo = clamp(albedo * (0.93 + brush * 0.14), 0.0, 1.0);
                    roughness = clamp(roughness + (brush - 0.5) * 0.12, 0.10, 0.55);
                } else if (uSurfaceMode > 2.5) {
                    // MODE 3: CARVED TIMBER WOOD GRAIN (training dummies & temple beams)
                    float woodRing = sin((vWorldPos.x * 11.0 + vWorldPos.z * 11.0) + fbm2(vWorldPos.xy * 3.0) * 5.0) * 0.5 + 0.5;
                    float fiber = valueNoise(vec2(vWorldPos.x * 6.0 + vWorldPos.z * 6.0, vWorldPos.y * 24.0));
                    albedo = clamp(albedo * (0.82 + woodRing * 0.24 + (fiber - 0.5) * 0.09), 0.0, 1.0);
                    roughness = clamp(roughness + (1.0 - woodRing) * 0.16, 0.32, 0.92);
                } else {
                    // MODE 0: SCULPTED CHARACTER SKIN & WOVEN MARTIAL CLOTH
                    float weave = valueNoise(vLocalPos.xy * 38.0 + vLocalPos.z * 38.0);
                    albedo = clamp(albedo * (0.965 + weave * 0.07), 0.0, 1.0);
                }
            }

            vec3 linearAlbedo = pow(max(albedo, vec3(0.001)), vec3(2.2));
            vec3 F0 = mix(vec3(0.04), linearAlbedo, metallic);
            float ndv = max(dot(N, V), 0.001);
            float shadow = sampleShadow(vLightSpacePos, N, Lkey);

            // =========================================================================
            // THREE-POINT STUDIO + ARENA-THEMED CINEMATIC LIGHTING
            // =========================================================================
            vec3 keyCol;
            vec3 fillCol;
            vec3 rimLow;
            vec3 rimHigh;
            vec3 rimDirect;
            if (uArenaTheme > 0.5 && uArenaTheme < 1.5) {
                // Frost Peak: Crisp glacial silver-blue key, emerald-cyan aurora fill, frost-white rim
                keyCol = vec3(1.42, 1.62, 1.92);
                fillCol = vec3(0.26, 0.72, 0.84);
                rimLow = vec3(0.22, 0.88, 0.82);
                rimHigh = vec3(0.88, 1.28, 1.65);
                rimDirect = vec3(0.52, 0.88, 1.15);
            } else if (uArenaTheme >= 1.5) {
                // Magma Forge: Blazing molten amber key, ember-crimson fill, lava rim
                keyCol = vec3(1.92, 1.02, 0.48);
                fillCol = vec3(0.68, 0.24, 0.18);
                rimLow = vec3(1.25, 0.34, 0.08);
                rimHigh = vec3(1.55, 0.72, 0.26);
                rimDirect = vec3(1.15, 0.48, 0.18);
            } else {
                // Sky Temple: Warm golden sunset key, cool cerulean-indigo fill, sunset rim
                keyCol = vec3(1.78, 1.24, 0.78);
                fillCol = vec3(0.32, 0.45, 0.82);
                rimLow = vec3(0.28, 0.46, 0.92);
                rimHigh = vec3(1.38, 0.72, 0.34);
                rimDirect = vec3(0.92, 0.56, 0.30);
            }

            // 1. KEY LIGHT casting 2048px soft shadows
            vec3 keyRadiance = keyCol * (1.0 - shadow * 0.86);
            vec3 directCol = evalDirectLight(N, V, Lkey, keyRadiance, linearAlbedo, metallic, roughness, F0);

            // 2. FILL LIGHT lifting opposite shadow planes cleanly
            vec3 Lfill = normalize(vec3(0.64, 0.38, 0.56));
            directCol += evalDirectLight(N, V, Lfill, fillCol, linearAlbedo, metallic, min(roughness + 0.14, 1.0), F0);

            // 3. RIM / BACK LIGHT sculpting silhouettes of arms, hair, pauldrons & stone!
            vec3 Lrim = normalize(vec3(0.30, 0.44, 0.85));
            float rimMask = pow(clamp(1.0 - ndv, 0.0, 1.0), 2.4);
            float rimAlign = clamp(dot(N, Lrim) * 0.55 + 0.45, 0.0, 1.0);
            vec3 rimColor = mix(rimLow, rimHigh, N.y * 0.5 + 0.5);
            directCol += evalDirectLight(N, V, Lrim, rimDirect, linearAlbedo, metallic, roughness, F0);
            directCol += rimColor * rimMask * rimAlign * (0.44 + metallic * 0.38) * cavityAo;

            // Soft Subsurface Scattering warmth for character skin & POV arms/hands (Mode 0, warm skin hues)
            if (uSurfaceMode < 0.5 && metallic < 0.15 && albedo.r > albedo.b * 1.15 && albedo.r > 0.45) {
                float wrapKey = clamp((dot(N, Lkey) + 0.42) / 1.42, 0.0, 1.0) * (1.0 - shadow * 0.55);
                float sssBand = wrapKey * (1.0 - max(dot(N, Lkey), 0.0));
                directCol += linearAlbedo * vec3(1.10, 0.36, 0.18) * sssBand * 0.48;
            }

            // =========================================================================
            // IMAGE-BASED LIGHTING (IBL): Analytic Twilight Sky-Dome Diffuse + Specular
            // =========================================================================
            vec3 F_ibl = fresnelSchlickRough(ndv, F0, roughness);
            vec3 kD_ibl = (vec3(1.0) - F_ibl) * (1.0 - metallic);
            vec3 irradiance = evalSkyIrradiance(N);
            vec3 diffuseIBL = kD_ibl * linearAlbedo * irradiance * 1.08;

            vec3 R = reflect(-V, N);
            vec3 envSpec = evalSkyEnv(R, roughness);
            float specOcc = mix(0.25, 1.0, cavityAo);
            float brdfGain = (1.0 - roughness * 0.58);
            vec3 specIBL = envSpec * F_ibl * brdfGain * specOcc * (0.85 + metallic * 0.65);

            vec3 colorOut = directCol + (diffuseIBL + specIBL) * cavityAo;

            // Primary dynamic burst/clash point light (GGX + diffuse splash)
            vec3 toGlow = uGlowPos - vWorldPos;
            float glowDist = length(toGlow);
            vec3 Lg = toGlow / max(glowDist, 0.01);
            float gAtten = uGlowIntensity / (1.0 + glowDist * glowDist * 0.15);
            colorOut += evalDirectLight(N, V, Lg, uGlowColor * gAtten * 2.2, linearAlbedo, metallic, roughness, F0);
            colorOut += linearAlbedo * uGlowColor * gAtten * 0.24;

            // 6 live dynamic elemental projectile & wall point lights with realistic GGX highlights
            for (int i = 0; i < 6; i++) {
                if (i >= uProjLightCount) break;
                vec3 toP = uProjLightPos[i] - vWorldPos;
                float d2 = dot(toP, toP);
                if (d2 > 170.0) continue;
                float d = sqrt(max(d2, 0.001));
                vec3 Lp = toP / d;
                float pAtten = uProjLightIntensity[i] / (1.0 + d2 * 0.17);
                colorOut += evalDirectLight(N, V, Lp, uProjLightColor[i] * pAtten * 2.4, linearAlbedo, metallic, roughness, F0);
            }

            vec3 emissiveLin = pow(max(uEmissive, vec3(0.0)), vec3(1.45)) * 1.12;
            colorOut += emissiveLin;

            float dist = length(uCameraPos - vWorldPos);
            float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
            vec3 fogLinear = pow(max(uFogColor, vec3(0.0001)), vec3(2.2));
            fragColor = vec4(mix(fogLinear, colorOut, fogFactor), uColor.a);
        }
    """

    // 3. Painted Ukiyo-e Woodblock Twilight Sky Dome with Graphic Cloud Silhouettes & Stars
    const val SKY_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        uniform mat4 uMVP;
        out vec3 vDir;
        void main() {
            vDir = normalize(aPos);
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SKY_FRAG = """#version 300 es
        precision mediump float;
        in vec3 vDir;
        uniform float uTime;
        uniform float uArenaTheme;
        out vec4 fragColor;

        float hash21(vec2 p) {
            p = fract(p * vec2(234.34, 435.345));
            p += dot(p, p + 34.23);
            return fract(p.x * p.y);
        }

        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        float fbm(vec2 p) {
            float v = 0.0;
            float amp = 0.5;
            for (int i = 0; i < 4; i++) {
                v += amp * noise(p);
                p *= 2.06;
                amp *= 0.5;
            }
            return v;
        }

        void main() {
            vec3 d = normalize(vDir);
            float h = clamp(d.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 col;

            if (uArenaTheme > 0.5 && uArenaTheme < 1.5) {
                // ARENA 2: FROST PEAK SANCTUARY — Arctic Aurora Sky Dome
                vec3 abyssIce = vec3(0.015, 0.045, 0.095);
                vec3 glacierHoriz = vec3(0.14, 0.42, 0.58);
                vec3 deepArctic = vec3(0.03, 0.11, 0.25);
                vec3 polarZenith = vec3(0.010, 0.025, 0.075);

                col = mix(abyssIce, glacierHoriz, smoothstep(0.34, 0.49, h));
                col = mix(col, deepArctic, smoothstep(0.49, 0.68, h));
                col = mix(col, polarZenith, smoothstep(0.66, 0.94, h));

                // Pale silver-cyan ice moon
                vec3 moonDir = normalize(vec3(-0.55, 0.26, -0.78));
                float moonDot = max(dot(d, moonDir), 0.0001);
                col += vec3(0.24, 0.56, 0.85) * pow(moonDot, 8.0) * 0.35;
                col += vec3(0.75, 0.96, 1.20) * pow(moonDot, 60.0) * 0.65;
                col = mix(col, vec3(1.9, 2.1, 2.3), smoothstep(0.9972, 0.9985, moonDot));

                // Shimmering animated Northern Lights aurora curtains!
                if (d.y > 0.04) {
                    vec2 aUv = vec2(d.x * 2.4 + sin(d.z * 3.0 + uTime * 0.25) * 0.35, d.z * 1.4 - uTime * 0.06);
                    float wave = fbm(aUv * 2.1);
                    float ribbon = smoothstep(0.46, 0.62, wave) * smoothstep(0.05, 0.22, d.y) * (1.0 - smoothstep(0.38, 0.88, d.y));
                    float vertCurtain = 0.6 + 0.4 * sin(d.x * 18.0 + wave * 9.0 + uTime * 1.4);
                    vec3 auroraCol = mix(vec3(0.12, 0.95, 0.72), vec3(0.42, 0.38, 1.05), smoothstep(0.14, 0.52, d.y));
                    col += auroraCol * ribbon * vertCurtain * 0.72;
                }

                // Frozen glacial mist sea below
                if (d.y < 0.02) {
                    vec2 mistUv = d.xz / (abs(d.y) + 0.26) * 2.2;
                    mistUv.x += uTime * 0.014;
                    float mist = fbm(mistUv);
                    float mistMask = smoothstep(0.36, 0.48, mist) * (1.0 - smoothstep(-0.24, 0.02, d.y));
                    col = mix(col, vec3(0.22, 0.52, 0.72), mistMask * 0.55);
                }

                if (d.y > 0.22) {
                    vec2 starCell = floor(d.xz / (d.y + 0.01) * 48.0);
                    float starSeed = hash21(starCell);
                    if (starSeed > 0.989) {
                        float twinkle = 0.6 + 0.4 * sin(uTime * 4.0 + starSeed * 120.0);
                        col += vec3(1.4, 1.9, 2.2) * twinkle * smoothstep(0.22, 0.62, d.y);
                    }
                }
            } else if (uArenaTheme >= 1.5) {
                // ARENA 3: VOLCANIC MAGMA FORGE — Smoldering Caldera Sky Dome
                vec3 lavaAbyss = vec3(0.55, 0.12, 0.02);
                vec3 calderaHoriz = vec3(0.74, 0.21, 0.04);
                vec3 ashPlume = vec3(0.19, 0.055, 0.055);
                vec3 obsidianZenith = vec3(0.032, 0.018, 0.028);

                col = mix(lavaAbyss, calderaHoriz, smoothstep(0.30, 0.49, h));
                col = mix(col, ashPlume, smoothstep(0.49, 0.64, h));
                col = mix(col, obsidianZenith, smoothstep(0.62, 0.94, h));

                // Eclipsed molten furnace sun
                vec3 sunDir = normalize(vec3(-0.55, 0.20, -0.80));
                float sunDot = max(dot(d, sunDir), 0.0001);
                col += vec3(0.95, 0.26, 0.04) * pow(sunDot, 5.0) * 0.45;
                col += vec3(1.45, 0.52, 0.12) * pow(sunDot, 34.0) * 0.68;
                col = mix(col, vec3(2.3, 1.45, 0.55), smoothstep(0.9960, 0.9978, sunDot));

                // Under-lit volcanic storm clouds glowing orange from caldera below
                if (d.y > 0.01) {
                    vec2 cUv = d.xz / (d.y + 0.20) * 1.65;
                    cUv.x += uTime * 0.018;
                    float c = fbm(cUv);
                    float mask = smoothstep(0.44, 0.54, c) * smoothstep(0.01, 0.16, d.y) * (1.0 - smoothstep(0.32, 0.94, d.y));
                    float underRim = smoothstep(0.44, 0.53, c) * (1.0 - smoothstep(0.54, 0.65, c));
                    vec3 cloudCol = mix(vec3(0.07, 0.03, 0.035), vec3(0.24, 0.07, 0.04), smoothstep(0.52, 0.68, c));
                    cloudCol += vec3(1.25, 0.42, 0.08) * underRim * 0.92;
                    col = mix(col, cloudCol, mask * 0.92);
                }

                // Glowing cracked magma sea beneath the floating forge
                if (d.y < 0.01) {
                    vec2 lavaUv = d.xz / (abs(d.y) + 0.24) * 2.3;
                    lavaUv.y -= uTime * 0.015;
                    float l = fbm(lavaUv);
                    float crack = smoothstep(0.52, 0.64, l);
                    vec3 magmaSea = mix(vec3(0.10, 0.025, 0.015), vec3(1.45, 0.42, 0.06), crack);
                    col = mix(col, magmaSea, (1.0 - smoothstep(-0.24, 0.01, d.y)) * 0.85);
                }
            } else {
                // ARENA 1: TWILIGHT SKY TEMPLE — Woodblock Dusk Palette
                vec3 lowerVoid = vec3(0.014, 0.018, 0.052);
                vec3 horizonVermilion = vec3(0.56, 0.14, 0.09);
                vec3 horizonPlum = vec3(0.20, 0.065, 0.18);
                vec3 midIndigo = vec3(0.032, 0.058, 0.17);
                vec3 zenith = vec3(0.008, 0.016, 0.052);

                col = mix(lowerVoid, horizonVermilion, smoothstep(0.35, 0.49, h));
                col = mix(col, horizonPlum, smoothstep(0.49, 0.58, h));
                col = mix(col, midIndigo, smoothstep(0.56, 0.72, h));
                col = mix(col, zenith, smoothstep(0.71, 0.95, h));

                vec3 sunDir = normalize(vec3(-0.55, 0.21, -0.80));
                float sunDot = max(dot(d, sunDir), 0.0001);
                col += vec3(0.68, 0.22, 0.06) * pow(sunDot, 7.0) * 0.40;
                col += vec3(1.10, 0.48, 0.16) * pow(sunDot, 40.0) * 0.62;
                float sunDisk = smoothstep(0.9965, 0.9980, sunDot);
                col = mix(col, vec3(2.25, 1.65, 0.95), sunDisk);

                if (d.y > 0.02) {
                    vec2 cloudUv = d.xz / (d.y + 0.18) * 1.55;
                    cloudUv.x += uTime * 0.012;
                    float c = fbm(cloudUv);
                    float mask = smoothstep(0.48, 0.53, c) * smoothstep(0.02, 0.18, d.y) * (1.0 - smoothstep(0.28, 0.94, d.y));
                    float rim = smoothstep(0.48, 0.55, c) * (1.0 - smoothstep(0.56, 0.64, c));
                    vec3 cloudShadow = vec3(0.04, 0.032, 0.095);
                    vec3 cloudMid = mix(vec3(0.28, 0.10, 0.16), vec3(0.62, 0.24, 0.12), pow(sunDot, 2.2));
                    vec3 cloudCol = mix(cloudShadow, cloudMid, smoothstep(0.54, 0.62, c));
                    cloudCol += vec3(0.92, 0.52, 0.18) * rim * (0.45 + sunDot * 0.75);
                    col = mix(col, cloudCol, mask * 0.88);
                }

                if (d.y < 0.01) {
                    vec2 abyssUv = d.xz / (abs(d.y) + 0.26) * 2.0;
                    abyssUv.x -= uTime * 0.016;
                    float sea = fbm(abyssUv);
                    float seaMask = smoothstep(0.38, 0.45, sea) * (1.0 - smoothstep(-0.22, 0.01, d.y));
                    vec3 seaCol = mix(vec3(0.025, 0.035, 0.10), vec3(0.26, 0.11, 0.19), smoothstep(0.45, 0.65, sea));
                    col = mix(col, seaCol, seaMask * 0.68);
                }

                if (d.y > 0.28) {
                    vec2 starCell = floor(d.xz / (d.y + 0.01) * 44.0);
                    float starSeed = hash21(starCell);
                    if (starSeed > 0.992) {
                        float twinkle = 0.65 + 0.35 * sin(uTime * 3.5 + starSeed * 120.0);
                        col += vec3(1.6, 1.7, 2.1) * twinkle * smoothstep(0.28, 0.68, d.y);
                    }
                }
            }

            col = pow(max(col, vec3(0.0001)), vec3(2.2));
            fragColor = vec4(col, 1.0);
        }
    """

    // 4. Demon Slayer Stylized Particle Shader (Paper Cinders, Hokusai Foam Blobs, Rock Shards, Wind Brush Arcs & 4-Point Sakuga Stars!)
    const val PARTICLE_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in float aSize;
        layout(location = 2) in vec4 aColor;
        layout(location = 3) in float aKind;
        uniform mat4 uVP;
        uniform float uPointScale;
        out vec4 vColor;
        out float vKind;
        out float vSeed;
        void main() {
            vec4 clip = uVP * vec4(aPos, 1.0);
            gl_Position = clip;
            gl_PointSize = clamp((aSize * uPointScale) / max(clip.w, 0.6), 3.0, 96.0);
            vColor = aColor;
            vKind = aKind;
            vSeed = fract(sin(dot(aPos.xy, vec2(12.9898, 78.233))) * 43758.5453);
        }
    """

    const val PARTICLE_FRAG = """#version 300 es
        precision mediump float;
        in vec4 vColor;
        in float vKind;
        in float vSeed;
        uniform float uTime;
        out vec4 fragColor;

        void main() {
            vec2 p = gl_PointCoord * 2.0 - 1.0;
            float d = length(p);
            if (d > 1.0) discard;

            vec3 linCol = min(pow(max(vColor.rgb, vec3(0.0)), vec3(1.35)) * 1.12, vec3(1.9));
            float alpha = vColor.a;
            vec3 rgb = linCol;

            if (vKind < 0.5) {
                // HINOKAMI FIRE: alternating sharp brush flame teardrops & flat drifting paper ash cinders!
                if (vSeed > 0.62) {
                    float ang = vSeed * 6.28 + uTime * 5.2;
                    float c = cos(ang); float s = sin(ang);
                    vec2 cp = vec2(c * p.x - s * p.y, s * p.x + c * p.y);
                    float chip = step(max(abs(cp.x) * 1.35, abs(cp.y) * 0.92), 0.56);
                    rgb = mix(vec3(0.22, 0.04, 0.03), vec3(1.45, 0.52, 0.06), step(0.42, vSeed));
                    alpha *= chip;
                } else {
                    float wob = sin(p.y * 5.0 - uTime * 16.0 + vSeed * 6.28) * 0.14;
                    vec2 fp = vec2(p.x + wob * (0.5 - p.y * 0.5), p.y * 0.88 + 0.08);
                    float fd = length(vec2(fp.x * 1.25, fp.y));
                    float outer = 1.0 - smoothstep(0.68, 0.78, fd);
                    float mid = 1.0 - smoothstep(0.38, 0.45, fd);
                    float core = 1.0 - smoothstep(0.16, 0.22, fd);
                    vec3 flame = mix(vec3(0.95, 0.10, 0.02), vec3(1.45, 0.46, 0.06), mid);
                    flame = mix(flame, vec3(1.85, 1.52, 0.78), core);
                    rgb = flame;
                    alpha *= outer;
                }
            } else if (vKind < 1.5) {
                // WATER BREATHING: solid Hokusai white/cyan crescent foam blobs (no blurry mist!)
                float blob = 1.0 - smoothstep(0.56, 0.64, d);
                float hole = 1.0 - smoothstep(0.28, 0.36, length(p - vec2(0.28, 0.26)));
                float crescent = clamp(blob - hole * 0.85, 0.0, 1.0);
                float glint = 1.0 - smoothstep(0.16, 0.24, length(p - vec2(-0.28, -0.22)));
                rgb = mix(vec3(0.05, 0.42, 1.0), vec3(1.35, 1.62, 1.85), clamp(glint + 0.38, 0.0, 1.0));
                alpha *= clamp(crescent * 0.95 + blob * 0.25, 0.0, 1.0);
            } else if (vKind < 2.5) {
                // STONE BREATHING: ink-edged angular rock diamond chips with jade pulse edge
                float ang = vSeed * 6.28 + uTime * 4.5;
                float c = cos(ang); float s = sin(ang);
                vec2 rp = vec2(c * p.x - s * p.y, s * p.x + c * p.y);
                float diam = abs(rp.x) * 1.15 + abs(rp.y) * 0.88;
                float body = 1.0 - smoothstep(0.62, 0.68, diam);
                float edge = smoothstep(0.46, 0.52, diam) * body;
                rgb = mix(vec3(0.44, 0.36, 0.24), vec3(0.30, 1.30, 0.48), edge);
                alpha *= body;
            } else if (vKind < 3.5) {
                // WIND BREATHING: razor-sharp crescent brush-slash stroke!
                float ang = vSeed * 6.28 + uTime * 11.5;
                float c = cos(ang); float s = sin(ang);
                vec2 ap = vec2(c * p.x - s * p.y, s * p.x + c * p.y);
                float ring = smoothstep(0.42, 0.50, d) * (1.0 - smoothstep(0.68, 0.76, d));
                float crescent = smoothstep(-0.22, 0.28, ap.x);
                rgb = mix(vec3(0.22, 0.78, 0.74), vec3(1.35, 1.58, 1.72), crescent);
                alpha *= ring * crescent;
            } else {
                // SAKUGA 4-POINT IMPACT STAR FLARE (classic anime clash flash!)
                float rimFall = max(1.0 - d, 0.0001);
                float spikeX = pow(max(0.0001, 1.0 - abs(p.y) * 4.5), 2.0) * rimFall;
                float spikeY = pow(max(0.0001, 1.0 - abs(p.x) * 4.5), 2.0) * rimFall;
                float star = clamp(spikeX + spikeY + pow(rimFall, 4.2), 0.0, 1.6);
                rgb = linCol * star + vec3(1.55, 1.42, 1.08) * pow(rimFall, 4.0);
                alpha *= clamp(star, 0.0, 1.0);
            }

            if (alpha < 0.04) discard;
            fragColor = vec4(rgb, alpha);
        }
    """

    // 5. Ukiyo-e / Sumi-e Ribbon Trail Shader (ALPHA-BLENDED so dark ink outlines & woodblock waves POP!)
    const val TRAIL_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec2 aUv;      // x = 0 tail .. 1 head, y = 0 .. 1 across width
        layout(location = 2) in vec4 aColor;
        layout(location = 3) in float aKind;   // 0=FIRE, 1=WATER, 2=EARTH, 3=AIR
        uniform mat4 uVP;
        out vec2 vUv;
        out vec4 vColor;
        out float vKind;
        void main() {
            gl_Position = uVP * vec4(aPos, 1.0);
            vUv = aUv;
            vColor = aColor;
            vKind = aKind;
        }
    """

    const val TRAIL_FRAG = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        in vec4 vColor;
        in float vKind;
        uniform float uTime;
        out vec4 fragColor;

        float hash21(vec2 p) {
            p = fract(p * vec2(127.1, 311.7));
            p += dot(p, p + 34.5);
            return fract(p.x * p.y);
        }

        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        void main() {
            float u = vUv.x;                  // 0 = tail, 1 = projectile head
            float v = abs(vUv.y * 2.0 - 1.0); // 0 = center spine, 1 = outer edge
            float taper = smoothstep(0.0, 0.85, u);
            vec3 rgb = vColor.rgb;
            float alpha = 0.0;

            if (vKind < 0.5) {
                // HINOKAMI KAGURA FIRE RIBBON: sumi-e black-crimson ink outline + flat stepped vermilion/gold flame blocks!
                float n = noise(vec2(u * 8.5 - uTime * 15.0, vUv.y * 3.6));
                float n2 = noise(vec2(u * 17.0 - uTime * 23.0, vUv.y * 7.0));
                float limit = (0.30 + taper * 0.70) * (0.64 + n * 0.44 + n2 * 0.16);
                // Hard woodblock alpha cutoff (discard outside jagged stroke!)
                if (v > limit) discard;
                float inkBorder = smoothstep(limit - 0.16, limit - 0.05, v);
                vec3 sumiCrimson = vec3(0.09, 0.012, 0.018);
                vec3 crimson = vec3(0.88, 0.08, 0.02);
                vec3 vermilion = vec3(1.68, 0.44, 0.03);
                vec3 goldWhite = vec3(1.55, 1.32, 0.80);

                float body = v / max(limit, 0.01);
                rgb = goldWhite;
                if (body > 0.30) rgb = vermilion;
                if (body > 0.62) rgb = crimson;
                rgb = mix(rgb, sumiCrimson, inkBorder);
                alpha = taper * vColor.a;
            } else if (vKind < 1.5) {
                // WATER BREATHING HOKUSAI RIBBON: Prussian blue woodblock borders + flat indigo/cyan + stark white foam curls!
                float wave = sin(u * 14.0 - uTime * 16.0 + vUv.y * 3.8) * 0.18;
                float n = noise(vec2(u * 10.5 - uTime * 12.0, vUv.y * 4.5));
                float limit = (0.28 + taper * 0.72) * (0.82 + wave * 0.55);
                if (v > limit) discard;

                float body = v / max(limit, 0.01);
                float inkBorder = smoothstep(limit - 0.14, limit - 0.04, v);
                float woodGrain = 1.0 - smoothstep(0.05, 0.11, abs(fract((body * 2.2 + n * 0.9 - u * 1.4)) - 0.5));
                float foam = smoothstep(0.68, 0.75, sin(u * 22.0 - uTime * 19.0 + v * 6.0) * 0.5 + n * 0.65);

                vec3 prussianInk = vec3(0.015, 0.04, 0.16);
                vec3 indigo = vec3(0.04, 0.22, 0.68);
                vec3 cerulean = vec3(0.10, 0.68, 1.32);
                vec3 whiteFoam = vec3(1.40, 1.58, 1.78);

                rgb = mix(cerulean, indigo, step(0.48, body));
                rgb = mix(rgb, prussianInk, woodGrain * 0.36);
                rgb = mix(rgb, whiteFoam, clamp(foam + step(0.74, body) * 0.55, 0.0, 1.0));
                rgb = mix(rgb, prussianInk, inkBorder);
                alpha = taper * vColor.a;
            } else if (vKind < 2.5) {
                // STONE / EARTH BREATHING RIBBON: heavy ink-bordered angular rock streak with jade rune lightning!
                float jag = step(0.44, noise(vec2(u * 13.0 - uTime * 8.5, vUv.y * 4.5))) * 0.24;
                float limit = (0.24 + taper * 0.74) * (0.72 + jag);
                if (v > limit) discard;
                float inkBorder = smoothstep(limit - 0.15, limit - 0.04, v);
                float vein = smoothstep(0.66, 0.74, noise(vec2(u * 18.0 - uTime * 10.0, v * 5.0)));

                vec3 sumi = vec3(0.03, 0.025, 0.028);
                vec3 stone = vec3(0.46, 0.38, 0.24);
                vec3 jade = vec3(0.28, 1.35, 0.50);
                rgb = mix(stone, jade, clamp(vein + step(v / max(limit, 0.01), 0.36) * 0.8, 0.0, 1.0));
                rgb = mix(rgb, sumi, inkBorder);
                alpha = taper * vColor.a;
            } else {
                // WIND BREATHING (KAZE) RIBBON: snappy calligraphy ink-edged emerald/white slash arcs!
                float h1 = abs(vUv.y - (0.5 + sin(u * 16.0 - uTime * 22.0) * 0.30 * taper));
                float h2 = abs(vUv.y - (0.5 - sin(u * 16.0 - uTime * 22.0) * 0.30 * taper));
                float stroke1 = 1.0 - smoothstep(0.08, 0.13, h1);
                float stroke2 = 1.0 - smoothstep(0.06, 0.11, h2);
                float ink1 = smoothstep(0.11, 0.16, h1) * (1.0 - smoothstep(0.16, 0.21, h1));
                float m = clamp(stroke1 + stroke2 + ink1, 0.0, 1.0);
                if (m < 0.08) discard;
                vec3 inkTeal = vec3(0.06, 0.18, 0.24);
                vec3 mint = vec3(0.44, 1.18, 1.05);
                vec3 white = vec3(1.42, 1.62, 1.80);
                rgb = mix(mint, white, stroke1);
                rgb = mix(rgb, inkTeal, ink1 * (1.0 - stroke1));
                alpha = m * taper * vColor.a;
            }

            if (alpha < 0.05) discard;
            fragColor = vec4(rgb, clamp(alpha, 0.0, 1.0));
        }
    """

    // 6. Post-Processing Fullscreen Quad Pass Shaders (Bloom, Blur, Distortion Shockwaves, Anime Speed Lines & Washi Paper Grain!)
    const val QUAD_VERT = """#version 300 es
        precision highp float;
        layout(location = 0) in vec2 aPos;
        layout(location = 1) in vec2 aUv;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = vec4(aPos, 0.0, 1.0);
        }
    """

    const val BLOOM_EXTRACT_FRAG = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uScene;
        out vec4 fragColor;
        void main() {
            vec3 col = texture(uScene, vUv).rgb;
            float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
            float soft = clamp((luma - 1.05) / 0.55, 0.0, 1.0);
            float weight = smoothstep(0.0, 1.0, soft);
            fragColor = vec4(min(col, vec3(3.0)) * weight * 0.88, 1.0);
        }
    """

    const val BLUR_FRAG = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uTex;
        uniform vec2 uDirection;
        out vec4 fragColor;
        void main() {
            vec3 result = texture(uTex, vUv).rgb * 0.227027;
            result += texture(uTex, vUv + uDirection * 1.384615).rgb * 0.316216;
            result += texture(uTex, vUv - uDirection * 1.384615).rgb * 0.316216;
            result += texture(uTex, vUv + uDirection * 3.230769).rgb * 0.070270;
            result += texture(uTex, vUv - uDirection * 3.230769).rgb * 0.070270;
            fragColor = vec4(result, 1.0);
        }
    """

    const val COMPOSITE_FRAG = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uScene;
        uniform sampler2D uBloom;
        uniform float uBloomStrength;
        uniform float uChromaAmount;
        uniform float uTime;
        uniform float uActionLines; // 0..1 intensity for Demon Slayer radial speed-lines during flight/dash/clashes/Avatar State!

        uniform int uShockCount;
        uniform float uShockAspect;
        uniform vec4 uShockWaves[6];
        uniform vec4 uShockColors[6];

        out vec4 fragColor;

        float hash21(vec2 p) {
            p = fract(p * vec2(127.1, 311.7));
            p += dot(p, p + 34.5);
            return fract(p.x * p.y);
        }

        vec3 acesFilm(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec2 sampleUv = vUv;
            vec3 shockGlow = vec3(0.0);
            float shockChroma = 0.0;

            for (int i = 0; i < 6; i++) {
                if (i >= uShockCount) break;
                vec4 w = uShockWaves[i];
                vec4 wc = uShockColors[i];
                vec2 delta = vUv - w.xy;
                delta.x *= uShockAspect;
                float r = length(delta);
                float ringDist = r - w.z;
                float thick = max(wc.w, 0.02);
                if (abs(ringDist) < thick) {
                    float t = ringDist / thick;
                    float env = (1.0 - t * t);
                    float waveRipple = sin(t * 9.42 + uTime * 22.0) * 0.25 + 0.75;
                    float disp = env * env * waveRipple * w.w;
                    vec2 nd = delta / max(r, 0.0005);
                    nd.x /= max(uShockAspect, 0.5);
                    sampleUv -= nd * disp * sin(t * 3.14159265);
                    float crest = pow(max(0.0, 1.0 - abs(t * 1.45)), 3.0);
                    shockGlow += wc.rgb * crest * w.w * 28.0;
                    shockChroma += env * w.w * 0.22;
                }
            }

            sampleUv = clamp(sampleUv, vec2(0.002), vec2(0.998));
            vec2 dir = sampleUv - vec2(0.5);
            float dist = length(dir);
            float totalChroma = uChromaAmount + shockChroma;

            vec3 sceneCol;
            if (totalChroma > 0.0005) {
                vec2 off = dir * totalChroma;
                sceneCol.r = texture(uScene, clamp(sampleUv + off, vec2(0.001), vec2(0.999))).r;
                sceneCol.g = texture(uScene, sampleUv).g;
                sceneCol.b = texture(uScene, clamp(sampleUv - off, vec2(0.001), vec2(0.999))).b;
            } else {
                sceneCol = texture(uScene, sampleUv).rgb;
            }

            vec3 bloomCol = texture(uBloom, sampleUv).rgb;
            vec3 hdr = sceneCol + bloomCol * uBloomStrength + shockGlow;

            // =========================================================================
            // CINEMATIC COLOR GRADING: ACES Filmic -> 3-Way Lift/Gamma/Gain -> S-Curve -> Vibrance
            // =========================================================================
            vec3 mapped = acesFilm(hdr * 0.98);
            mapped = pow(max(mapped, vec3(0.0001)), vec3(1.0 / 2.2));

            // 1. 3-Way Color Wheels: subtle cool twilight-teal shadow lift, crisp midtones, warm golden highlights
            float luma0 = dot(mapped, vec3(0.2126, 0.7152, 0.0722));
            float shWeight = pow(1.0 - clamp(luma0, 0.0, 1.0), 2.0);
            float hiWeight = pow(clamp(luma0, 0.0, 1.0), 1.8);
            vec3 liftTint = vec3(-0.016, -0.002, 0.026);   // Deep twilight slate-teal shadows
            vec3 gainTint = vec3(1.055, 1.012, 0.945);    // Warm golden sunset highlights
            mapped = mapped + liftTint * shWeight;
            mapped = pow(max(mapped, vec3(0.0001)), vec3(0.985, 0.995, 1.015)); // Midtone gamma balance
            mapped *= mix(vec3(1.0), gainTint, hiWeight);

            // 2. Gentle Filmic S-Curve Contrast (silky shadow toe & highlight shoulder)
            vec3 sCurve = mapped * mapped * (3.0 - 2.0 * mapped);
            mapped = mix(mapped, sCurve, 0.24);

            // 3. Selective Cinematic Vibrance (boosts subtle mid-saturation without clipping intense fire/ice)
            float maxC = max(mapped.r, max(mapped.g, mapped.b));
            float minC = min(mapped.r, min(mapped.g, mapped.b));
            float sat = maxC - minC;
            float luma1 = dot(mapped, vec3(0.2126, 0.7152, 0.0722));
            float vibBoost = 0.22 * (1.0 - clamp(sat * 1.4, 0.0, 1.0));
            mapped = mix(vec3(luma1), mapped, 1.0 + vibBoost);
            mapped = clamp(mapped, 0.0, 1.0);

            // Crisp manga speed lines during high-speed dash/flight/clashes
            if (uActionLines > 0.02 && dist > 0.20) {
                float angle = atan(dir.y, dir.x);
                float spokeCoord = (angle + 3.14159) * 16.0;
                float spokeId = floor(spokeCoord);
                float spokeFrac = abs(fract(spokeCoord) - 0.5) * 2.0;
                float frame = floor(uTime * 14.0);
                float seedA = hash21(vec2(spokeId, frame));
                float seedB = hash21(vec2(spokeId + 19.0, frame));
                float spokeOn = smoothstep(0.52, 0.60, seedA);
                float thickness = 0.18 + 0.34 * seedB;
                float width = 1.0 - smoothstep(thickness * 0.55, thickness, spokeFrac);
                float radial = smoothstep(0.26, 0.60, dist);
                float line = spokeOn * width * radial;
                vec3 lineCol = mix(vec3(0.97, 0.94, 0.88), vec3(0.05, 0.03, 0.09), step(0.86, seedB));
                mapped = mix(mapped, lineCol, line * uActionLines * 0.72);
            }

            // Ultra-fine cinema film grain (stronger subtly in mid-shadows, clean in brights)
            float grain = (hash21(gl_FragCoord.xy + fract(uTime * 17.3) * 120.0) - 0.5) * (0.016 + 0.010 * shWeight);
            mapped = clamp(mapped + grain, 0.0, 1.0);

            // Soft anamorphic optical vignette
            float vig = 1.0 - smoothstep(0.32, 0.96, dist);
            mapped *= mix(0.70, 1.0, vig);

            fragColor = vec4(mapped, 1.0);
        }
    """

    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)
            Log.e("GlShaders", "Program link failed: $log")
            error("GLSL program link failed: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            Log.e("GlShaders", "Shader compile failed: $log")
            error("GLSL compile failed: $log")
        }
        return shader
    }
}

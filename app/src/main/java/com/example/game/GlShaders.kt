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

        // Multi-point dynamic lighting for active elemental projectiles (up to 6 live lights)
        uniform int uProjLightCount;
        uniform vec3 uProjLightPos[6];
        uniform vec3 uProjLightColor[6];
        uniform float uProjLightIntensity[6];

        // -1 = Demon Slayer cel-shaded temple/fighters, 0 = Hinokami Fire, 1 = Hokusai Water, 2 = Stone/Earth, 3 = Wind
        uniform float uToonStyle;

        out vec4 fragColor;

        float hash21(vec2 p) {
            p = fract(p * vec2(127.1, 311.7));
            p += dot(p, p + 34.5);
            return fract(p.x * p.y);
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

        float sampleShadow(vec4 lightPos, vec3 N, vec3 L) {
            if (uHasShadows < 0.5) return 0.0;
            vec3 proj = lightPos.xyz / max(lightPos.w, 0.0001);
            proj = proj * 0.5 + 0.5;
            if (proj.z > 1.0 || proj.x < 0.0 || proj.x > 1.0 || proj.y < 0.0 || proj.y > 1.0) {
                return 0.0;
            }
            float bias = max(0.0042 * (1.0 - dot(N, L)), 0.0014);
            vec2 texelSize = vec2(1.0 / 1024.0);
            float shadow = 0.0;
            for (int x = -1; x <= 1; x++) {
                for (int y = -1; y <= 1; y++) {
                    float closest = texture(uShadowMap, proj.xy + vec2(float(x), float(y)) * texelSize).r;
                    shadow += (proj.z - bias > closest) ? 1.0 : 0.0;
                }
            }
            return shadow / 9.0;
        }

        // Authentic Demon Slayer / Ukiyo-e / Sumi-e Elemental Breathing Shader (Balanced HDR - zero whitewash!)
        vec4 shadeAnimeElement(vec3 N, vec3 V, vec3 L, float style) {
            float ndv = max(dot(N, V), 0.0);
            float ndl = dot(N, L) * 0.5 + 0.5;
            float band = smoothstep(0.30, 0.35, ndl) * 0.52 + smoothstep(0.64, 0.70, ndl) * 0.48;
            float inkEdge = smoothstep(0.20, 0.34, ndv);
            float hNorm = clamp(vLocalPos.y + 0.5, 0.0, 1.0); // 0 = base, 1 = tip

            vec3 outCol = uColor.rgb;
            float outAlpha = uColor.a;

            if (style < 0.5) {
                // REAL ROARING ANIME FIRE WALL (Hinokami Kagura): dense blazing curtain at base, wild licking flame tongues above!
                vec2 fuv = vec2(vWorldPos.x * 1.9 + vWorldPos.z * 1.9, vWorldPos.y * 2.1 - uTime * 5.8);
                float n = fbm2(fuv);
                float lick = fbm2(vec2(fuv.x * 3.1 + sin(uTime * 3.2) * 0.35, fuv.y * 1.45 - uTime * 4.4));
                float curl = sin(vWorldPos.x * 4.2 - vWorldPos.y * 3.1 - uTime * 8.2 + n * 4.5) * 0.5 + 0.5;
                float edgeSoft = 1.0 - smoothstep(0.32, 0.54, abs(vLocalPos.x));

                // Grounded inferno core stays solid across the lower wall (zero floating stick gaps!)
                float baseSolid = 1.0 - smoothstep(0.18, 0.52, hNorm);
                float heat = clamp((1.0 - hNorm * 0.80) * 0.72 + n * 0.38 + lick * 0.28 + curl * 0.14 - 0.10, 0.0, 1.15);

                vec3 sootInk = vec3(0.06, 0.008, 0.010);
                vec3 deepCrimson = vec3(0.42, 0.022, 0.012);
                vec3 roaringRed = vec3(0.95, 0.12, 0.015);
                vec3 blazeOrange = vec3(1.30, 0.44, 0.03);
                vec3 hotAmber = vec3(1.52, 0.84, 0.14);
                vec3 paleCore = vec3(1.70, 1.28, 0.48);

                outCol = deepCrimson;
                if (heat > 0.30) outCol = roaringRed;
                if (heat > 0.52) outCol = blazeOrange;
                if (heat > 0.74) outCol = hotAmber;
                if (heat > 0.96 && baseSolid > 0.18) outCol = paleCore;

                // Subtle ember darkening near very floor edge & flickering dark smoke curls at upper tips
                float baseChar = smoothstep(0.0, 0.14, hNorm);
                outCol = mix(deepCrimson * 0.65, outCol, 0.45 + 0.55 * baseChar);
                float tipNoise = n + lick * 0.45 + curl * 0.22;
                float tipCut = mix(smoothstep(hNorm * 0.92 - 0.08, hNorm * 0.92 + 0.16, tipNoise), 1.0, baseSolid);
                float smokeRim = smoothstep(0.12, 0.30, ndv) * smoothstep(0.08, 0.32, tipCut);
                outCol = mix(sootInk, outCol, mix(smokeRim, 1.0, baseSolid * 0.62));
                outAlpha = uColor.a * clamp(tipCut * (0.68 + 0.32 * edgeSoft), 0.0, 1.0);
                if (outAlpha < 0.07) discard;
            } else if (style < 1.5) {
                // REAL CRYSTALLINE GLACIER ICE & HOKUSAI WATER WALL: deep refractive indigo base, razor cyan facets, frost-white crests!
                vec2 wuv = vec2(vWorldPos.x * 1.65 + vWorldPos.z * 1.65 - uTime * 0.35, vWorldPos.y * 2.15 - uTime * 0.55);
                float n = fbm2(wuv);
                float vein = abs(valueNoise(wuv * 3.8) - valueNoise(wuv * 3.8 + vec2(0.14, 0.22)));
                float crackLine = 1.0 - smoothstep(0.014, 0.042, vein);
                float strata = sin(vWorldPos.y * 8.5 + n * 4.2 + vWorldPos.x * 2.4) * 0.5 + 0.5;
                float frostCrest = smoothstep(0.64, 0.90, hNorm + n * 0.22);
                float baseFrost = 1.0 - smoothstep(0.0, 0.20, hNorm);

                vec3 deepGlacier = vec3(0.025, 0.14, 0.42);
                vec3 crystalBlue = vec3(0.06, 0.46, 0.88);
                vec3 iceAqua = vec3(0.28, 0.82, 1.18);
                vec3 frostWhite = vec3(1.18, 1.38, 1.56);
                vec3 prussianEdge = vec3(0.02, 0.08, 0.26);

                float depthVal = clamp(band * 0.48 + strata * 0.34 + hNorm * 0.28, 0.0, 1.0);
                outCol = deepGlacier;
                if (depthVal > 0.32) outCol = crystalBlue;
                if (depthVal > 0.64) outCol = iceAqua;

                // Internal fractured ice veins & crisp diagonal frozen specular sheen
                outCol = mix(outCol, frostWhite, crackLine * 0.58 + frostCrest * 0.82 + baseFrost * 0.28);
                vec3 H = normalize(V + L);
                float sharpGlint = smoothstep(0.76, 0.83, max(dot(N, H), 0.0));
                float facetSheen = smoothstep(0.62, 0.80, abs(dot(N, normalize(vec3(0.4, 0.7, 0.5))))) * 0.24;
                float sparkle = smoothstep(0.94, 0.99, valueNoise(vWorldPos.xz * 12.0 + vWorldPos.y * 9.0 + uTime * 0.4));
                outCol += vec3(0.95, 1.18, 1.40) * (sharpGlint * 1.15 + facetSheen + sparkle * 0.85);

                // Subtle Fresnel icy rim + Prussian woodblock silhouette
                float fresnelIce = pow(max(1.0 - ndv, 0.0001), 2.4);
                outCol = mix(outCol, iceAqua * 1.25, fresnelIce * 0.48);
                outCol = mix(prussianEdge, outCol, smoothstep(0.14, 0.28, ndv));
                outAlpha = clamp(uColor.a * (0.76 + frostCrest * 0.20 + fresnelIce * 0.14), 0.0, 0.98);
            } else if (style < 2.5) {
                // REAL STRATIFIED BASALT & GRANITE ROCK WALL: heavy layered stone, grounded AO, recessed jade fissures!
                vec2 euv = vec2(vWorldPos.x * 2.1 + vWorldPos.z * 1.9, vWorldPos.y * 2.8);
                float rockN = fbm2(euv * 1.6);
                float grain = valueNoise(euv * 6.5);
                float strata = sin(vWorldPos.y * 7.2 + rockN * 3.8) * 0.5 + 0.5;
                float cell = abs(valueNoise(euv * 2.6) - valueNoise(euv * 2.6 + vec2(0.18, 0.14)));
                float fissure = 1.0 - smoothstep(0.012, 0.036, cell);
                float hatch = smoothstep(0.56, 0.66, sin((gl_FragCoord.x + gl_FragCoord.y) * 0.52) * 0.5 + 0.5);
                float baseAo = mix(0.42, 1.0, smoothstep(0.0, 0.28, hNorm));
                float dustTop = smoothstep(0.55, 0.88, max(N.y, 0.0));
                float pulse = 0.72 + 0.28 * sin(uTime * 4.2 + vWorldPos.y * 2.5);

                vec3 sumiCrevice = vec3(0.025, 0.022, 0.028);
                vec3 darkBasalt = vec3(0.11, 0.095, 0.085);
                vec3 midGranite = vec3(0.27, 0.22, 0.175);
                vec3 sunlitOchre = vec3(0.46, 0.37, 0.275);
                vec3 dustyRim = vec3(0.58, 0.49, 0.38);
                vec3 jadeVein = vec3(0.18, 1.10, 0.40) * pulse;

                float litStep = band * 0.82 + strata * 0.22 + (grain - 0.5) * 0.20;
                outCol = darkBasalt;
                if (litStep > 0.36) outCol = midGranite;
                if (litStep > 0.66) outCol = sunlitOchre;
                outCol = mix(outCol, dustyRim, dustTop * 0.55);
                if (litStep < 0.36) outCol = mix(outCol, sumiCrevice, hatch * 0.46);
                outCol *= baseAo;
                // Narrow recessed tectonic jade crack (dark edge framing glowing core)
                float crackEdge = 1.0 - smoothstep(0.028, 0.060, cell);
                outCol = mix(outCol, sumiCrevice, crackEdge * 0.55);
                outCol = mix(outCol, jadeVein, fissure * 0.86);
                outCol = mix(sumiCrevice, outCol, smoothstep(0.18, 0.30, ndv));
                outAlpha = 1.0;
            } else {
                // REAL SWEEPING WIND BREATHING GALE WALL: crisp calligraphy wind blades + swirling translucent mint streams!
                float angleW = (dot(vLocalPos.xz, vLocalPos.xz) > 0.0001) ? atan(vLocalPos.z, vLocalPos.x) : 0.0;
                float swirl = sin(angleW * 5.0 + vWorldPos.y * 7.2 - uTime * 13.0) * 0.5 + 0.5;
                float streak = fbm2(vec2(vWorldPos.x * 3.0 + uTime * 6.0, vWorldPos.y * 5.5 - uTime * 2.5));
                float cut = smoothstep(0.40, 0.52, swirl * 0.72 + streak * 0.50);
                float edgeFade = (1.0 - smoothstep(0.38, 0.55, abs(vLocalPos.x))) * smoothstep(0.0, 0.14, hNorm) * (1.0 - smoothstep(0.84, 1.0, hNorm));
                vec3 inkTeal = vec3(0.03, 0.15, 0.22);
                vec3 mintWind = vec3(0.26, 0.78, 0.74);
                vec3 bladeWhite = vec3(1.22, 1.38, 1.48);

                outCol = mix(mintWind, bladeWhite, cut);
                outCol = mix(inkTeal, outCol, smoothstep(0.16, 0.34, ndv));
                outAlpha = uColor.a * (0.20 + cut * 0.62) * (0.42 + 0.58 * edgeFade);
            }

            // Gentle hit-flash tint instead of stacking huge white bloom wash!
            outCol += uEmissive * 0.16;

            float dist = length(uCameraPos - vWorldPos);
            float fogFactor = clamp(exp(-pow(dist * uFogDensity, 1.5)), 0.0, 1.0);
            vec3 fogLinear = pow(max(uFogColor, vec3(0.0001)), vec3(2.2));
            return vec4(mix(fogLinear, outCol, fogFactor), clamp(outAlpha, 0.0, 1.0));
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 L = normalize(uLightDir);
            vec3 V = normalize(uCameraPos - vWorldPos);

            // Elemental VFX meshes route to authentic Ukiyo-e / Sumi-e Breathing Styles!
            if (uToonStyle >= -0.25) {
                fragColor = shadeAnimeElement(N, V, L, uToonStyle);
                return;
            }

            float metallic = clamp(uMaterial.x, 0.0, 1.0);
            float roughness = clamp(uMaterial.y, 0.06, 1.0);
            float emissiveMag = length(uEmissive);
            vec3 albedo = uColor.rgb;

            // Subtle carved stone tile & woodblock texture grain on low-emissive opaque temple geometry
            if (emissiveMag < 0.25 && uColor.a > 0.96) {
                float nA = valueNoise(vWorldPos.xz * 2.2 + vWorldPos.y * 0.8);
                float nB = valueNoise(vWorldPos.xz * 7.5 + vWorldPos.y * 3.1);
                float grain = (nA * 0.65 + nB * 0.35 - 0.5) * 0.09;
                albedo = clamp(albedo + grain * (1.0 - metallic * 0.5), 0.0, 1.0);
                if (vNormal.y > 0.72) {
                    float r = length(vWorldPos.xz);
                    float groove = smoothstep(0.025, 0.065, abs(fract(r * 0.58) - 0.5));
                    float spoke = (r > 0.001) ? smoothstep(0.018, 0.055, abs(fract(atan(vWorldPos.z, vWorldPos.x) * 2.546) - 0.5)) : 1.0;
                    float carved = 1.0 - groove * spoke;
                    albedo *= (1.0 - carved * 0.28);
                }
            }

            vec3 linearAlbedo = pow(max(albedo, vec3(0.001)), vec3(2.2));
            float ndl = max(dot(N, L), 0.0);
            float ndv = max(dot(N, V), 0.0);
            float shadow = sampleShadow(vLightSpacePos, N, L);

            // Demon Slayer 3-step NPR Cel-Shading: crisp hard ink bands, deep indigo shadows, warm sunset key!
            float litAmount = ndl * (1.0 - shadow * 0.88);
            float toonBand = smoothstep(0.16, 0.195, litAmount) * 0.50 + smoothstep(0.54, 0.575, litAmount) * 0.50;
            vec3 shadowTint = vec3(0.12, 0.095, 0.29);
            vec3 midTint = vec3(0.54, 0.38, 0.44);
            vec3 keyTint = vec3(1.36, 0.98, 0.64);
            vec3 celTint = mix(shadowTint, midTint, clamp(toonBand * 2.0, 0.0, 1.0));
            celTint = mix(celTint, keyTint, clamp((toonBand - 0.5) * 2.0, 0.0, 1.0));
            vec3 colorOut = linearAlbedo * celTint;

            // Woodblock diagonal sumi-e cross-hatching etched into deep shadow bands!
            if (toonBand < 0.28 && emissiveMag < 0.2 && uColor.a > 0.96) {
                float hatch = smoothstep(0.62, 0.70, sin((gl_FragCoord.x + gl_FragCoord.y) * 0.52) * 0.5 + 0.5);
                colorOut *= mix(1.0, 0.70, hatch * 0.55);
            }

            // Crisp anime specular pop on gold trim, polished temple tiles & glossy armor
            vec3 H = normalize(V + L);
            float specCut = mix(0.90, 0.76, metallic * (1.0 - roughness * 0.5));
            float specPop = smoothstep(specCut, specCut + 0.04, max(dot(N, H), 0.0)) * (1.0 - shadow * 0.7);
            colorOut += mix(vec3(0.52, 0.44, 0.34), vec3(1.92, 1.54, 0.84), metallic) * specPop * (0.30 + metallic * 0.78);

            // Primary dynamic burst/clash point light (quantized softly into cel-lit anime flash!)
            vec3 toGlow = uGlowPos - vWorldPos;
            float glowDist = length(toGlow);
            vec3 Lg = toGlow / max(glowDist, 0.01);
            float gAtten = uGlowIntensity / (1.0 + glowDist * glowDist * 0.16);
            float gStep = smoothstep(0.06, 0.18, max(dot(N, Lg), 0.0));
            colorOut += linearAlbedo * uGlowColor * gAtten * (0.35 + gStep * 0.95);

            // 6 live dynamic elemental wall & projectile lights painted as vivid cel-lit splashes across temple & robes!
            for (int i = 0; i < 6; i++) {
                if (i >= uProjLightCount) break;
                vec3 toP = uProjLightPos[i] - vWorldPos;
                float d2 = dot(toP, toP);
                if (d2 > 160.0) continue;
                float d = sqrt(max(d2, 0.001));
                vec3 Lp = toP / d;
                float pAtten = uProjLightIntensity[i] / (1.0 + d2 * 0.19);
                float pStep = smoothstep(0.08, 0.24, max(dot(N, Lp), 0.0));
                vec3 pHp = normalize(V + Lp);
                float pSpec = smoothstep(0.82, 0.87, max(dot(N, pHp), 0.0)) * (0.28 + metallic * 0.65);
                colorOut += (linearAlbedo * pStep * 1.25 + vec3(pSpec * 0.70)) * uProjLightColor[i] * pAtten;
            }

            // Crisp warm-sunset / cool-indigo anime rim light
            float rimStep = smoothstep(0.55, 0.61, 1.0 - ndv);
            float hemi = N.y * 0.5 + 0.5;
            colorOut += mix(vec3(0.18, 0.34, 0.74), vec3(1.02, 0.56, 0.20), hemi) * rimStep * 0.46;

            // Subtle graphic ink edge darkening on grazing world silhouettes (low-emissive opaque surfaces)
            if (emissiveMag < 0.3 && uColor.a > 0.96 && vNormal.y < 0.82) {
                float inkContour = smoothstep(0.14, 0.24, ndv);
                colorOut = mix(vec3(0.025, 0.02, 0.045), colorOut, inkContour);
            }

            vec3 emissiveLin = pow(max(uEmissive, vec3(0.0)), vec3(1.45)) * 1.08;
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

            // Woodblock layered dusk palette: Prussian indigo -> twilight plum -> vermilion scroll glow
            vec3 lowerVoid = vec3(0.014, 0.018, 0.052);
            vec3 horizonVermilion = vec3(0.56, 0.14, 0.09);
            vec3 horizonPlum = vec3(0.20, 0.065, 0.18);
            vec3 midIndigo = vec3(0.032, 0.058, 0.17);
            vec3 zenith = vec3(0.008, 0.016, 0.052);

            vec3 col = mix(lowerVoid, horizonVermilion, smoothstep(0.35, 0.49, h));
            col = mix(col, horizonPlum, smoothstep(0.49, 0.58, h));
            col = mix(col, midIndigo, smoothstep(0.56, 0.72, h));
            col = mix(col, zenith, smoothstep(0.71, 0.95, h));

            // Graphic crimson-gold painted solar disk (ukiyo-e sun emblem!)
            vec3 sunDir = normalize(vec3(-0.55, 0.21, -0.80));
            float sunDot = max(dot(d, sunDir), 0.0001);
            col += vec3(0.68, 0.22, 0.06) * pow(sunDot, 7.0) * 0.40;
            col += vec3(1.10, 0.48, 0.16) * pow(sunDot, 40.0) * 0.62;
            float sunDisk = smoothstep(0.9965, 0.9980, sunDot);
            col = mix(col, vec3(2.25, 1.65, 0.95), sunDisk);

            // Crisp cel-banded ukiyo-e cloud silhouettes with golden bottom rims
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

            // Swirling ink-wash cloud sea below floating temple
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

            // Convert authored sRGB woodblock palette to linear HDR so the composite pass keeps
            // deep indigo shadows and saturated sunset colors instead of washing them out.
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

            vec3 mapped = acesFilm(hdr * 0.94);
            mapped = pow(max(mapped, vec3(0.0001)), vec3(1.0 / 2.2));

            // Crisp Demon Slayer manga focus lines (tapered ink wedges radiating from screen edges)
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

            // Subtle traditional Japanese washi rice-paper grain texture
            float paper = (hash21(floor(gl_FragCoord.xy * 0.5) + floor(uTime * 1.5)) - 0.5) * 0.028;
            mapped = clamp(mapped + paper, 0.0, 1.0);

            float vig = 1.0 - smoothstep(0.34, 0.95, dist);
            mapped *= mix(0.72, 1.0, vig);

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

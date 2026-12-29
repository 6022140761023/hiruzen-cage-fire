package com.lyn.hiruzencagefire.client;

import com.lyn.hiruzencagefire.network.CastVisual.Kind;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import com.mojang.math.Matrix4f;

import static java.lang.Math.*;

/**
 * Large-area suppression fire tornado (火龙卷) for MAGMA (土龙炎流) only.
 * Pure client-side VFX; server damage & hit box untouched.
 *
 * Vivid bright-red + bright-yellow fire tornado (1.3.4: saturated vermilion body + crisp lemon-yellow
 * spiral flame tongues). Textures carry pure grayscale flame-tongue luminance and tints carry zero blue
 * channel, so alpha and additive layering can only shift red toward yellow — never milky white.
 */
final class FireTornado {
    private FireTornado() {}

    private static RenderType texType(String name, String file) {
        ResourceLocation tex = new ResourceLocation("hiruzencagefire", "textures/fx/" + file);
        return RenderType.create(
                name,
                DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS,
                1 << 20,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeEntityTranslucentEmissiveShader))
                        .setTextureState(new RenderStateShard.TextureStateShard(tex, true, false))
                        .setTransparencyState(new RenderStateShard.TransparencyStateShard(
                                name + "_alpha",
                                () -> {
                                    RenderSystem.enableBlend();
                                    RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                                            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                                },
                                () -> {
                                    RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                                            GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                                    RenderSystem.disableBlend();
                                }))
                        .setDepthTestState(new RenderStateShard.DepthTestStateShard("<=", 515))
                        .setCullState(new RenderStateShard.CullStateShard(false))
                        .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, false))
                        .createCompositeState(false));
    }

    private static final RenderType VORTEX = texType("hiruzen_vortex_tex", "fire_vortex.png");
    private static final RenderType CORE = texType("hiruzen_core_tex", "fire_core_stream.png");

    private static final RenderType ADD = RenderType.create(
            "hiruzencagefire_fire_add",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            1 << 20,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionColorShader))
                    .setTextureState(new RenderStateShard.EmptyTextureStateShard(() -> {}, () -> {}))
                    .setTransparencyState(new RenderStateShard.TransparencyStateShard(
                            "hiruzen_fire_add_blend",
                            () -> {
                                RenderSystem.enableBlend();
                                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                            },
                            () -> {
                                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                                RenderSystem.disableBlend();
                            }))
                    .setDepthTestState(new RenderStateShard.DepthTestStateShard("<=", 515))
                    .setCullState(new RenderStateShard.CullStateShard(false))
                    .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, false))
                    .createCompositeState(false));

    private static final MultiBufferSource.BufferSource LOCAL = MultiBufferSource.immediate(new BufferBuilder(1 << 20));

    private record AV(Vec3 p, int rgb, double a) {}

    private static Vec3 sideOf(Vec3 axis) {
        return abs(axis.y) > .995 ? new Vec3(1, 0, 0) : axis.cross(new Vec3(0, 1, 0)).normalize();
    }

    private static double smooth01(double x) {
        x = max(0, min(1, x));
        return x * x * (3 - 2 * x);
    }

    private static double sat(double x) {
        return max(0, min(1, x));
    }

    private static int mix(int a, int b, double x) {
        int t = (int) (sat(x) * 256);
        return (((a & 0xff00ff) * (256 - t) + (b & 0xff00ff) * t) >>> 8 & 0xff00ff)
                | (((a & 0xff00) * (256 - t) + (b & 0xff00) * t) >>> 8 & 0xff00);
    }

    private static void tVert(VertexConsumer out, Matrix4f mat, Vec3 p, int rgb, double a, double masterAlpha,
                              float u, float v) {
        int al = (int) (255 * sat(a * masterAlpha));
        out.vertex(mat, (float) p.x, (float) p.y, (float) p.z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, al)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0, 1, 0)
                .endVertex();
    }

    /**
     * Continuous turbulent funnel shell. Integer harmonics in theta and integer band arms -> seam-free.
     * Spiral bands modulate alpha and vertex tint; exponent bandPow shapes narrow bright arms + wide channels.
     */
    private static void shell(VertexConsumer out, Matrix4f mat, Vec3 eye, Vec3 fH, Vec3 right, double masterAlpha,
                              double openK, double groundY, double lift, double age,
                              double rx0, double rx1, double ry0, double ry1, double cyMouth, double cyFront,
                              double expR, double cyRamp, double dStart, double dEnd,
                              double dispAmp, int arms, double bandTwist, double bandPhase, double bandSpin,
                              double minA, double maxA, double bandPow,
                              double uRepeat, double vRepeat,
                              double flowSpeed, double texSpin, int tintShadow, int tintBright,
                              double overallAlpha, int rows, int sides, double tailFade) {
        Vec3[][] P = new Vec3[rows + 1][sides + 1];
        double[][] A = new double[rows + 1][sides + 1];
        int[][] C = new int[rows + 1][sides + 1];
        double[][] U = new double[rows + 1][sides + 1];
        double[][] Vv = new double[rows + 1][sides + 1];

        for (int r = 0; r <= rows; r++) {
            double u = r / (double) rows;
            double endFade = smooth01(u / 0.05) * smooth01((1 - u) / 0.015);

            for (int i = 0; i <= sides; i++) {
                double theta = i * (2 * PI) / sides;
                P[r][i] = shellSurface(fH, right, rx0, rx1, ry0, ry1, cyMouth, cyFront, expR, cyRamp,
                        dStart, dEnd, dispAmp, groundY, lift, openK, age, u, theta, 0.0);

                double band = 0.5 + 0.5 * sin(arms * theta + bandTwist * u + bandPhase - age * bandSpin);
                double bandA = minA + (maxA - minA) * pow(band, bandPow);
                A[r][i] = bandA * endFade * overallAlpha;
                C[r][i] = mix(tintShadow, tintBright, smooth01((band - 0.2) / 0.6));
                U[r][i] = (i / (double) sides) * uRepeat - age * texSpin;
                Vv[r][i] = u * vRepeat - age * flowSpeed;
            }
        }
        int nq = rows * sides;
        double[] qd = new double[nq];
        Integer[] order = new Integer[nq];
        for (int r = 0; r < rows; r++) {
            for (int i = 0; i < sides; i++) {
                int idx = r * sides + i;
                Vec3 c = P[r][i].add(P[r + 1][i + 1]).scale(0.5);
                qd[idx] = c.distanceToSqr(eye);
                order[idx] = idx;
            }
        }
        java.util.Arrays.sort(order, (a, b) -> Double.compare(qd[b], qd[a]));
        for (int idx : order) {
            int r = idx / sides, i = idx % sides;
            tVert(out, mat, P[r][i], C[r][i], A[r][i], masterAlpha, (float) U[r][i], (float) Vv[r][i]);
            tVert(out, mat, P[r][i + 1], C[r][i + 1], A[r][i + 1], masterAlpha, (float) U[r][i + 1], (float) Vv[r][i + 1]);
            tVert(out, mat, P[r + 1][i + 1], C[r + 1][i + 1], A[r + 1][i + 1], masterAlpha, (float) U[r + 1][i + 1], (float) Vv[r + 1][i + 1]);
            tVert(out, mat, P[r + 1][i], C[r + 1][i], A[r + 1][i], masterAlpha, (float) U[r + 1][i], (float) Vv[r + 1][i]);
        }
    }

    /** Exact point on a turbulent shell surface; radialExtra lifts decals/lane tongues cleanly off it. */
    private static Vec3 shellSurface(Vec3 fH, Vec3 right, double rx0, double rx1, double ry0, double ry1,
                                     double cyMouth, double cyFront, double expR, double cyRamp,
                                     double dStart, double dEnd, double dispAmp, double groundY, double lift, double openK,
                                     double age, double u, double theta, double radialExtra) {
        // Closed ellipsoid dome over the last 20% of length -> radius reaches exact 0 at u=1 (no open pipe mouth).
        double dBase = dStart + (dEnd - dStart) * u;
        double noseK = 1.0;
        if (u > 0.80) {
            double q = (u - 0.80) / 0.20;
            double ang = q * PI * 0.5;
            noseK = cos(ang);
            double d0 = dStart + (dEnd - dStart) * 0.80;
            dBase = d0 + (dEnd - d0) * sin(ang);
        }
        double baseRx = (rx0 + (rx1 - rx0) * pow(u, expR)) * openK * noseK + radialExtra * noseK;
        double baseRy = (ry0 + (ry1 - ry0) * pow(u, expR)) * openK * noseK + radialExtra * noseK;
        double cy = cyMouth + (cyFront - cyMouth) * smooth01(u / cyRamp) + lift;
        double bump = sin(3 * theta + 4.5 * u - age * 0.9) * 0.50
                + sin(5 * theta - 7 * u + age * 1.1) * 0.32
                + sin(8 * theta + 11 * u - age * 1.35) * 0.18;
        double flowB = sin(2 * theta + 9 * u - age * 1.6) * 0.25;
        double swell = 1 + dispAmp * (bump + flowB);
        double rx = baseRx * swell;
        double ry = baseRy * swell;
        return fH.scale(dBase).add(right.scale(rx * cos(theta))).add(0, cy + ry * sin(theta), 0);
    }

    /** Horizontal flowing ground fire sheet (polar grid with planar continuous UVs, alpha -> 0 at rim). */
    private static void groundFireSheet(VertexConsumer out, Matrix4f mat, Vec3 fH, Vec3 right, double masterAlpha,
                                        double frontD, double openK, double groundY, double age) {
        Vec3 center = fH.scale(max(1.5, frontD * 0.52)).add(0, groundY + 0.12, 0);
        double radX = 13.4 * openK, radF = frontD * 0.62 + 3.0;
        int rings = 10, sides = 44;
        Vec3[][] P = new Vec3[rings + 1][sides];
        double[][] A = new double[rings + 1][sides];
        double[][] U = new double[rings + 1][sides];
        double[][] Vv = new double[rings + 1][sides];
        for (int r = 0; r <= rings; r++) {
            double q = r / (double) rings;
            for (int j = 0; j < sides; j++) {
                double a = j * (2 * PI) / sides;
                double ox = cos(a) * radX * q, oz = sin(a) * radF * q;
                P[r][j] = center.add(right.scale(ox)).add(fH.scale(oz));
                A[r][j] = 0.90 * pow(1 - q, 1.3) * (0.35 + 0.65 * openK);
                U[r][j] = ox * 0.17 + age * 0.06;
                Vv[r][j] = oz * 0.17 - age * 0.13;
            }
        }
        int[] C = new int[rings + 1];
        for (int r = 0; r <= rings; r++) C[r] = mix(0xff8200, 0xff2600, pow(r / (double) rings, 0.8));
        for (int r = 0; r < rings; r++) {
            for (int j = 0; j < sides; j++) {
                int k = (j + 1) % sides;
                tVert(out, mat, P[r][j], C[r], A[r][j], masterAlpha, (float) U[r][j], (float) Vv[r][j]);
                tVert(out, mat, P[r][k], C[r], A[r][k], masterAlpha, (float) U[r][k], (float) Vv[r][k]);
                tVert(out, mat, P[r + 1][k], C[r + 1], A[r + 1][k], masterAlpha, (float) U[r + 1][k], (float) Vv[r + 1][k]);
                tVert(out, mat, P[r + 1][j], C[r + 1], A[r + 1][j], masterAlpha, (float) U[r + 1][j], (float) Vv[r + 1][j]);
            }
        }
    }

    private static void vertA(VertexConsumer out, Matrix4f mat, AV v, double masterAlpha) {
        int al = (int) (255 * sat(v.a * masterAlpha));
        out.vertex(mat, (float) v.p.x, (float) v.p.y, (float) v.p.z)
                .color(v.rgb >> 16 & 255, v.rgb >> 8 & 255, v.rgb & 255, al)
                .endVertex();
    }

    private static void quadA(VertexConsumer out, Matrix4f mat, AV a, AV b, AV c, AV d, double masterAlpha) {
        if (a.a + b.a + c.a + d.a <= 0.001 || masterAlpha <= 0.001) return;
        vertA(out, mat, a, masterAlpha);
        vertA(out, mat, b, masterAlpha);
        vertA(out, mat, c, masterAlpha);
        vertA(out, mat, d, masterAlpha);
    }

    private static void softGlow(VertexConsumer out, Matrix4f mat, Vec3 eye, double masterAlpha,
                                 Vec3 center, double radius, int rgb, double alpha, double nearFade) {
        double camDist = center.distanceTo(eye);
        double local = alpha * smooth01((camDist - 2.0) / max(0.5, nearFade));
        if (local < 0.003 || radius < 0.05) return;
        Vec3 axis = eye.subtract(center).normalize();
        Vec3 u = sideOf(axis), v = u.cross(axis).normalize();
        int rings = 4, sides = 16;
        AV[][] grid = new AV[rings + 1][sides];
        for (int r = 0; r <= rings; r++) {
            double q = r / (double) rings;
            double rad = radius * q;
            double a = local * pow(1 - q, 1.8);
            for (int j = 0; j < sides; j++) {
                double ang = j * (2 * PI) / sides;
                Vec3 p = center.add(u.scale(cos(ang) * rad)).add(v.scale(sin(ang) * rad));
                grid[r][j] = new AV(p, rgb, a);
            }
        }
        for (int r = 0; r < rings; r++) {
            for (int j = 0; j < sides; j++) {
                int k = (j + 1) % sides;
                quadA(out, mat, grid[r][j], grid[r][k], grid[r + 1][k], grid[r + 1][j], masterAlpha);
            }
        }
    }

    private static void addRibbon(VertexConsumer out, Matrix4f mat, Vec3 eye, double masterAlpha,
                                  Vec3[] pts, double[] halfW, int coreCol, int edgeCol, double[] peakA) {
        int n = pts.length;
        AV[][] cross = new AV[n][3];
        Vec3 prevB = null;
        for (int i = 0; i < n; i++) {
            Vec3 t = pts[min(n - 1, i + 1)].subtract(pts[max(0, i - 1)]);
            if (t.lengthSqr() < 1e-8) t = new Vec3(1, 0, 0);
            t = t.normalize();
            Vec3 view = eye.subtract(pts[i]);
            if (view.lengthSqr() < 1e-6) view = new Vec3(0, 1, 0);
            Vec3 b = t.cross(view);
            if (b.lengthSqr() < 1e-8) b = t.cross(new Vec3(0, 1, 0));
            if (b.lengthSqr() < 1e-8) b = new Vec3(0, 0, 1);
            b = b.normalize();
            if (prevB != null && b.dot(prevB) < 0) b = b.scale(-1);
            prevB = b;
            double w = max(0.0, halfW[i]);
            double a = max(0.0, peakA[i]);
            cross[i][0] = new AV(pts[i].add(b.scale(w)), edgeCol, 0);
            cross[i][1] = new AV(pts[i], coreCol, a);
            cross[i][2] = new AV(pts[i].subtract(b.scale(w)), edgeCol, 0);
        }
        for (int i = 0; i < n - 1; i++) {
            for (int r = 0; r < 2; r++) quadA(out, mat, cross[i][r], cross[i][r + 1], cross[i + 1][r + 1], cross[i + 1][r], masterAlpha);
        }
    }

    /** Independent integer avalanche hash -> [0,1), avoids lattice correlation between u and theta. */
    private static double hash01(int seed) {
        int x = seed * 0x9E3779B1;
        x ^= (x >>> 16);
        x *= 0x85EBCA6B;
        x ^= (x >>> 13);
        x *= 0xC2B2AE35;
        x ^= (x >>> 16);
        return (x & 0xFFFFFF) / 16777216.0;
    }

    /** Single non-overlapping 4-column flame tongue strip: bright-red side borders + solid lemon-yellow core. */
    private static void drawTwoToneTongue(VertexConsumer out, Matrix4f mat, Vec3 fH, Vec3 right,
                                          double frontD, double openK, double groundY, double lift, double age,
                                          double uBase, double spanU, double thetaBase, double halfW, double peel,
                                          double uFade, double masterAlpha) {
        if (uFade <= 0.01 || masterAlpha <= 0.01) return;
        int seg = 9;
        Vec3[][] rows = new Vec3[seg + 1][4];
        int[][] cols = new int[seg + 1][4];
        double[] alphas = new double[seg + 1];
        Vec3[] centers = new Vec3[seg + 1];
        Vec3[] normals = new Vec3[seg + 1];
        for (int s = 0; s <= seg; s++) {
            double f = s / (double) seg;
            double u = min(0.985, uBase + spanU * f);
            double theta = thetaBase - 5.0 * spanU * f;
            double liftR = peel * pow(f, 1.4);
            centers[s] = shellSurface(fH, right, 0.80, 8.60, 0.48, 3.95, 0.04, groundY + 3.85,
                    0.58, 0.95, 1.05, frontD * 1.03, 0.18, groundY, lift, openK, age, u, theta, liftR);
            normals[s] = right.scale(cos(theta)).add(0, sin(theta) * 0.78 + 0.22, 0).normalize();
        }
        for (int s = 0; s <= seg; s++) {
            double f = s / (double) seg;
            Vec3 prev = centers[max(0, s - 1)], next = centers[min(seg, s + 1)];
            Vec3 dir = next.subtract(prev);
            if (dir.lengthSqr() < 1e-8) dir = fH;
            Vec3 side = dir.cross(normals[s]);
            if (side.lengthSqr() < 1e-8) side = right;
            side = side.normalize();
            double w = halfW * openK * pow(1 - f, 0.78) * (1 + 0.45 * sin(PI * f)) * uFade + 0.002;
            Vec3 c = centers[s].add(normals[s].scale(0.12));
            rows[s][0] = c.add(side.scale(w));
            rows[s][1] = c.add(side.scale(w * 0.55)).add(normals[s].scale(w * 0.12));
            rows[s][2] = c.subtract(side.scale(w * 0.55)).add(normals[s].scale(w * 0.12));
            rows[s][3] = c.subtract(side.scale(w));
            // Red border tints slightly orange near root, tip border pure scarlet; inner yellow stays bright lemon.
            int borderCol = mix(0xff4800, 0xff1c00, smooth01(f * 1.6));
            int coreCol = mix(0xffd000, 0xffea00, smooth01(sin(PI * min(1.0, f * 1.2))));
            cols[s][0] = borderCol;
            cols[s][1] = coreCol;
            cols[s][2] = coreCol;
            cols[s][3] = borderCol;
            alphas[s] = 0.97 * uFade;
        }
        for (int s = 0; s < seg; s++) {
            float v0 = (float) (s / (double) seg * 0.75 - age * 0.28);
            float v1 = (float) ((s + 1) / (double) seg * 0.75 - age * 0.28);
            float ub = (float) ((thetaBase * 0.13) % 0.6);
            float u0 = ub, u1 = ub + 0.12f, u2 = ub + 0.20f, u3 = ub + 0.32f;
            for (int c = 0; c < 3; c++) {
                float ua = c == 0 ? u0 : (c == 1 ? u1 : u2);
                float uc = c == 0 ? u1 : (c == 1 ? u2 : u3);
                tVert(out, mat, rows[s][c], cols[s][c], alphas[s], masterAlpha, ua, v0);
                tVert(out, mat, rows[s + 1][c], cols[s + 1][c], alphas[s + 1], masterAlpha, ua, v1);
                tVert(out, mat, rows[s + 1][c + 1], cols[s + 1][c + 1], alphas[s + 1], masterAlpha, uc, v1);
                tVert(out, mat, rows[s][c + 1], cols[s][c + 1], alphas[s], masterAlpha, uc, v0);
            }
        }
    }

    private record TongueSpec(double uBase, double spanU, double thetaBase, double halfW, double peel, double uFade, double distSq) {}

    private static void drawTongueSwarm(VertexConsumer out, Matrix4f mat, Vec3 eye, Vec3 fH, Vec3 right,
                                        double frontD, double openK, double groundY, double lift, double age,
                                        double masterAlpha) {
        int count = 62;
        java.util.List<TongueSpec> specs = new java.util.ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double r1 = hash01(i * 5 + 11);
            double r2 = hash01(i * 5 + 12);
            double r3 = hash01(i * 5 + 13);
            double r4 = hash01(i * 5 + 14);
            double uBase = (0.03 + r1 * 0.82 + age * 0.0038) % 0.86 + 0.02;
            double uFade = smooth01((uBase - 0.02) / 0.06) * smooth01((0.93 - uBase) / 0.11);
            double spanU = 0.11 + 0.11 * r2;
            double thetaBase = r4 * 2 * PI + age * 0.10 - uBase * 1.8;
            double halfW = 0.46 + 0.40 * r3;
            double peel = 0.18 + 0.38 * r2;
            double uMid = min(0.98, uBase + spanU * 0.5);
            double thMid = thetaBase - 2.5 * spanU;
            Vec3 midP = shellSurface(fH, right, 0.80, 8.60, 0.48, 3.95, 0.04, groundY + 3.85,
                    0.58, 0.95, 1.05, frontD * 1.03, 0.18, groundY, lift, openK, age, uMid, thMid, peel * 0.3);
            specs.add(new TongueSpec(uBase, spanU, thetaBase, halfW, peel, uFade, midP.distanceToSqr(eye)));
        }
        specs.sort((a, b) -> Double.compare(b.distSq(), a.distSq()));
        for (TongueSpec s : specs) {
            drawTwoToneTongue(out, mat, fH, right, frontD, openK, groundY, lift, age,
                    s.uBase(), s.spanU(), s.thetaBase(), s.halfW(), s.peel(), s.uFade(), masterAlpha);
        }
    }

    private static Vec3 funnelPoint(Vec3 fH, Vec3 right, double frontD, double openK, double groundY,
                                    double lift, double u, double theta, double radialK) {
        double d = 1.05 + max(0.2, frontD - 1.05) * u;
        double rx = (0.70 + 7.90 * pow(u, 0.58)) * openK * radialK;
        double ry = (0.45 + 3.55 * pow(u, 0.62)) * openK * radialK;
        double cy = (groundY + 3.75) * smooth01(u / 0.85) + lift;
        return fH.scale(d).add(right.scale(rx * cos(theta))).add(0, cy + ry * sin(theta), 0);
    }

    static void draw(PoseStack pose, MultiBufferSource batch, Vec3 eye, Vec3 target, Vec3 fH, double age, double groundY) {
        double length = max(8.0, target.dot(fH));
        double impact = Kind.MAGMA.impact, life = Kind.MAGMA.life;
        double dissolve = age > life - 24 ? smooth01((age - (life - 24)) / 24.0) : 0;
        double masterAlpha = 1.0 - dissolve;
        if (masterAlpha <= 0.004) return;

        double openK = smooth01(age / (impact * 0.85)) * (1 - 0.08 * dissolve);
        double frontD = length * Kind.MAGMA.front(age);
        double lift = dissolve * 2.2;
        Vec3 right = sideOf(fH);
        Matrix4f mat = pose.last().pose();

        // Pass 1: Flowing ground fire sheet (~27 m wide sea of fire on the ground).
        VertexConsumer ground = LOCAL.getBuffer(VORTEX);
        groundFireSheet(ground, mat, fH, right, masterAlpha, frontD, openK, groundY, age);
        LOCAL.endBatch(VORTEX);

        // Pass 2: Concentric blazing bright-yellow core filling the funnel interior (centerline matches outer body).
        VertexConsumer core = LOCAL.getBuffer(CORE);
        shell(core, mat, eye, fH, right, masterAlpha, openK, groundY, lift, age,
                0.58, 6.40, 0.62, 3.15, 0.04, groundY + 3.85,
                0.58, 0.95, 0.45, frontD * 0.97,
                0.16, 4, 3.0, 0.4, 0.55,
                0.88, 1.0, 1.0, 2.0, 2.0,
                0.38, 0.04, 0xffb800, 0xffe800, 1.0,
                28, 40, 0.18);
        LOCAL.endBatch(CORE);

        // Pass 3 + 4: Dense churning bright-red vortex wall, then 54 sharp two-tone flame tongues spiraling around it.
        VertexConsumer vortex = LOCAL.getBuffer(VORTEX);
        shell(vortex, mat, eye, fH, right, masterAlpha, openK, groundY, lift, age,
                0.80, 8.60, 0.48, 3.95, 0.04, groundY + 3.85,
                0.58, 0.95, 1.05, frontD * 1.03,
                0.18, 5, 9.2, 0.0, 0.55,
                0.80, 1.0, 1.0, 4.0, 3.0,
                0.32, 0.05, 0xd01000, 0xff2200, 1.0,
                38, 60, 0.26);
        drawTongueSwarm(vortex, mat, eye, fH, right, frontD, openK, groundY, lift, age, masterAlpha);
        LOCAL.endBatch(VORTEX);

        // Pass 5: Zero-blue red heat bloom & crisp rising sparks (no milky additive whitening).
        VertexConsumer add = LOCAL.getBuffer(ADD);
        softGlow(add, mat, eye, masterAlpha, fH.scale(1.3).add(0, 0.08 + lift * 0.2, 0), 2.6 * openK + 0.3, 0xff3800, 0.24, 3.5);
        for (int i = 0; i < 4; i++) {
            double u = 0.28 + i * 0.2;
            Vec3 gc = funnelPoint(fH, right, frontD, openK, groundY, lift, u, 0, 0);
            softGlow(add, mat, eye, masterAlpha, gc, (3.2 + 1.6 * u) * openK, 0xff2800, 0.07, 4.5);
        }

        for (int i = 0; i < 48; i++) {
            double cyc = (age * 0.026 + i * 0.137) % 1;
            double u = 0.12 + ((i * 0.23) % 0.82);
            double theta = i * 2.39996 + age * 0.24 - age * 0.3;
            Vec3 base = funnelPoint(fH, right, frontD, openK, groundY, lift, u, theta, 1.14 + 0.3 * ((i * 0.37) % 1));
            Vec3 p = base.add(0, cyc * (3.2 + (i % 4) * 0.65), 0);
            double fade = 1 - cyc;
            Vec3[] pts = {p, p.add(0, 0.22, 0), p.add(0, 0.48, 0)};
            double[] hw = {0.05 * fade, 0.075 * fade, 0.01};
            double[] pa = {0, 0.78 * fade, 0};
            addRibbon(add, mat, eye, masterAlpha, pts, hw, 0xffe800, 0xff3800, pa);
        }
        LOCAL.endBatch(ADD);
    }
}

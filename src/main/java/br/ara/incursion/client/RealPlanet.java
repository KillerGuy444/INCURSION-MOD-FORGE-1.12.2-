package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Planeta realista: superfície HD, nuvens, atmosfera e fragmentação em placas. */
final class RealPlanet {
    private static final int LON = 160, LAT = 80, PIECE = 8;
    private static final double[][][] N = new double[LON + 1][LAT + 1][];
    private static final ResourceLocation CLOUDS = new ResourceLocation("incursion:textures/planets/nuvens.png");

    static {
        for (int i = 0; i <= LON; i++) {
            for (int j = 0; j <= LAT; j++) {
                double lat = Math.PI * j / LAT - Math.PI / 2, lon = 2 * Math.PI * i / LON;
                N[i][j] = new double[]{Math.cos(lat) * Math.cos(lon), Math.sin(lat), -Math.cos(lat) * Math.sin(lon)};
            }
        }
    }

    /** Parâmetros de um desenho. */
    static final class Draw {
        PlanetStyle style;
        double x, y, z, radius, spin;
        /** compressão de distância (0 = desligada) */
        double limit;
        float alpha = 1;
        /** base se soltando, 0 a 1 */
        double crumble;
        /** explosão completa, 0 a 1, começando pelo lado +x (ou -x se mirrored) */
        double burst;
        boolean mirrored;
        /** pedaços se juntando: 1 = inteiro */
        double gather = 1;
        /** -1 = todas as placas; 0 ou 1 = só metade delas */
        int parity = -1;
        /** atmosfera pegando fogo, 0 a 1 */
        float fire;
        /** esmagamento contra o plano x = planeX: 1, -1 ou 0 */
        int squash;
        double planeX;
    }

    private static final java.util.Map<ResourceLocation, double[][]> RELIEF = new java.util.HashMap<>();

    private RealPlanet() {}

    private static final class BufferedHeights {
        java.awt.image.BufferedImage image;
    }

    private static BufferedHeights read(ResourceLocation location) {
        try (java.io.InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(location)
                .getInputStream()) {
            BufferedHeights result = new BufferedHeights();
            result.image = net.minecraft.client.renderer.texture.TextureUtil.readBufferedImage(in);
            return result;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** Montanhas de verdade na silhueta, tiradas do brilho da textura. */
    private static double[][] relief(ResourceLocation texture) {
        double[][] h = RELIEF.get(texture);
        if (h != null) {
            return h;
        }
        h = new double[LON + 1][LAT + 1];
        // mapa de altura próprio; sem ele, usa o brilho da textura
        BufferedHeights map = read(new ResourceLocation(texture.toString().replace("_hd.jpg", "_h.png")));
        if (map == null) {
            map = read(texture);
        }
        if (map != null) {
            java.awt.image.BufferedImage image = map.image;
            for (int i = 0; i <= LON; i++) {
                for (int j = 1; j < LAT; j++) {
                    int c = image.getRGB((i % LON) * image.getWidth() / LON, (LAT - j) * (image.getHeight() - 1) / LAT);
                    h[i][j] = 0.075 * ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 765.0;
                }
            }
        }
        RELIEF.put(texture, h);
        return h;
    }

    static ResourceLocation surface(PlanetStyle style) {
        // as texturas que vêm com o mod têm uma versão HD
        String t = style.texture;
        if (t.startsWith("incursion:textures/planets/") && t.endsWith(".png")) {
            t = t.substring(0, t.length() - 4) + "_hd.jpg";
        }
        return new ResourceLocation(t);
    }

    private static void smooth() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    /** Desloca a placa (pi, pj). Devolve {dx, dy, dz} em raios, ou null se não deve ser desenhada. */
    private static double[] offset(Draw d, int pi, int pj) {
        if (d.parity >= 0 && ((pi + pj) / PIECE & 1) != d.parity) {
            return null;
        }
        double[] n = N[pi + PIECE / 2][pj + PIECE / 2];
        double random = ((pi * 31 + pj * 17) % 23) / 23.0;
        double cos = Math.cos(d.spin), sin = Math.sin(d.spin);
        double wx = n[0] * cos + n[2] * sin, wz = -n[0] * sin + n[2] * cos;
        double fly = 0;
        if (d.burst > 0) {
            double toward = d.mirrored ? -wx : wx;
            fly = Math.max(0, d.burst - 0.4 * (1 - toward) / 2) * (1.5 + 3 * random);
        }
        if (d.crumble > 0) {
            fly += Math.max(0, d.crumble - (n[1] + 1) * 2.0 - random * 0.15) * (0.6 + random);
        }
        if (d.gather < 1) {
            double away = 1 - Math.min(1, d.gather * (0.8 + random * 0.6));
            fly += away * away * (2 + 4 * random);
        }
        return new double[]{wx * fly, n[1] * fly, wz * fly, fly};
    }

    private static void layer(Draw d, double scale, int mode, double cloudSpin) {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        boolean textured = mode < 2;
        buffer.begin(GL11.GL_QUADS,
                textured ? DefaultVertexFormats.POSITION_TEX_COLOR : DefaultVertexFormats.POSITION_COLOR);
        double cos = Math.cos(d.spin + cloudSpin), sin = Math.sin(d.spin + cloudSpin);
        float[] air = air(d);
        double lx = -0.8, ly = 0.25, lz = 0.35;
        double ll = Math.sqrt(lx * lx + ly * ly + lz * lz);
        double[][] height = relief(surface(d.style));
        for (int pj = 0; pj < LAT; pj += PIECE) {
            for (int pi = 0; pi < LON; pi += PIECE) {
                double[] move = offset(d, pi, pj);
                if (move == null || (move[3] > 0 && (mode == 2 || d.crumble > 0))) {
                    continue;
                }
                for (int j = pj; j < pj + PIECE; j++) {
                    for (int i = pi; i < pi + PIECE; i++) {
                        int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                        for (int[] k : corners) {
                            double[] n = N[k[0]][k[1]];
                            double nx = n[0] * cos + n[2] * sin, nz = -n[0] * sin + n[2] * cos;
                            double up = scale + (mode == 1 ? 0 : height[k[0]][k[1]]);
                            double x = d.x + (nx * up + move[0]) * d.radius;
                            double y = d.y + (n[1] * up + move[1]) * d.radius;
                            double z = d.z + (nz * up + move[2]) * d.radius;
                            float heat = 0;
                            if (d.squash != 0) {
                                // quanto passou do plano de contato: achata e espirra para os lados
                                double over = d.squash * (x - d.planeX);
                                if (over > 0) {
                                    x = d.planeX - d.squash * 0.02 * d.radius;
                                    double bulge = 1 + over / d.radius * 0.45;
                                    y = d.y + (y - d.y) * bulge;
                                    z = d.z + (z - d.z) * bulge;
                                }
                                heat = (float) Math.max(0, Math.min(1, 1 + over / (d.radius * 0.28)));
                            }
                            double sun = (nx * lx + n[1] * ly + nz * lz) / ll;
                            float light = (float) Math.min(1.1, 0.14 + 1.0 * Math.max(0, sun));
                            double c = PlanetMesh.compress(x, y, z, d.limit);
                            buffer.pos(x * c, y * c, z * c);
                            if (textured) {
                                float l = Math.min(1F, light);
                                buffer.tex((double) k[0] / LON, 1.0 - (double) k[1] / LAT)
                                        .color(l + (1 - l) * heat, l * (1 - 0.6F * heat), l * (1 - 0.9F * heat), d.alpha);
                            } else {
                                // brilho azulado que cresce em direção à borda
                                double vx = -x, vy = -y, vz = -z;
                                double facing = Math.abs(nx * vx + n[1] * vy + nz * vz)
                                        / (Math.sqrt(vx * vx + vy * vy + vz * vz) + 1e-6);
                                float rim = (float) (Math.pow(1 - Math.min(1, facing), 2.2) * 0.95 + 0.06) * d.alpha;
                                buffer.color(air[0], air[1], air[2], rim);
                            }
                            buffer.endVertex();
                        }
                    }
                }
            }
        }
        tess.draw();
    }

    /** Halo suave em volta da silhueta, sempre de frente para a câmera. */
    static void halo(Draw d) {
        double d2 = d.x * d.x + d.y * d.y + d.z * d.z, r2 = d.radius * d.radius;
        if (d2 <= r2 * 1.3 || d.burst > 0 || d.gather < 1 || d.squash != 0) {
            return;
        }
        double k = 1 - r2 / d2;
        double cx = d.x * k, cy = d.y * k, cz = d.z * k;
        double ring = d.radius * Math.sqrt(k);
        double len = Math.sqrt(d2), ax = d.x / len, ay = d.y / len, az = d.z / len;
        // dois eixos perpendiculares à linha de visão
        double ux = -az, uz = ax, ul = Math.sqrt(ux * ux + uz * uz);
        if (ul < 1e-4) {
            ux = 1;
            uz = 0;
            ul = 1;
        }
        ux /= ul;
        uz /= ul;
        double vx = ay * uz, vy = az * ux - ax * uz, vz = -ay * ux;
        float[] c = air(d);
        double[] radii = {0.975, 1.0, 1.05, 1.14};
        float[] alphas = {0F, 0.85F, 0.3F, 0F};
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        for (int band = 0; band < 3; band++) {
            buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int s = 0; s <= 128; s++) {
                double a = Math.PI * 2 * s / 128, cos = Math.cos(a), sin = Math.sin(a);
                for (int e = 0; e < 2; e++) {
                    double r = ring * radii[band + e];
                    double x = cx + (ux * cos + vx * sin) * r;
                    double y = cy + vy * sin * r;
                    double z = cz + (uz * cos + vz * sin) * r;
                    double q = PlanetMesh.compress(x, y, z, d.limit);
                    float white = band + e == 1 ? 0.5F : 0F;
                    buffer.pos(x * q, y * q, z * q).color(c[0] + (1 - c[0]) * white, c[1] + (1 - c[1]) * white,
                            c[2] + (1 - c[2]) * white, alphas[band + e] * d.alpha).endVertex();
                }
            }
            tess.draw();
        }
        // labaredas tremulando na borda quando as atmosferas se misturam
        if (d.fire > 0.02F) {
            double now = System.currentTimeMillis() / 130.0;
            buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            for (int s = 0; s < 160; s++) {
                double a = Math.PI * 2 * s / 160;
                double flick = 0.5 + 0.5 * Math.sin(now + s * 2.4) * Math.sin(now * 0.7 + s * 0.9);
                double tip = 1.02 + d.fire * (0.06 + 0.22 * flick);
                double[][] points = {{a - 0.035, 0.99}, {a + 0.035, 0.99}, {a + 0.03 * Math.sin(now + s), tip}};
                for (int v = 0; v < 3; v++) {
                    double r = ring * points[v][1], cos = Math.cos(points[v][0]), sin = Math.sin(points[v][0]);
                    double x = cx + (ux * cos + vx * sin) * r, y = cy + vy * sin * r;
                    double z = cz + (uz * cos + vz * sin) * r;
                    double q = PlanetMesh.compress(x, y, z, d.limit);
                    buffer.pos(x * q, y * q, z * q)
                            .color(1F, v == 2 ? 0.15F : 0.55F, 0.05F, v == 2 ? 0F : 0.8F * d.fire).endVertex();
                }
            }
            tess.draw();
        }
        PlanetMesh.restore();
    }

    /** Cor da atmosfera, avermelhando conforme pega fogo. */
    private static float[] air(Draw d) {
        float[] c = PlanetMesh.rgb(d.style.atmosphereColor);
        return new float[]{c[0] + (1F - c[0]) * d.fire, c[1] + (0.3F - c[1]) * d.fire,
                c[2] + (0.04F - c[2]) * d.fire};
    }

    static void draw(Draw d, double time) {
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.disableCull();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(surface(d.style));
        smooth();
        // 1ª passada só grava a profundidade, para a transparência não mostrar o lado de trás
        GlStateManager.colorMask(false, false, false, false);
        layer(d, 1, 0, 0);
        GlStateManager.colorMask(true, true, true, true);
        layer(d, 1, 0, 0);
        GlStateManager.depthMask(false);
        mc.getTextureManager().bindTexture(CLOUDS);
        smooth();
        layer(d, 1.085, 1, time * 0.0004);
        PlanetMesh.additive();
        layer(d, 1.006, 2, 0);
        PlanetMesh.restore();
        halo(d);
        // núcleo incandescente aparece quando as placas se soltam
        if (d.burst > 0 || d.crumble > 0) {
            double c = PlanetMesh.compress(d.x, d.y, d.z, d.limit);
            PlanetMesh.glow(d.x * c, d.y * c, d.z * c, d.radius * 0.8 * c, new float[]{1F, 0.4F, 0.1F},
                    (float) (0.45 * Math.max(0, 1 - d.burst)));
        }
    }
}

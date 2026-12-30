package br.ara.incursion.client;

import br.ara.incursion.config.PlanetStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Planeta realista. A esfera é calculada uma única vez e guardada na placa de vídeo
 * (display list); a cada quadro só se posiciona e desenha.
 */
final class RealPlanet {
    private static final int LON = 160, LAT = 80;
    private static final double[][][] N = new double[LON + 1][LAT + 1][];
    private static final ResourceLocation CLOUDS = new ResourceLocation("incursion:textures/planets/nuvens.png");
    private static final Map<ResourceLocation, double[][]> RELIEF = new HashMap<>();
    private static final Map<ResourceLocation, Integer> LISTS = new HashMap<>();
    private static final double SUN_X = -0.87, SUN_Y = 0.27, SUN_Z = 0.38;

    static {
        for (int i = 0; i <= LON; i++) {
            for (int j = 0; j <= LAT; j++) {
                double lat = Math.PI * j / LAT - Math.PI / 2, lon = 2 * Math.PI * i / LON;
                N[i][j] = new double[]{Math.cos(lat) * Math.cos(lon), Math.sin(lat), -Math.cos(lat) * Math.sin(lon)};
            }
        }
    }

    /** Parâmetros de um desenho; x, y, z são relativos à câmera. */
    static final class Draw {
        PlanetStyle style;
        double x, y, z, radius, spin;
        /** distância máxima de desenho: além disso o planeta é aproximado e encolhido junto */
        double limit;
        float alpha = 1;
        /** atmosfera pegando fogo, 0 a 1 */
        float fire;
        /** true = objeto do céu: o terreno sempre fica na frente */
        boolean behindWorld;
        /** esmagamento contra o plano x = planeX: 1, -1 ou 0 */
        int squash;
        double planeX;
    }

    private RealPlanet() {}

    static ResourceLocation surface(PlanetStyle style) {
        // as texturas que vêm com o mod têm uma versão HD
        String t = style.texture;
        if (t.startsWith("incursion:textures/planets/") && t.endsWith(".png")) {
            t = t.substring(0, t.length() - 4) + "_hd.jpg";
        }
        return new ResourceLocation(t);
    }

    private static BufferedImage image(ResourceLocation location) {
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(location).getInputStream()) {
            return TextureUtil.readBufferedImage(in);
        } catch (IOException e) {
            return null;
        }
    }

    private static double[][] relief(ResourceLocation texture) {
        double[][] h = RELIEF.get(texture);
        if (h != null) {
            return h;
        }
        h = new double[LON + 1][LAT + 1];
        BufferedImage map = image(new ResourceLocation(texture.toString().replace("_hd.jpg", "_h.png")));
        if (map == null) {
            map = image(texture);
        }
        if (map != null) {
            for (int i = 0; i <= LON; i++) {
                for (int j = 1; j < LAT; j++) {
                    int c = map.getRGB((i % LON) * map.getWidth() / LON, (LAT - j) * (map.getHeight() - 1) / LAT);
                    h[i][j] = 0.075 * ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 765.0;
                }
            }
        }
        RELIEF.put(texture, h);
        return h;
    }

    private static float light(double[] n) {
        double sun = n[0] * SUN_X + n[1] * SUN_Y + n[2] * SUN_Z;
        return (float) Math.min(1, 0.14 + Math.max(0, sun));
    }

    private static int list(ResourceLocation key, double[][] height, double scale) {
        Integer cached = LISTS.get(key);
        if (cached != null) {
            return cached;
        }
        int id = GLAllocation.generateDisplayLists(1);
        GlStateManager.glNewList(id, GL11.GL_COMPILE);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int j = 0; j < LAT; j++) {
            for (int i = 0; i < LON; i++) {
                int[][] corners = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] k : corners) {
                    double[] n = N[k[0]][k[1]];
                    double up = scale + (height == null ? 0 : height[k[0]][k[1]]);
                    float l = light(n);
                    buffer.pos(n[0] * up, n[1] * up, n[2] * up)
                            .tex((double) k[0] / LON, 1.0 - (double) k[1] / LAT).color(l, l, l, 1F).endVertex();
                }
            }
        }
        tess.draw();
        GlStateManager.glEndList();
        LISTS.put(key, id);
        return id;
    }

    private static void smooth() {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    /** Só durante a colisão no espaço a malha precisa ser recalculada (com metade dos vértices). */
    private static void squashed(Draw d, double[][] height, double scale, double spin, double gapToPlane) {
        double cos = Math.cos(spin), sin = Math.sin(spin);
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for (int j = 0; j < LAT; j += 2) {
            for (int i = 0; i < LON; i += 2) {
                int[][] corners = {{i, j}, {i + 2, j}, {i + 2, j + 2}, {i, j + 2}};
                for (int[] k : corners) {
                    double[] n = N[k[0]][k[1]];
                    double nx = n[0] * cos + n[2] * sin, nz = -n[0] * sin + n[2] * cos;
                    double up = scale + (height == null ? 0 : height[k[0]][k[1]]);
                    double x = d.x + nx * up * d.radius, y = d.y + n[1] * up * d.radius;
                    double z = d.z + nz * up * d.radius;
                    double over = d.squash * (x - d.planeX);
                    if (over > 0) {
                        x = d.planeX - d.squash * gapToPlane * d.radius;
                        double bulge = 1 + over / d.radius * 0.45;
                        y = d.y + (y - d.y) * bulge;
                        z = d.z + (z - d.z) * bulge;
                    }
                    float heat = (float) Math.max(0, Math.min(1, 1 + over / (d.radius * 0.28)));
                    float l = light(n);
                    buffer.pos(x, y, z).tex((double) k[0] / LON, 1.0 - (double) k[1] / LAT)
                            .color(l + (1 - l) * heat, l * (1 - 0.6F * heat), l * (1 - 0.9F * heat), 1F).endVertex();
                }
            }
        }
        tess.draw();
    }

    /** Cor da atmosfera, avermelhando conforme pega fogo. */
    private static float[] air(Draw d) {
        float[] c = PlanetMesh.rgb(d.style.atmosphereColor);
        return new float[]{c[0] + (1F - c[0]) * d.fire, c[1] + (0.3F - c[1]) * d.fire,
                c[2] + (0.04F - c[2]) * d.fire};
    }

    /** Halo suave em volta da silhueta, sempre de frente para a câmera. */
    static void halo(Draw d) {
        double d2 = d.x * d.x + d.y * d.y + d.z * d.z, r2 = d.radius * d.radius;
        if (d2 <= r2 * 1.3) {
            return;
        }
        double k = 1 - r2 / d2;
        double cx = d.x * k, cy = d.y * k, cz = d.z * k;
        double ring = d.radius * Math.sqrt(k);
        double len = Math.sqrt(d2), ax = d.x / len, ay = d.y / len, az = d.z / len;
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
        double[] radii = {0.9, 1.0, 1.06, 1.16};
        float[] alphas = {0F, 0.85F, 0.3F, 0F};
        PlanetMesh.additive();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buffer = tess.getBuffer();
        for (int band = 0; band < 3; band++) {
            buffer.begin(GL11.GL_QUAD_STRIP, DefaultVertexFormats.POSITION_COLOR);
            for (int s = 0; s <= 96; s++) {
                double a = Math.PI * 2 * s / 96, cos = Math.cos(a), sin = Math.sin(a);
                for (int e = 0; e < 2; e++) {
                    double r = ring * radii[band + e];
                    float white = band + e == 1 ? 0.5F : 0F;
                    double x = cx + (ux * cos + vx * sin) * r, y = cy + vy * sin * r;
                    double z = cz + (uz * cos + vz * sin) * r;
                    float heat = 0;
                    if (d.squash != 0) {
                        // achata no plano de contato junto com o planeta e esquenta ali
                        double over = d.squash * (x - d.planeX);
                        if (over > 0) {
                            x = d.planeX - d.squash * 0.02 * d.radius;
                            double bulge = 1 + over / d.radius * 0.45;
                            y = d.y + (y - d.y) * bulge;
                            z = d.z + (z - d.z) * bulge;
                        }
                        heat = (float) Math.max(0, Math.min(1, 1 + over / (d.radius * 0.35)));
                    }
                    float red = c[0] + (1 - c[0]) * white, green = c[1] + (1 - c[1]) * white;
                    float blue = c[2] + (1 - c[2]) * white;
                    buffer.pos(x, y, z).color(red + (1F - red) * heat, green + (0.45F - green) * heat,
                            blue + (0.1F - blue) * heat, alphas[band + e] * d.alpha).endVertex();
                }
            }
            tess.draw();
        }
        if (d.fire > 0.02F) {
            double now = System.currentTimeMillis() / 130.0;
            buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);
            for (int s = 0; s < 96; s++) {
                double a = Math.PI * 2 * s / 96;
                double flick = 0.5 + 0.5 * Math.sin(now + s * 2.4) * Math.sin(now * 0.7 + s * 0.9);
                double tip = 1.02 + d.fire * (0.06 + 0.22 * flick);
                double[][] points = {{a - 0.05, 0.99}, {a + 0.05, 0.99}, {a + 0.03 * Math.sin(now + s), tip}};
                for (int v = 0; v < 3; v++) {
                    double r = ring * points[v][1], cos = Math.cos(points[v][0]), sin = Math.sin(points[v][0]);
                    buffer.pos(cx + (ux * cos + vx * sin) * r, cy + vy * sin * r, cz + (uz * cos + vz * sin) * r)
                            .color(1F, v == 2 ? 0.15F : 0.55F, 0.05F, v == 2 ? 0F : 0.8F * d.fire).endVertex();
                }
            }
            tess.draw();
        }
        PlanetMesh.restore();
    }

    static void draw(Draw d, double time) {
        Minecraft mc = Minecraft.getMinecraft();
        // longe demais: encolhe tudo na mesma proporção, o que não muda a imagem na tela
        if (d.limit > 0) {
            double far = Math.sqrt(d.x * d.x + d.y * d.y + d.z * d.z) + d.radius * 1.3;
            double k = Math.min(1, d.limit / far);
            d.x *= k;
            d.y *= k;
            d.z *= k;
            d.radius *= k;
        }
        if (d.behindWorld) {
            GL11.glDepthRange(1, 1);
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(!d.behindWorld);
        GlStateManager.enableCull();
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GL14.glBlendColor(0, 0, 0, d.alpha);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.CONSTANT_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_CONSTANT_ALPHA);
        ResourceLocation texture = surface(d.style);
        mc.getTextureManager().bindTexture(texture);
        smooth();
        if (d.squash != 0) {
            squashed(d, relief(texture), 1, d.spin, 0.02);
            // as nuvens também se achatam contra o plano de contato
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(false);
            mc.getTextureManager().bindTexture(CLOUDS);
            smooth();
            squashed(d, null, 1.085, d.spin + Math.toRadians(time * 0.02 % 360), 0.025);
        } else {
            int surface = list(texture, relief(texture), 1);
            GlStateManager.pushMatrix();
            GlStateManager.translate(d.x, d.y, d.z);
            GlStateManager.scale(d.radius, d.radius, d.radius);
            GlStateManager.rotate((float) Math.toDegrees(d.spin), 0, 1, 0);
            GlStateManager.callList(surface);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            if (d.alpha > 0.5F) {
                mc.getTextureManager().bindTexture(CLOUDS);
                smooth();
                int clouds = list(CLOUDS, null, 1.085);
                GlStateManager.depthMask(false);
                GlStateManager.rotate((float) (time * 0.02 % 360), 0, 1, 0);
                GlStateManager.callList(clouds);
            }
            GlStateManager.popMatrix();
        }
        GlStateManager.color(1, 1, 1, 1);
        halo(d);
        PlanetMesh.restore();
        if (d.behindWorld) {
            GL11.glDepthRange(0, 1);
        }
    }
}

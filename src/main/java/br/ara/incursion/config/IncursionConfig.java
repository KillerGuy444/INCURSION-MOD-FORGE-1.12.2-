package br.ara.incursion.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import br.ara.incursion.util.RealityCode;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/** Arquivo config/incursion.json. Recarregue com /Incursion reload. */
public class IncursionConfig {
    public String defaultRealityA = "L0004";
    public String defaultRealityB = "L0021";
    public String defaultDuration = "5m";
    public int cinematicSeconds = 16;
    public boolean autoIncursion = true;
    /** A cada ciclo um destes valores é sorteado. Use só um, ex.: [3], para intervalo fixo. */
    public int[] autoDays = {3, 6, 9, 12};
    public String autoDuration = "5m";
    /** Segundos de jogo até o planeta surgir no céu de um mundo novo. */
    public int autoAppearSeconds = 120;
    public boolean wipeEnderChest = true;
    public boolean oldRealityIsDestroyed = true;
    public boolean transferLateJoiners = true;
    public int dimensionTypeId = 7421;
    public int firstDimensionId = 4400;
    public VisualSettings visual = new VisualSettings();
    public Map<String, PlanetStyle> realities = new LinkedHashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static File file;
    private static IncursionConfig instance = defaults();

    public static IncursionConfig get() {
        return instance;
    }

    public static void init(File f) {
        file = f;
        String error = reload();
        if (error != null) {
            System.err.println("[Incursion] " + error);
        }
    }

    /** @return null se deu certo, ou a mensagem de erro (a configuração anterior é mantida). */
    public static String reload() {
        try {
            if (!file.exists()) {
                instance = defaults();
                Files.write(file.toPath(), GSON.toJson(instance).getBytes(StandardCharsets.UTF_8));
                return null;
            }
            String json = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            IncursionConfig loaded = GSON.fromJson(json, IncursionConfig.class);
            if (loaded == null) {
                return "incursion.json está vazio";
            }
            if (loaded.visual == null) loaded.visual = new VisualSettings();
            if (loaded.realities == null) loaded.realities = new LinkedHashMap<>();
            loaded.cinematicSeconds = Math.max(8, Math.min(60, loaded.cinematicSeconds));
            instance = loaded;
            return null;
        } catch (IOException | RuntimeException e) {
            return "Erro ao ler incursion.json: " + e.getMessage();
        }
    }

    /** Estilo do código informado; códigos não cadastrados recebem um visual estável. */
    public PlanetStyle styleFor(String displayCode) {
        for (Map.Entry<String, PlanetStyle> entry : realities.entrySet()) {
            if (entry.getValue() != null && displayCode.equalsIgnoreCase(RealityCode.display(entry.getKey()))) {
                return entry.getValue();
            }
        }
        String[][] presets = {{"terra", "#4FA8FF"}, {"carmesim", "#FF5533"}, {"gelo", "#BFEFFF"}, {"violeta", "#B45CFF"}};
        int i = Math.floorMod(displayCode.hashCode(), presets.length);
        return new PlanetStyle(presets[i][0], presets[i][1]);
    }

    private static IncursionConfig defaults() {
        IncursionConfig c = new IncursionConfig();
        c.realities.put("L0004", new PlanetStyle("terra", "#4FA8FF"));
        c.realities.put("L0021", new PlanetStyle("carmesim", "#FF5533"));
        c.realities.put("L3030", new PlanetStyle("gelo", "#BFEFFF"));
        c.realities.put("L13497", new PlanetStyle("violeta", "#B45CFF"));
        return c;
    }
}

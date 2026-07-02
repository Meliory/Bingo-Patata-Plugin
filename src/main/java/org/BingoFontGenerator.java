package org;

import org.bukkit.Material;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class BingoFontGenerator {

    private static final int HEIGHT = 16;
    private static final int ASCENT = 16;
    private static final int SPACER_ADVANCE = -(HEIGHT + 1);

    private static final String RP_FONT_PATH = "../resourcepack/assets/minecraft/font/default.json";

    public static File generate(BingoPatataPlugin plugin) {
        List<BingoItem> allItems = new ArrayList<>();
        allItems.addAll(BingoItemsConfig.getEnabledItems());
        allItems.addAll(BingoItemsConfig.getDisabledItems());

        String json = buildJson(allItems);

        File rpFile = new File(RP_FONT_PATH);
        if (rpFile.getParentFile().exists()) {
            if (write(rpFile, json, plugin)) {
                plugin.getLogger().info("[BingoFontGenerator] default.json del RP actualizado: " + rpFile.getAbsolutePath());
                return rpFile;
            }
        }

        File fallback = new File(plugin.getDataFolder(), "default.json");
        write(fallback, json, plugin);
        plugin.getLogger().warning("[BingoFontGenerator] No se encontró el RP en ruta relativa. Guardado en: " + fallback.getAbsolutePath());
        return fallback;
    }

    private static String buildJson(List<BingoItem> allItems) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"providers\": [\n");

        boolean first = true;

        // Items normales (Material)
        for (BingoItem item : allItems) {
            if (item.isPotion()) continue; // las pociones van en su propio bloque
            if (!first) sb.append(",\n");
            first = false;

            Material m = item.getMaterial();
            String charEscaped = String.format("\\u%04X", (int) BingoItemsConfig.getItemChar(m));
            sb.append("    {\n")
              .append("      \"type\": \"bitmap\",\n")
              .append("      \"file\": \"minecraft:font/").append(m.name().toLowerCase()).append(".png\",\n")
              .append("      \"ascent\": ").append(ASCENT).append(",\n")
              .append("      \"height\": ").append(HEIGHT).append(",\n")
              .append("      \"chars\": [\"").append(charEscaped).append("\"]\n")
              .append("    }");
        }

        // Pociones: POTION, SPLASH_POTION, LINGERING_POTION, TIPPED_ARROW × POTION_BASES
        String[] potionPrefixes = {"potion", "splash_potion", "lingering_potion", "tipped_arrow"};
        Material[] potionMats = {Material.POTION, Material.SPLASH_POTION, Material.LINGERING_POTION, Material.TIPPED_ARROW};

        for (int mi = 0; mi < potionMats.length; mi++) {
            for (int bi = 0; bi < BingoItemsConfig.POTION_BASES.size(); bi++) {
                String base = BingoItemsConfig.POTION_BASES.get(bi);
                char cp = BingoItemsConfig.getPotionChar(potionMats[mi], base);
                String charEscaped = String.format("\\u%04X", (int) cp);
                String filename = potionPrefixes[mi] + "_" + base.toLowerCase() + ".png";

                if (!first) sb.append(",\n");
                first = false;

                sb.append("    {\n")
                  .append("      \"type\": \"bitmap\",\n")
                  .append("      \"file\": \"minecraft:font/").append(filename).append("\",\n")
                  .append("      \"ascent\": ").append(ASCENT).append(",\n")
                  .append("      \"height\": ").append(HEIGHT).append(",\n")
                  .append("      \"chars\": [\"").append(charEscaped).append("\"]\n")
                  .append("    }");
            }
        }

        // Spacer negativo
        sb.append(",\n    {\n")
          .append("      \"type\": \"space\",\n")
          .append("      \"advances\": { \"\\uF8FE\": ").append(SPACER_ADVANCE).append(" }\n")
          .append("    }");

        // Overlay de completado
        sb.append(",\n    {\n")
          .append("      \"type\": \"bitmap\",\n")
          .append("      \"file\": \"minecraft:font/done_overlay.png\",\n")
          .append("      \"ascent\": ").append(ASCENT).append(",\n")
          .append("      \"height\": ").append(HEIGHT).append(",\n")
          .append("      \"chars\": [\"\\uF8FF\"]\n")
          .append("    }");

        sb.append("\n  ]\n}");
        return sb.toString();
    }

    private static boolean write(File file, String content, BingoPatataPlugin plugin) {
        try (FileWriter fw = new FileWriter(file)) {
            fw.write(content);
            return true;
        } catch (IOException e) {
            plugin.getLogger().severe("[BingoFontGenerator] Error al escribir " + file.getPath() + ": " + e.getMessage());
            return false;
        }
    }
}

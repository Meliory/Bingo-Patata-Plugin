package org;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * Sprites vanilla (componente de texto "object") para pintar ítems sin resource pack.
 * El mapeo Material -> sprite vive en sprites.yml (generado con tools/generate_sprites.py).
 */
public class BingoSprites {

    private record Sprite(Key atlas, Key sprite, TextColor tint) {}

    // Multiplica el color del sprite: los completados se ven oscurecidos
    private static final TextColor DONE_TINT = TextColor.color(0x3A3A3A);

    private static final Map<Material, Sprite> sprites = new HashMap<>();

    public static void load(BingoPatataPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "sprites.yml");
        if (!file.exists()) plugin.saveResource("sprites.yml", false);

        sprites.clear();
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        for (String key : yml.getKeys(false)) {
            Material mat = Material.matchMaterial(key);
            String[] parts = String.valueOf(yml.getString(key)).split("\\|");
            if (mat == null || parts.length < 2) continue;
            try {
                TextColor tint = parts.length > 2 ? TextColor.fromHexString(parts[2]) : null;
                sprites.put(mat, new Sprite(Key.key(parts[0]), Key.key(parts[1]), tint));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("[BingoSprites] Entrada inválida en sprites.yml: " + key);
            }
        }
        plugin.getLogger().info("[BingoSprites] Sprites cargados: " + sprites.size());
    }

    /** Sprite del ítem; si no hay entrada en sprites.yml, sus iniciales. */
    public static Component of(BingoItem item, boolean done) {
        Sprite s = sprites.get(item.getMaterial());
        if (s == null) {
            return Component.text(item.getMaterial().name().substring(0, 2));
        }
        TextColor tint = s.tint();
        if (item.isPotion()) tint = TextColor.color(item.potionColor());
        if (done) tint = DONE_TINT;
        Component c = Component.object(ObjectContents.sprite(s.atlas(), s.sprite()));
        return tint != null ? c.color(tint) : c;
    }
}

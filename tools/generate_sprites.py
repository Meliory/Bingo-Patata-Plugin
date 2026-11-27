"""
Genera sprites.yml (Material -> sprite del atlas vanilla) leyendo el jar del cliente.

Uso:
    python tools/generate_sprites.py "%APPDATA%/.minecraft/versions/26.2/26.2.jar" src/main/resources/sprites.yml

El plugin usa ese fichero para pintar los ítems con el componente de texto "object"
(sin resource pack). Las entradas marcadas "# revisar" son aproximaciones
(ítems con modelo especial: cofres, estandartes, camas...). Edítalas a mano si no te gustan.
"""
import json
import sys
import zipfile

# Orden de preferencia de la cara a mostrar para modelos de bloque
FACE_KEYS = ["layer0", "all", "side", "front", "texture", "cross", "plant", "pattern",
             "wool", "wall", "north", "top", "up", "end", "particle"]
TINT_CONST = {"minecraft:grass": 0x7CBD6B, "minecraft:foliage": 0x48B518,
              "minecraft:dry_foliage": 0xA48C67}


COLORS = sorted(["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray",
                 "cyan", "purple", "blue", "brown", "green", "red", "black"], key=len, reverse=True)


def strip_ns(s):
    return s.split(":", 1)[1] if ":" in s else s


class Jar:
    def __init__(self, path):
        self.z = zipfile.ZipFile(path)
        self.names = set(self.z.namelist())
        self.atlases = self._load_atlases()

    def json(self, path):
        p = "assets/minecraft/" + path
        return json.loads(self.z.read(p)) if p in self.names else None

    def _load_atlases(self):
        out = []  # (atlas_id, kind, value)
        for n in self.names:
            if n.startswith("assets/minecraft/atlases/") and n.endswith(".json"):
                aid = "minecraft:" + n.rsplit("/", 1)[1][:-5]
                for src in json.loads(self.z.read(n)).get("sources", []):
                    t = strip_ns(src.get("type", ""))
                    if t == "directory":
                        out.append((aid, "dir", (src["source"].rstrip("/") + "/", src.get("prefix", ""))))
                    elif t == "single":
                        out.append((aid, "single", strip_ns(src["resource"])))
        return out

    def atlas_for(self, tex):
        """Devuelve (atlas, nombre del sprite en ese atlas) o None."""
        if f"assets/minecraft/textures/{tex}.png" not in self.names:
            return None
        for aid, kind, v in self.atlases:
            if kind == "single" and tex == v:
                return aid, tex
            if kind == "dir" and tex.startswith(v[0]):
                return aid, v[1] + tex[len(v[0]):]
        return None


def find_model(node, approx):
    """Recorre la definición de ítem y devuelve (modelo, tints) del caso por defecto."""
    if not isinstance(node, dict):
        return None
    t = strip_ns(node.get("type", "model"))
    if t == "model":
        return node["model"], node.get("tints", [])
    if t == "special":
        approx.append("special")
        return node.get("base"), []
    if t == "composite":
        return find_model(node["models"][0], approx)
    for key in ("fallback", "on_false", "on_true"):
        if key in node:
            r = find_model(node[key], approx)
            if r:
                return r
    for e in node.get("cases", []) + node.get("entries", []):
        r = find_model(e.get("model"), approx)
        if r:
            return r
    return None


def resolve_model(jar, model_id):
    """Fusiona texturas y elementos siguiendo la cadena de parents."""
    textures, elements = {}, None
    cur = model_id
    while cur:
        m = jar.json("models/" + strip_ns(cur) + ".json")
        if m is None:
            break
        for k, v in m.get("textures", {}).items():
            textures.setdefault(k, v)
        if elements is None and "elements" in m:
            elements = m["elements"]
        cur = m.get("parent")
    return textures, elements or []


def deref(textures, v, depth=0):
    while depth < 10:
        if isinstance(v, dict):  # 26.x: {"sprite": "...", "force_translucent": true}
            v = v.get("sprite")
        elif isinstance(v, str) and v.startswith("#"):
            v = textures.get(v[1:])
        else:
            break
        depth += 1
    return v


def tint_color(tint):
    t = tint.get("type", "")
    if t in TINT_CONST:
        return TINT_CONST[t]
    for k in ("value", "default"):
        if k in tint:
            return tint[k] & 0xFFFFFF
    return None


def pick(jar, item_id):
    d = jar.json(f"items/{item_id}.json")
    if d is None:
        return None
    approx = []
    found = find_model(d.get("model"), approx)
    if not found or not found[0]:
        return None
    model_id, tints = found
    textures, elements = resolve_model(jar, model_id)

    # Pociones/flechas/cuero: la capa tintada es solo el "overlay"; usa la otra capa
    keys = list(FACE_KEYS)
    l0 = deref(textures, textures.get("layer0", ""))
    if tints and isinstance(l0, str) and (l0.endswith("_overlay") or l0.endswith("_head")) and "layer1" in textures:
        keys.insert(0, "layer1")

    for key in keys:
        tex = deref(textures, textures.get(key))
        if not isinstance(tex, str):
            continue
        tex = strip_ns(tex)
        found_atlas = jar.atlas_for(tex)
        if not found_atlas:
            continue
        atlas, tex = found_atlas
        # ¿la cara elegida lleva tintindex?
        tint_idx = None
        if key.startswith("layer"):
            tint_idx = int(key[5:])
        else:
            for el in elements:
                for face in el.get("faces", {}).values():
                    if face.get("texture") == "#" + key and "tintindex" in face:
                        tint_idx = face["tintindex"]
        color = None
        if tint_idx is not None and tint_idx < len(tints):
            color = tint_color(tints[tint_idx])
        if key == "particle":
            approx.append("particle")
        return atlas, tex, color, approx
    return None


def main(jar_path, out_path):
    jar = Jar(jar_path)
    ids = sorted(n[len("assets/minecraft/items/"):-5] for n in jar.names
                 if n.startswith("assets/minecraft/items/") and n.endswith(".json"))
    lines = ["# Generado por tools/generate_sprites.py desde " + jar_path.replace("\\", "/").rsplit("/", 1)[-1],
             "# Formato: MATERIAL: 'atlas|sprite' o 'atlas|sprite|#RRGGBB' (tinte)", ""]
    missing, approx_n = [], 0
    for i in ids:
        r = pick(jar, i)
        color = next((c for c in COLORS if i.startswith(c + "_")), None)
        if color and (i.endswith("_bed") or i.endswith("_banner")):
            r = ("minecraft:blocks", f"block/{color}_wool", None, ["lana"])
        if not r:
            missing.append(i)
            continue
        atlas, tex, color, approx = r
        val = f"{atlas}|{tex}" + (f"|#{color:06X}" if color is not None else "")
        note = "  # revisar (" + ",".join(approx) + ")" if approx else ""
        approx_n += bool(approx)
        lines.append(f"{i.upper()}: '{val}'{note}")
    if missing:
        lines += ["", "# Sin sprite encontrado (se mostrará el nombre):"] + [f"# {m.upper()}" for m in missing]
    # Autocomprobación: si esto falla, ha cambiado el formato de modelos de Mojang
    out = "\n".join(lines)
    for expected in ("DIAMOND: 'minecraft:items|item/diamond'", "GLASS: 'minecraft:blocks|block/glass'",
                     "OAK_LEAVES: 'minecraft:blocks|block/oak_leaves|#", "OAK_LOG: 'minecraft:blocks|block/oak_log'"):
        assert expected in out, "Falta: " + expected
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    print(f"{len(ids) - len(missing)} sprites, {approx_n} aproximados, {len(missing)} sin sprite -> {out_path}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    main(sys.argv[1], sys.argv[2])

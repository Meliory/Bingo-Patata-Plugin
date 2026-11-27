"""
Genera los fondos de los menús (cofre de 6 filas, 176x222) y su fuente bingo:gui en el resource pack.

Uso:
    python tools/gui_backgrounds.py

El plugin pone el fondo en el título del cofre (BingoGui.title). Las posiciones de las casillas
tienen que coincidir con los slots que usan BingoCardMenu y BingoItemPicker.
"""
import json
import os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "resourcepack", "assets", "bingo")
W, H = 176, 222

# Paleta de la interfaz del mod Islas (Ui.java)
BG = (20, 25, 34)
PANEL = (27, 33, 43)
PANEL_2 = (36, 44, 56)
PANEL_3 = (44, 54, 68)
BORDER = (51, 64, 82)
BORDER_LIGHT = (74, 90, 112)
ACCENT = (79, 163, 255)
GOLD = (242, 193, 78)
INV_BG = (154, 166, 182)   # zona del inventario: clara para que se lea el texto gris "Inventario"
INV_SLOT = (120, 132, 148)
INV_BORDER = (98, 108, 122)


def rounded(d, x0, y0, x1, y1, fill, outline=None):
    """Rectángulo con las esquinas recortadas un píxel, como Ui.round + Ui.outline."""
    d.rectangle([x0 + 1, y0, x1 - 1, y1], fill=fill)
    d.rectangle([x0, y0 + 1, x1, y1 - 1], fill=fill)
    if outline:
        d.line([x0 + 1, y0, x1 - 1, y0], fill=outline)
        d.line([x0 + 1, y1, x1 - 1, y1], fill=outline)
        d.line([x0, y0 + 1, x0, y1 - 1], fill=outline)
        d.line([x1, y0 + 1, x1, y1 - 1], fill=outline)


def slot_xy(slot):
    r, c = divmod(slot, 9)
    return 7 + c * 18, 17 + r * 18


def cell(d, slot, fill, outline):
    x, y = slot_xy(slot)
    rounded(d, x, y, x + 17, y + 17, fill, outline)


def base():
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    rounded(d, 0, 0, W - 1, H - 1, BG, BORDER)
    d.line([1, 0, W - 2, 0], fill=ACCENT)           # barra de acento (Ui.header)
    d.line([1, 1, W - 2, 1], fill=ACCENT)
    # Inventario del jugador
    rounded(d, 3, 125, W - 4, H - 4, INV_BG, INV_BORDER)
    for r in range(3):
        for c in range(9):
            x, y = 7 + c * 18, 139 + r * 18
            rounded(d, x, y, x + 17, y + 17, INV_SLOT, INV_BORDER)
    for c in range(9):
        x, y = 7 + c * 18, 197
        rounded(d, x, y, x + 17, y + 17, INV_SLOT, INV_BORDER)
    return im, d


def card_menu():
    im, d = base()
    # Marco de la tarjeta 5x5 (columnas 2-6, filas 0-4)
    x0, y0 = slot_xy(2)
    x1, y1 = slot_xy(42)
    rounded(d, x0 - 3, y0 - 3, x1 + 20, y1 + 20, PANEL, GOLD)
    for r in range(5):
        for c in range(2, 7):
            cell(d, r * 9 + c, PANEL_3, BORDER_LIGHT)
    # Botones
    for s in (0, 8, 17, 26, 35, 53):
        cell(d, s, PANEL_2, ACCENT)
    return im


def picker():
    im, d = base()
    rounded(d, 4, 14, W - 5, 17 + 5 * 18 + 2, PANEL, BORDER)
    for s in range(45):
        cell(d, s, PANEL_3, BORDER_LIGHT)
    for s in (45, 47, 48, 49, 50, 51, 53):
        cell(d, s, PANEL_2, ACCENT)
    return im


def done_overlay():
    """Marca de casilla completada (glifo \uf8ff de minecraft:default): oscurece y pone un ✔ verde."""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rectangle([1, 0, 30, 31], fill=(10, 14, 20, 105))
    d.rectangle([0, 1, 31, 30], fill=(10, 14, 20, 105))
    d.ellipse([17, 17, 31, 31], fill=(20, 60, 35, 255))
    d.ellipse([18, 18, 30, 30], fill=(63, 191, 111, 255))
    d.line([(21, 24), (23, 26), (27, 21)], fill=(255, 255, 255, 255), width=2)
    return im


def main():
    tex = os.path.join(ROOT, "textures", "gui")
    font = os.path.join(ROOT, "font")
    os.makedirs(tex, exist_ok=True)
    os.makedirs(font, exist_ok=True)
    card_menu().save(os.path.join(tex, "card_menu.png"))
    picker().save(os.path.join(tex, "picker.png"))
    font_tex = os.path.join(ROOT, "..", "minecraft", "textures", "font")
    done_overlay().save(os.path.join(font_tex, "done_overlay.png"))

    # ascent 13: el título se dibuja en y=6 y la línea base está 7 px más abajo -> el fondo empieza en y=0.
    # Avances: -8 lleva al borde del cofre; tras el glifo (176 + 1) se vuelve -169 para escribir el título en x=8.
    gui = {"providers": [
        {"type": "space", "advances": {"\uf801": -8, "\uf802": -169}},
        {"type": "bitmap", "file": "bingo:gui/card_menu.png", "ascent": 13, "height": H, "chars": ["\uf000"]},
        {"type": "bitmap", "file": "bingo:gui/picker.png", "ascent": 13, "height": H, "chars": ["\uf001"]},
    ]}
    with open(os.path.join(font, "gui.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(gui, f, indent=2)
    print("Fondos generados en", os.path.abspath(ROOT))


if __name__ == "__main__":
    main()

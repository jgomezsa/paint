"""Regenerates app/src/main/java/com/example/paint/ColorNameData.kt.

Downloads three Spanish Wikipedia pages (wikitext), extracts colour names with their hex value,
cleans them up and writes the Kotlin table used by ColorNames.kt.

    python tools/gen_color_names.py

Source pages are CC BY-SA 4.0 (attribution is kept in the generated file's header).
"""
import json, re, sys, tempfile, urllib.request, pathlib

PAGES = {
    "anexo_colores.txt": "Anexo:Colores",
    "Anexo_Colores_por_orden_alfab_C3_A9tico.txt": "Anexo:Colores_por_orden_alfab%C3%A9tico",
    "ral.txt": "RAL",
}
ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/java/com/example/paint/ColorNameData.kt"


def download(dest):
    for fname, title in PAGES.items():
        url = f"https://es.wikipedia.org/w/index.php?title={title}&action=raw"
        req = urllib.request.Request(url, headers={"User-Agent": "paint-color-names/1.0"})
        (dest / fname).write_bytes(urllib.request.urlopen(req, timeout=60).read())


def parse(src):
    def read(n): return open(f"{src}/{n}", encoding="utf-8").read()

    def clean(s):
        s = re.sub(r"<ref[^>]*/>", "", s)
        s = re.sub(r"<ref[^>]*>.*?</ref>", "", s, flags=re.S)
        s = re.sub(r"<ref[^>]*>.*$", "", s, flags=re.S)          # unterminated ref (cut by the regex)
        s = re.sub(r"\[https?://[^\]]*\]", "", s)              # external links
        s = re.sub(r"\[\[(?:[^\]|]*\|)?([^\]]*)\]\]", r"\1", s)   # [[a|b]] -> b
        s = re.sub(r"<[^>]+>", " ", s)
        s = s.replace("&nbsp;", " ")
        s = re.sub(r"'{2,}", "", s)
        s = re.sub(r"\{\{[^}]*\}\}", "", s)
        # drop source attributions that don't describe the colour
        s = re.sub(r"\((?:[^()]*Diccionario Akal del color[^()]*|sRGB|CMYK|Pantone[^()]*|RGB)\)", "", s, flags=re.I)
        s = re.sub(r"\s+", " ", s).strip(" ,;")
        s = re.sub(r"\(\s*\)", "", s).strip()
        return s

    out = []
    for m in re.finditer(r"\{\{Colort\|name=(.*?)\|hex=([0-9A-Fa-f]{6})", read("anexo_colores.txt")):
        out.append((clean(m.group(1)), m.group(2).upper(), "anexo"))
    for line in read("Anexo_Colores_por_orden_alfab_C3_A9tico.txt").splitlines():
        m = re.match(r"\*\s*(.*?)\s*<span[^>]*background-color:\s*#([0-9A-Fa-f]{6})", line)
        if m: out.append((clean(m.group(1)), m.group(2).upper(), "alfa"))
    for m in re.finditer(r"\{\{Muestra color\|#([0-9A-Fa-f]{6})\s*\|'''(RAL \d{4})'''<br\s*/>(.*?)<br", read("ral.txt")):
        out.append((f"{clean(m.group(3))} ({m.group(2)})", m.group(1).upper(), "ral"))

    seen = set(); uniq = []
    for n, h, s in out:
        if not n: continue
        n = n[0].upper() + n[1:]
        key = (n.lower(), h)
        if key in seen: continue
        seen.add(key); uniq.append((n, h, s))
    from collections import Counter
    print("total parsed", len(out), "unique", len(uniq), Counter(s for _,_,s in uniq), file=sys.stderr)
    print("distinct hex", len({h for _,h,_ in uniq}), file=sys.stderr)
    return uniq


def generate(d, out_path):
    EN = {"Buff": "Ante", "Burgundy": "Borgoña", "Pumpkin": "Calabaza", "Purple": "Púrpura", "Spring green": "Verde primavera"}
    # Whole-name translations for entries the Spanish source left in English/French.
    EXACT = {
        "Alice blue": "Azul Alicia", "British racing green": "Verde inglés de carreras", "Duke blue": "Azul Duke",
        "Ghost white": "Blanco fantasma", "Gris de Payne (Payne’s grey) oscuro": "Gris de Payne oscuro",
        "Old lace": "Encaje antiguo", "Pink-orange": "Rosa anaranjado", "Portland orange": "Naranja Portland",
        "Sea shell": "Concha marina", "Steel blue": "Azul acero", "Tufts blue": "Azul Tufts", "UCLA blue": "Azul UCLA",
        "Bougainvillea": "Buganvilla", "Buckskin": "Piel de gamo", "Fallow": "Barbecho", "Gamboge": "Gutagamba",
        "Icterine": "Icterina", "Jasmine": "Jazmín", "Lavender blush": "Lavanda rubor", "Sunset": "Atardecer",
        "Tan": "Tostado", "Thistle": "Cardo", "Wheat": "Trigo", "Wisteria": "Glicina",
        "Jaune jonquille": "Amarillo junquillo", "Porpora": "Púrpura",
        "Aguamarina (Diccionario Akal del color": "Aguamarina", "Amarillo (o Amarillo Hansa claro)": "Amarillo",
    }

    def split_top(name):
        """Alternatives separated by ', ' / ' o ' / ' u ' outside parentheses -> first one."""
        depth = 0; out = ""; i = 0
        while i < len(name):
            c = name[i]
            if c == "(": depth += 1
            elif c == ")": depth -= 1
            if depth == 0:
                for sep in (", ", " o ", " u "):
                    if name.startswith(sep, i):
                        return out.strip(), True
            out += c; i += 1
        return name.strip(), False

    def display(name):
        for en, es in EN.items():
            if name.startswith(en + " ") or name == en:
                name = es + name[len(en):]
        ral = re.search(r"\(RAL \d{4}\)$", name)
        first, had_alt = split_top(name)
        if had_alt:
            name = re.sub(r"\s*\(.*$", "", first)          # first alternative, without notes
            if ral: name += " " + ral.group(0)
        name = re.sub(r"\s*\(web\)", "", name)
        name = re.sub(r"\s+", " ", name).strip()
        name = EXACT.get(name, name)
        if name.count("(") != name.count(")"):          # broken note left by the source markup
            name = re.sub(r"\s*\([^)]*$", "", name)
        return name[0].upper() + name[1:]

    prio = {"anexo": 0, "alfa": 1, "ral": 2}
    best = {}
    for n, h, s in d:
        n2 = display(n)
        cand = (prio[s], len(n2), n2)
        if h not in best or cand < best[h]:
            best[h] = cand
    items = sorted(((v[2], h) for h, v in best.items()), key=lambda x: (x[0].lower(), x[1]))
    print(f"{len(items)} colours", file=sys.stderr)

    def kt(s): return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
    with open(out_path, "w", encoding="utf-8", newline="\n") as f:
        f.write(HEADER)
        for n, h in items:
            f.write(f'    0x{h} to "{kt(n)}",\n')
        f.write(").map { (rgb, name) -> (rgb or (0xFF shl 24)) to name }\n")


HEADER = '''package com.example.paint

/**
 * Spanish colour names with their sRGB value, used to name the colour chosen in the colour picker
 * (the nearest one by perceptual distance, see [colorName]).
 *
 * Source: Spanish Wikipedia — "Anexo:Colores", "Anexo:Colores por orden alfabético" and "RAL"
 * (RAL Classic names), https://es.wikipedia.org, licensed CC BY-SA 4.0. Names were cleaned up
 * (references removed; for entries with several names only the first is kept; English names
 * translated). One name per hex value.
 */
internal val COLOR_NAMES: List<Pair<Int, String>> = listOf(
'''


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        download(pathlib.Path(tmp))
        generate(parse(tmp), OUT)
    print(f"wrote {OUT}")

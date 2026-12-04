# -*- coding: utf-8 -*-
"""Previa v1.2.5: padding assimétrico 26/12 e recorte esquerdo simulado de 22dp."""
import sqlite3
from PIL import Image, ImageDraw, ImageFont

S = 4
ROBOTO = "/workspace/fonts/roboto.ttf"
WIDE = "/workspace/fonts/poppins_medium.ttf"
DB = "/workspace/biblia/app/src/main/assets/biblia.db"
PAD_S, PAD_E, PAD_T, PAD_B = 26, 12, 8, 8
CROP_L = 22  # recorte esquerdo observado no One UI
FONTS = {}

def F(path, sp):
    k = (path, round(sp, 2))
    if k not in FONTS:
        FONTS[k] = ImageFont.truetype(path, max(1, int(round(sp * S))))
    return FONTS[k]

def lines_needed(text, cpl):
    n, cur = 1, 0
    for w in text.split():
        if cur == 0:
            cur = len(w)
        elif cur + 1 + len(w) <= cpl:
            cur += 1 + len(w)
        else:
            n += 1
            cur = len(w)
        while cur > cpl:
            n += 1
            cur -= cpl
    return n

def fits(text, w, h, sp, lm=1.2, cw=0.52):
    ml = max(1, int(h / (sp * lm)))
    cpl = max(6, int(w / (sp * cw)))
    return lines_needed(text, cpl) <= ml

def split_pages(body, n):
    words = body.split()
    pages = max(1, min(n, len(words)))
    if pages == 1:
        return [" ".join(words)]
    ends, pos = [], 0
    for i, wd in enumerate(words):
        pos += len(wd) + (1 if i > 0 else 0)
        ends.append(pos)
    total = pos
    cuts, prev = [], -1
    for k in range(1, pages):
        ideal = total * k / pages
        best, bs = -1, 1e18
        for i in range(prev + 1, len(words) - (pages - k)):
            sc = abs(ends[i] - ideal) - (total * 0.08 if words[i][-1] in ',;:.!?”’)"' else 0)
            if sc < bs:
                bs, best = sc, i
        cuts.append(best)
        prev = best
    out, st = [], 0
    for c in cuts:
        out.append(" ".join(words[st : c + 1]))
        st = c + 1
    out.append(" ".join(words[st:]))
    return out

def fit_full(body, ref, w, h, start=13.0, mn=8.5, maxp=12):
    single = f" — {ref}"
    sp = start
    while sp >= mn - 0.01:
        if fits(body + single, w, h, sp):
            return [body + single], [single], sp
        sp -= 0.5
    for n in range(2, maxp + 1):
        ch = split_pages(body, n)
        if len(ch) < n:
            break
        sf = [f" — {ref} · {i+1}/{len(ch)}" for i in range(len(ch))]
        full = [c + s for c, s in zip(ch, sf)]
        s2 = start
        while s2 >= mn - 0.01:
            if all(fits(t, w, h, s2) for t in full):
                return full, sf, s2
            s2 -= 0.5
    ch = split_pages(body, maxp)
    sf = [f" — {ref} · {i+1}/{len(ch)}" for i in range(len(ch))]
    return [c + s for c, s in zip(ch, sf)], sf, mn

def wrap_px(d, text, f, wpx):
    out, cur = [], ""
    for wd in text.split():
        x = (cur + " " + wd).strip()
        if d.textlength(x, font=f) <= wpx:
            cur = x
        else:
            out.append(cur)
            cur = wd
    return out + [cur]

def load():
    c = sqlite3.connect(DB)
    def v(b, ch, vs):
        return c.execute(
            "select text from verses where book=? and chapter=? and verse=?", (b, ch, vs)
        ).fetchone()[0]
    r = {
        "Fp 4:5": v(50, 4, 5),
        "Sl 23:1": v(19, 23, 1),
        "Jo 3:16": v(43, 3, 16),
    }
    cand = c.execute(
        "select book,chapter,verse,text from verses where length(text) between 196 and 206 and book in (49,50,45,44,23) limit 1"
    ).fetchone()
    names = {49: "Ef", 50: "Fp", 45: "Rm", 44: "At", 23: "Is"}
    r[f"{names[cand[0]]} {cand[1]}:{cand[2]}"] = cand[3]
    return r

def pill(wdp, hdp):
    im = Image.new("RGBA", (int(wdp * S), int(hdp * S)), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle(
        [0, 0, im.width - 1, im.height - 1],
        radius=int(min(wdp, hdp) * 0.42 * S),
        fill=(255, 255, 255, 46),
        outline=(255, 255, 255, 90),
        width=2,
    )
    return im, d

problems = []

def glyph_in_crop(im, crop_dp, tag):
    """Qualquer pixel de glifo (branco o suficiente) em x < crop_dp é falha."""
    px = im.load()
    lim = int(crop_dp * S)
    hits = 0
    for x in range(lim):
        for y in range(im.height):
            r, g, b, a = px[x, y]
            # fundo da pílula é branco com alpha ~46; glifo é branco opaco
            if a >= 160 and r >= 200 and g >= 200 and b >= 200:
                hits += 1
    if hits:
        problems.append((tag, f"{hits} px de glifo no recorte de {crop_dp}dp"))
    return hits

def apply_crop_overlay(im, crop_dp):
    """Escurece a faixa recortada e traça a linha do recorte, para a prévia."""
    out = im.copy()
    d = ImageDraw.Draw(out)
    lim = int(crop_dp * S)
    veil = Image.new("RGBA", (lim, out.height), (20, 8, 8, 150))
    out.alpha_composite(veil, (0, 0))
    d.line([(lim, 0), (lim, out.height)], fill=(255, 80, 80, 220), width=2)
    return out

def verse_pill(text, ref, wdp, hdp, page_i, tag, font_path=ROBOTO):
    fw = max(72, min(wdp, 154) - PAD_S - PAD_E)
    fh = max(28, min(hdp, 70) - PAD_T - PAD_B)
    pages, sufs, sp = fit_full(text, ref, fw, fh)
    pg = pages[min(page_i, len(pages) - 1)]
    sf = sufs[min(page_i, len(pages) - 1)]
    im, d = pill(wdp, hdp)
    tw = (wdp - PAD_S - PAD_E) * S
    th = (hdp - PAD_T - PAD_B)
    # checagem com fonte larga em todas as páginas (altura)
    for t in pages:
        ls = wrap_px(ImageDraw.Draw(Image.new("L", (1, 1))), t, F(WIDE, sp), tw)
        if len(ls) * sp * 1.2 > th + 0.01:
            problems.append((tag, ref, wdp, hdp, "altura", len(ls), sp))
    body_f, suf_f = F(font_path, sp), F(font_path, sp * 0.85)
    lines = wrap_px(d, pg, body_f, tw)
    pitch = sp * 1.2 * S
    y = PAD_T * S + (th * S - len(lines) * pitch) / 2
    body = pg[: len(pg) - len(sf)]
    pos = 0
    for ln in lines:
        x = PAD_S * S
        b_part = ln[: max(0, min(len(ln), len(body) - pos))]
        s_part = ln[len(b_part) :]
        d.text((x, y), b_part, font=body_f, fill="white")
        if s_part:
            xx = x + d.textlength(b_part, font=body_f)
            d.text((xx, y + (sp - sp * 0.85) * S * 0.1), s_part, font=suf_f, fill=(255, 255, 255, 170))
        # glifo não pode cruzar a linha do recorte
        line_w = d.textlength(ln, font=body_f if not s_part else body_f)
        if s_part:
            line_w = d.textlength(b_part, font=body_f) + d.textlength(s_part, font=suf_f)
        if x < CROP_L * S:
            problems.append((tag, ref, "início do texto à esquerda do recorte", x / S, CROP_L))
        pos += len(ln) + 1
        y += pitch
    hits = glyph_in_crop(im, CROP_L, f"{tag}/{ref}/p{page_i+1}/{wdp}x{hdp}")
    return im, len(pages), sp, hits

def flame(d, cx, cy, h):
    pts = [
        (cx, cy - h),
        (cx + h * 0.55, cy - h * 0.1),
        (cx + h * 0.5, cy + h * 0.5),
        (cx, cy + h),
        (cx - h * 0.5, cy + h * 0.5),
        (cx - h * 0.55, cy - h * 0.1),
        (cx - h * 0.1, cy - h * 0.45),
    ]
    d.polygon(pts, fill="white")
    d.ellipse([cx - h * 0.22, cy + h * 0.2, cx + h * 0.22, cy + h * 0.75], fill=(80, 98, 142))

def ref_pill(ref):
    im, d = pill(68, 68)
    # conteúdo centrado na área interna (12/10 laterais)
    cx = (12 + (68 - 12 - 10) / 2) * S
    d.text(
        (cx, 26 * S),
        "✝",
        font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 15 * S),
        fill="white",
        anchor="mm",
    )
    d.text((cx, 46 * S), ref, font=F(ROBOTO, 11), fill="white", anchor="mm")
    glyph_in_crop(im, 10, f"1x1-ref/{ref}")  # 1x1: recorte menor / máscara circular
    return im

def ring_pill(pct, streak):
    im, d = pill(68, 68)
    cx = (12 + (68 - 12 - 10) / 2) * S
    cy, r = 27 * S, 16 * S
    d.arc([cx - r, cy - r, cx + r, cy + r], 0, 360, fill=(255, 255, 255, 90), width=5 * S // 2)
    d.arc([cx - r, cy - r, cx + r, cy + r], -90, -90 + 360 * pct / 100, fill="white", width=5 * S // 2)
    d.text((cx, cy), f"{pct}%", font=F(ROBOTO, 11), fill="white", anchor="mm")
    flame(d, cx - 8 * S, 55 * S, 7 * S)
    d.text((cx, 55 * S), str(streak), font=F(ROBOTO, 10), fill="white", anchor="lm")
    glyph_in_crop(im, 10, "1x1-ring")
    return im

def streak_pill(n):
    im, d = pill(68, 68)
    cx = (12 + (68 - 12 - 10) / 2) * S
    flame(d, cx, 20 * S, 11 * S)
    d.text((cx, 41 * S), str(n), font=F(ROBOTO, 18), fill="white", anchor="mm")
    d.text((cx, 55 * S), "dias", font=F(ROBOTO, 9), fill=(255, 255, 255, 190), anchor="mm")
    glyph_in_crop(im, 10, "1x1-streak")
    return im

def two_line_pill(label, main, msp, maxl, w=154, h=68, tag=""):
    im, d = pill(w, h)
    tw = (w - PAD_S - PAD_E) * S
    f = F(ROBOTO, msp)
    ml = wrap_px(d, main, f, tw)
    if len(ml) > maxl:
        ml = ml[:maxl]
        while d.textlength(ml[-1] + "…", font=f) > tw:
            ml[-1] = ml[-1].rsplit(" ", 1)[0] if " " in ml[-1] else ml[-1][:-1]
        ml[-1] += "…"
    lab = F(ROBOTO, 9)
    total = 11 * S + 2 * S + len(ml) * msp * 1.2 * S
    th = (h - PAD_T - PAD_B) * S
    if total > th + 4 * S:
        problems.append((tag, "altura", total / S))
    y = PAD_T * S + (th - total) / 2
    x = PAD_S * S
    d.text((x, y), label, font=lab, fill=(255, 255, 255, 180))
    y += 13 * S
    for l in ml:
        d.text((x, y), l, font=f, fill="white")
        y += msp * 1.2 * S
    glyph_in_crop(im, CROP_L, tag)
    return im

V = load()
print({k: (len(t), t) for k, t in V.items()})

W, H = 3200, 5200
canvas = Image.new("RGB", (W, H), (40, 58, 110))
cd = ImageDraw.Draw(canvas)
for yy in range(H):
    t = yy / H
    cd.line([(0, yy), (W, yy)], fill=(int(36 + 40 * t), int(52 + 24 * t), int(120 - 24 * t)))

title_f = ImageFont.truetype(ROBOTO, 40)
sub_f = ImageFont.truetype(ROBOTO, 24)
cap_f = ImageFont.truetype(ROBOTO, 22)

cd.text((40, 24), "Bíblia Estudo v1.2.5 · recorte esquerdo de 22dp (faixa escura) não pode tocar o texto", font=title_f, fill="white")
cd.text((40, 78), "Padding 26dp à esquerda, 12dp à direita, 8dp em cima/baixo. Linha vermelha = limite do recorte.", font=sub_f, fill=(255, 200, 200))

y = 130
cd.text((40, y), "Versículo 2x1 · 154×68dp  (caso do Igor: Fp 4:5, e versículos longos)", font=sub_f, fill="white")
y += 40
x0 = 40
for ref, text in V.items():
    x = x0
    _, n, sp, _ = verse_pill(text, ref, 154, 68, 0, "a")
    for p in range(n):
        im, _, _, _ = verse_pill(text, ref, 154, 68, p, "a")
        shown = apply_crop_overlay(im, CROP_L)
        canvas.paste(shown, (x, y), shown)
        x += shown.width + 20
    cd.text((x + 8, y + 40), f"{ref} · {len(text)} car. · {sp}sp · {n} pág.", font=cap_f, fill="white")
    y += 68 * S + 24

cd.text((40, y), "Mesmos versículos em 140×60 e 160×70, com o mesmo recorte de 22dp", font=sub_f, fill="white")
y += 40
for (wd, hd) in [(140, 60), (160, 70)]:
    for ref, text in V.items():
        x = x0
        _, n, sp, _ = verse_pill(text, ref, wd, hd, 0, "b")
        for p in range(n):
            im, _, _, _ = verse_pill(text, ref, wd, hd, p, "b")
            shown = apply_crop_overlay(im, CROP_L)
            canvas.paste(shown, (x, y), shown)
            x += shown.width + 14
        cd.text((x + 8, y + 16), f"{wd}×{hd} · {ref} · {sp}sp · {n} pág.", font=cap_f, fill="white")
        y += hd * S + 16
    y += 8

cd.text((40, y), "1x1 (referência, progresso, sequência) e 2x1 (plano de hoje, oração) com as mesmas folgas", font=sub_f, fill="white")
y += 40
x = 40
for im, crop in [
    (ref_pill("Jo 3:16"), 10),
    (ring_pill(42, 7), 10),
    (streak_pill(7), 10),
]:
    shown = apply_crop_overlay(im, crop)
    canvas.paste(shown, (x, y), shown)
    x += shown.width + 20
x += 16
for im in [
    two_line_pill("Bíblia em 1 ano · Dia 12", "Gn 28–30", 15, 2, tag="hoje"),
    two_line_pill("Oração · 3 em aberto", "Pela saúde da minha família e pela paz em casa nesta semana", 12, 2, tag="oracao"),
]:
    shown = apply_crop_overlay(im, CROP_L)
    canvas.paste(shown, (x, y), shown)
    x += shown.width + 20
y += 68 * S + 48

canvas = canvas.crop((0, 0, W, y))
canvas = canvas.resize((canvas.width // 2, canvas.height // 2), Image.LANCZOS)
out1 = "/workspace/biblia_previews/11_lock_v125.png"
out2 = "/workspace/biblia/docs/11_lock_v125.png"
canvas.save(out1)
canvas.save(out2)
print("saved", out1, canvas.size)
print("PROBLEMAS:", problems if problems else "nenhum (nenhum glifo no recorte de 22dp, nem com fonte larga)")

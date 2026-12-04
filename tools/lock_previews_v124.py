# -*- coding: utf-8 -*-
"""Previa dos widgets de bloqueio v1.2.4 (porta do TextFit.fitFull) + checagem de corte."""
import sqlite3, re, math
from PIL import Image, ImageDraw, ImageFont
S = 4
ROBOTO = '/workspace/fonts/roboto.ttf'
WIDE = '/workspace/fonts/poppins_medium.ttf'   # pior caso: bem mais larga que a fonte do sistema
DB = '/workspace/biblia/app/src/main/assets/biblia.db'

def lines_needed(text, cpl):
    n, cur = 1, 0
    for w in text.split():
        if cur == 0: cur = len(w)
        elif cur + 1 + len(w) <= cpl: cur += 1 + len(w)
        else: n += 1; cur = len(w)
        while cur > cpl: n += 1; cur -= cpl
    return n

def fits(text, w, h, sp, lm=1.2, cw=0.52):
    ml = max(1, int(h / (sp * lm)))
    cpl = max(6, int(w / (sp * cw)))
    return lines_needed(text, cpl) <= ml

def split_pages(body, n):
    words = body.split(); pages = max(1, min(n, len(words)))
    if pages == 1: return [' '.join(words)]
    ends, pos = [], 0
    for i, wd in enumerate(words):
        pos += len(wd) + (1 if i > 0 else 0); ends.append(pos)
    total = pos; cuts = []; prev = -1
    for k in range(1, pages):
        ideal = total * k / pages; best, bs = -1, 1e18
        for i in range(prev + 1, len(words) - (pages - k)):
            sc = abs(ends[i] - ideal) - (total * 0.08 if words[i][-1] in ',;:.!?”’)"' else 0)
            if sc < bs: bs, best = sc, i
        cuts.append(best); prev = best
    out, st = [], 0
    for c in cuts: out.append(' '.join(words[st:c + 1])); st = c + 1
    out.append(' '.join(words[st:])); return out

def fit_full(body, ref, w, h, start=13.0, mn=8.5, maxp=12):
    single = f' — {ref}'; sp = start
    while sp >= mn - .01:
        if fits(body + single, w, h, sp): return [body + single], [single], sp
        sp -= .5
    for n in range(2, maxp + 1):
        ch = split_pages(body, n)
        if len(ch) < n: break
        sf = [f' — {ref} · {i+1}/{len(ch)}' for i in range(len(ch))]
        full = [c + s for c, s in zip(ch, sf)]; s2 = start
        while s2 >= mn - .01:
            if all(fits(t, w, h, s2) for t in full): return full, sf, s2
            s2 -= .5
    ch = split_pages(body, maxp)
    sf = [f' — {ref} · {i+1}/{len(ch)}' for i in range(len(ch))]
    return [c + s for c, s in zip(ch, sf)], sf, mn

def wrap_px(d, text, f, wpx):
    out, cur = [], ''
    for wd in text.split():
        x = (cur + ' ' + wd).strip()
        if d.textlength(x, font=f) <= wpx: cur = x
        else: out.append(cur); cur = wd
    return out + [cur]

def load():
    c = sqlite3.connect(DB)
    def v(b, ch, vs): return c.execute('select text from verses where book=? and chapter=? and verse=?', (b, ch, vs)).fetchone()[0]
    r = {'Sl 23:1': v(19, 23, 1), 'Jo 3:16': v(43, 3, 16)}
    cand = c.execute("select book,chapter,verse,text from verses where length(text) between 196 and 206 and book in (49,50,45,44,23) limit 1").fetchone()
    names = {49: 'Ef', 50: 'Fp', 45: 'Rm', 44: 'At', 23: 'Is'}
    r[f'{names[cand[0]]} {cand[1]}:{cand[2]}'] = cand[3]
    return r

FONTS = {}
def F(path, sp):
    k = (path, sp)
    if k not in FONTS: FONTS[k] = ImageFont.truetype(path, max(1, int(round(sp * S))))
    return FONTS[k]

BG = (66, 84, 128)
def pill(wdp, hdp):
    im = Image.new('RGBA', (int(wdp * S), int(hdp * S)), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, im.width - 1, im.height - 1], radius=int(min(wdp, hdp) * .42 * S), fill=(255, 255, 255, 46), outline=(255, 255, 255, 90), width=2)
    return im, d

problems = []
def verse_pill(text, ref, wdp, hdp, page_i, tag):
    # texto real: ocupa wdp-28 x hdp-18; o ajuste usa o tamanho "informado" limitado a 150/70
    fw = max(72, (min(wdp, 150) - 28) * .92); fh = max(28, min(hdp, 70) - 18)
    pages, sufs, sp = fit_full(text, ref, fw, fh)
    pg = pages[min(page_i, len(pages) - 1)]; sf = sufs[min(page_i, len(pages) - 1)]
    im, d = pill(wdp, hdp)
    tw, th = wdp - 28, hdp - 18
    # checagem pior caso (fonte larga) em TODAS as paginas
    for t in pages:
        ls = wrap_px(ImageDraw.Draw(Image.new('L', (1, 1))), t, F(WIDE, sp), tw * S)
        if len(ls) * sp * 1.2 > th + 0.01: problems.append((tag, ref, wdp, hdp, 'altura', len(ls), sp))
    body_f, suf_f = F(ROBOTO, sp), F(ROBOTO, sp * .85)
    lines = wrap_px(d, pg, body_f, tw * S)
    pitch = sp * 1.2 * S; y = 8 * S + (th * S - len(lines) * pitch) / 2
    body = pg[:len(pg) - len(sf)]
    pos = 0
    for ln in lines:
        x = 14 * S; cur = ln
        # desenha em duas cores (corpo/sufixo)
        i0 = pos; seg_end = len(body)
        words = ln
        b_part = ln[:max(0, min(len(ln), seg_end - pos))]
        s_part = ln[len(b_part):]
        d.text((x, y), b_part, font=body_f, fill='white')
        if s_part:
            xx = x + d.textlength(b_part, font=body_f)
            d.text((xx, y + (sp - sp * .85) * S * .1), s_part, font=suf_f, fill=(255, 255, 255, 170))
        pos += len(ln) + 1; y += pitch
    return im, len(pages), sp

def ring_pill(pct, streak):
    im, d = pill(68, 68)
    cx, cy, r = 34 * S, 27 * S, 17 * S
    d.arc([cx - r, cy - r, cx + r, cy + r], 0, 360, fill=(255, 255, 255, 90), width=5 * S // 2)
    d.arc([cx - r, cy - r, cx + r, cy + r], -90, -90 + 360 * pct / 100, fill='white', width=5 * S // 2)
    d.text((cx, cy), f'{pct}%', font=F(ROBOTO, 11), fill='white', anchor='mm')
    flame(d, 26 * S, 55 * S, 7 * S); d.text((33 * S, 55 * S), str(streak), font=F(ROBOTO, 10), fill='white', anchor='lm')
    return im

def flame(d, cx, cy, h):
    pts = [(cx, cy - h), (cx + h * .55, cy - h * .1), (cx + h * .5, cy + h * .5), (cx, cy + h), (cx - h * .5, cy + h * .5), (cx - h * .55, cy - h * .1), (cx - h * .1, cy - h * .45)]
    d.polygon(pts, fill='white'); d.ellipse([cx - h * .22, cy + h * .2, cx + h * .22, cy + h * .75], fill=(80, 98, 142))

def streak_pill(n):
    im, d = pill(68, 68)
    flame(d, 34 * S, 20 * S, 11 * S)
    d.text((34 * S, 41 * S), str(n), font=F(ROBOTO, 18), fill='white', anchor='mm')
    d.text((34 * S, 55 * S), 'dias', font=F(ROBOTO, 9), fill=(255, 255, 255, 190), anchor='mm')
    return im

def ref_pill(ref):
    im, d = pill(68, 68)
    d.text((34 * S, 26 * S), '✝', font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 15 * S), fill='white', anchor='mm')
    d.text((34 * S, 46 * S), ref, font=F(ROBOTO, 11), fill='white', anchor='mm')
    return im

def two_line_pill(label, main, msp, maxl, w=154, h=68, tag=''):
    im, d = pill(w, h); tw = (w - 28) * S
    f = F(ROBOTO, msp); ml = wrap_px(d, main, f, tw)
    if len(ml) > maxl:
        ml = ml[:maxl]; 
        while d.textlength(ml[-1] + '…', font=f) > tw: ml[-1] = ml[-1].rsplit(' ', 1)[0] if ' ' in ml[-1] else ml[-1][:-1]
        ml[-1] += '…'
    lab = F(ROBOTO, 9)
    total = 11 * S + 2 * S + len(ml) * msp * 1.2 * S
    if total > (h - 18) * S + 4 * S: problems.append((tag, 'altura', total / S))
    y = 8 * S + ((h - 18) * S - total) / 2
    d.text((14 * S, y), label, font=lab, fill=(255, 255, 255, 180)); y += 13 * S
    for l in ml: d.text((14 * S, y), l, font=f, fill='white'); y += msp * 1.2 * S
    return im

V = load(); print({k: len(t) for k, t in V.items()})
W, H = 2900, 3400
canvas = Image.new('RGB', (W, H), BG); cd = ImageDraw.Draw(canvas)
for yy in range(H):
    t = yy / H; cd.line([(0, yy), (W, yy)], fill=(int(40 + 50 * t), int(60 + 30 * t), int(130 - 30 * t)))
def title(x, y, t): cd.text((x, y), t, font=ImageFont.truetype(ROBOTO, 30), fill='white')
cd.text((40, 24), 'Bíblia Estudo v1.2.4 · widgets da tela de bloqueio (1x1 e 2x1)', font=ImageFont.truetype(ROBOTO, 44), fill='white')
y = 100
title(40, y, 'Versículo completo (2x1) · 154×68dp (tamanho informado pelo One UI)'); y += 44
x0 = 40
for ref, text in V.items():
    pages_n = None; x = x0
    first, n, sp = verse_pill(text, ref, 154, 68, 0, 'a')
    for p in range(n):
        im, _, _ = verse_pill(text, ref, 154, 68, p, 'a')
        canvas.paste(im, (x, y), im); x += im.width + 24
    cd.text((x + 10, y + 30), f'{ref} · {len(text)} car. · {sp}sp · {n} pág.', font=ImageFont.truetype(ROBOTO, 24), fill='white')
    y += 68 * S + 28
title(40, y, 'Mesmo versículo em pílulas mais estreitas (140×60dp e 160×70dp)'); y += 44
for (wd, hd) in [(140, 60), (160, 70)]:
    for ref, text in V.items():
        x = x0
        _, n, sp = verse_pill(text, ref, wd, hd, 0, 'b')
        for p in range(n):
            im, _, _ = verse_pill(text, ref, wd, hd, p, 'b')
            canvas.paste(im, (x, y), im); x += im.width + 14
        cd.text((x + 10, y + 20), f'{wd}x{hd} · {ref} · {sp}sp · {n} pág.', font=ImageFont.truetype(ROBOTO, 22), fill='white')
        y += hd * S + 16
y += 10
title(40, y, '1x1: Referência · Progresso do plano · Sequência    |    2x1: Plano de hoje · Oração'); y += 44
x = 40
for im in [ref_pill('Jo 3:16'), ring_pill(42, 7), streak_pill(7)]:
    canvas.paste(im, (x, y), im); x += im.width + 24
x += 20
for im in [two_line_pill('Bíblia em 1 ano · Dia 12', 'Gn 28–30', 15, 2, tag='hoje'),
           two_line_pill('Oração · 3 em aberto', 'Pela saúde da minha família e pela paz em casa nesta semana', 12, 2, tag='oracao')]:
    canvas.paste(im, (x, y), im); x += im.width + 24
canvas = canvas.crop((0, 0, W, y + 68 * S + 40))
canvas = canvas.resize((canvas.width // 2, canvas.height // 2), Image.LANCZOS)
canvas.save('/workspace/biblia_previews/10_lock_widgets_v124.png')
canvas.save('/workspace/biblia/docs/10_lock_widgets_v124.png')
print('PROBLEMAS:', problems if problems else 'nenhum (sem corte, nem no pior caso de fonte larga)')

"""Gera as imagens de prévia dos widgets (res/drawable-nodpi) e um mockup em /workspace/biblia_previews."""
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os
HERE = os.path.dirname(__file__)
OUTD = os.path.join(HERE, '..', 'app', 'src', 'main', 'res', 'drawable-nodpi')
SANS = '/workspace/fonts/roboto.ttf'
SERIF = '/usr/share/fonts/truetype/sand-box/google/Noto Serif/NotoSerif-Italic-VariableFont_wdth,wght.ttf'
SYM = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
S = 3
TEXT = 'O SENHOR é meu pastor, nada me faltará. Ele me faz deitar em verdes pastos, e leva-me a águas tranquilas.'
def font(p, s): return ImageFont.truetype(p, int(s * S))
def wrap(d, t, f, w):
    out, cur = [], ''
    for word in t.split():
        x = (cur + ' ' + word).strip()
        if d.textlength(x, font=f) <= w: cur = x
        else: out.append(cur); cur = word
    return out + [cur]
def widget(wdp, hdp, kind, dark=False, alpha=255, accent=(122, 75, 30)):
    W, H = wdp * S, hdp * S
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    bg = (28, 28, 30, alpha) if dark else (255, 255, 255, alpha)
    fg = (242, 242, 245) if dark else (22, 24, 29); sub = (180, 182, 189) if dark else (94, 97, 104)
    d.rounded_rectangle([0, 0, W - 1, H - 1], radius=26 * S, fill=bg)
    d.text((16 * S, 14 * S), '✝', font=font(SYM, 12), fill=accent)
    d.text((32 * S, 14 * S), 'Hoje' if kind == 0 else 'Versículo do dia', font=font(SANS, 12), fill=accent)
    size = {0: 13, 1: 15, 2: 19}[kind]; f = font(SERIF if kind == 2 else SANS, size)
    lines = wrap(d, '“' + (TEXT if kind else 'O SENHOR é meu pastor, nada me faltará.') + '”', f, W - 32 * S)
    maxl = int((H - (40 + 30) * S) / (size * 1.35 * S))
    y = (36 if kind != 2 else 44) * S
    for l in lines[:maxl]:
        d.text((16 * S, y), l, font=f, fill=fg); y += int(size * 1.35 * S)
    d.text((16 * S, H - 26 * S), 'Sl 23:1' if kind == 0 else 'Salmos 23:1-2', font=font(SANS, 12), fill=sub)
    return im
sizes = {'small': (150, 150, 0), 'medium': (320, 150, 1), 'large': (320, 320, 2)}
for n, (w, h, k) in sizes.items():
    widget(w, h, k).resize((w * 2, h * 2), Image.LANCZOS).save(f'{OUTD}/widget_preview_{n}.png')
# mockup: tela inicial + tela de bloqueio
M = Image.new('RGB', (1080 * 2 + 60, 2340), (20, 20, 20))
def wallpaper(w, h):
    g = Image.new('RGB', (w, h)); d = ImageDraw.Draw(g)
    for y in range(h):
        t = y / h; d.line([(0, y), (w, y)], fill=(int(30 + 60 * t), int(60 + 40 * t), int(140 - 40 * t)))
    return g
home = wallpaper(1080, 2340)
home.paste(s := widget(320, 150, 1, alpha=255), (60, 260), s)
home.paste(s := widget(150, 150, 0, dark=True, alpha=170, accent=(169, 199, 255)), (60, 790), s)
home.paste(s := widget(150, 150, 0, alpha=160, accent=(30, 79, 168)), (570, 790), s)
home.paste(s := widget(320, 320, 2, dark=True, accent=(240, 188, 133)), (60, 1300), s)
d = ImageDraw.Draw(home); d.text((60, 130), 'Tela inicial: 4x2, 2x2 (translúcido), 4x4', font=font(SANS, 14), fill='white')
lock = wallpaper(1080, 2340).filter(ImageFilter.GaussianBlur(4)); d = ImageDraw.Draw(lock)
d.text((540, 420), '10:15', font=font(SANS, 64), fill='white', anchor='mm')
d.text((540, 600), 'quinta-feira, 3 de dezembro', font=font(SANS, 14), fill='white', anchor='mm')
# pílulas desenhadas pelo sistema (monocromáticas)
d.rounded_rectangle([250, 700, 454, 904], radius=60, fill=(70, 90, 140), outline=(255, 255, 255))
d.text((352, 770), '✝', font=font(SYM, 18), fill='white', anchor='mm'); d.text((352, 840), 'Sl 23:1', font=font(SANS, 11), fill='white', anchor='mm')
d.rounded_rectangle([484, 700, 946, 904], radius=60, fill=(70, 90, 140), outline=(255, 255, 255))
d.text((520, 735), 'O SENHOR é meu pastor,', font=font(SANS, 12), fill='white')
d.text((520, 783), 'nada me faltará.', font=font(SANS, 12), fill='white')
d.text((520, 838), '✝ Sl 23:1', font=font(SYM, 10), fill=(220, 220, 220))
d.text((540, 1050), 'Tela de bloqueio (One UI 7+): 1x1 e 2x1', font=font(SANS, 14), fill='white', anchor='mm')
d.text((540, 1110), '(o sistema desenha o fundo e usa uma cor só)', font=font(SANS, 11), fill=(220, 220, 220), anchor='mm')
M.paste(home, (0, 0)); M.paste(lock, (1080 + 60, 0))
M.save('/workspace/biblia_previews/7_widgets.png')
print('ok')

"""Gera o ícone adaptativo (fundo em degradê, primeiro plano com transparência e camada monocromática) a partir de tools/icon_source.jpg."""
import numpy as np
from PIL import Image, ImageFilter, ImageDraw
import os
HERE = os.path.dirname(__file__)
RES = os.path.join(HERE, '..', 'app', 'src', 'main', 'res')
src = np.asarray(Image.open(os.path.join(HERE, 'icon_source.jpg')).convert('RGB')).astype(np.float64)
H, W, _ = src.shape
yy, xx = np.mgrid[0:H, 0:W] / (H - 1)
# máscara de fundo: dentro dos cantos arredondados e longe da arte (pixels azuis escuros, sem brilho)
r = 0.17; cx = np.clip(xx, r, 1 - r); cy = np.clip(yy, r, 1 - r)
inside = (xx - cx) ** 2 + (yy - cy) ** 2 < (r - 0.03) ** 2
lum = src.mean(axis=2)
bgmask = inside & (src[..., 0] < 22) & (lum < 70)
# ajusta polinômio de grau 3 em x,y por canal
def terms(x, y): return np.stack([x**i * y**j for i in range(4) for j in range(4) if i + j <= 3], -1)
A = terms(xx[bgmask], yy[bgmask])
coef = [np.linalg.lstsq(A, src[..., c][bgmask], rcond=None)[0] for c in range(3)]
T = terms(xx, yy)
bg = np.stack([T @ coef[c] for c in range(3)], -1).clip(0, 255)
# cor-para-alfa contra o fundo estimado
diff = src - bg
a = np.max(np.where(diff > 0, diff / np.maximum(255 - bg, 1), 0), axis=2)
a = np.where(inside, a, 0).clip(0, 1)
a = np.where(a < 0.035, 0, a)  # remove ruído do JPEG
fg = bg + diff / np.maximum(a[..., None], 1e-3)
fg = fg.clip(0, 255)
fg_img = Image.fromarray(np.dstack([fg, a * 255]).astype(np.uint8), 'RGBA')
bg_img = Image.fromarray(bg.astype(np.uint8), 'RGB')
# caixa da arte
ys, xs = np.where(a > 0.12)
x0, x1, y0, y1 = xs.min(), xs.max(), ys.min(), ys.max()
print('arte', x0, x1, y0, y1)
art = fg_img.crop((x0, y0, x1 + 1, y1 + 1))
L = 1024  # camada de 108dp em 1024 px
scale = (L * 64 / 108) / max(art.width, art.height * 1.05)
art = art.resize((round(art.width * scale), round(art.height * scale)), Image.LANCZOS)
fg_layer = Image.new('RGBA', (L, L), (0, 0, 0, 0))
fg_layer.paste(art, ((L - art.width) // 2, (L - art.height) // 2 + 10), art)
bg_layer = bg_img.crop((int(W * .08), int(H * .08), int(W * .92), int(H * .92))).resize((L, L), Image.LANCZOS).filter(ImageFilter.GaussianBlur(6))
# monocromático: só o que é claro (páginas e cruz)
fa = np.asarray(fg_layer).astype(np.float64)
lumf = fa[..., :3].mean(axis=2) / 255
mono_a = (fa[..., 3] / 255) * np.clip((lumf - 0.55) / 0.25, 0, 1)
mono_a = np.where(mono_a > 0.5, 1.0, mono_a * 1.6).clip(0, 1)
mono = Image.fromarray(np.dstack([np.full((L, L, 3), 255), mono_a * 255]).astype(np.uint8), 'RGBA')
dens = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
for d, k in dens.items():
    folder = os.path.join(RES, f'mipmap-{d}'); os.makedirs(folder, exist_ok=True)
    s = round(108 * k)
    fg_layer.resize((s, s), Image.LANCZOS).save(f'{folder}/ic_launcher_foreground.png')
    bg_layer.resize((s, s), Image.LANCZOS).save(f'{folder}/ic_launcher_background.png')
    mono.resize((s, s), Image.LANCZOS).save(f'{folder}/ic_launcher_monochrome.png')
    # ícone legado (48dp): composição recortada em quadrado arredondado e em círculo
    comp = bg_layer.convert('RGBA'); comp.alpha_composite(fg_layer)
    comp = comp.crop((L * 18 // 108, L * 18 // 108, L * 90 // 108, L * 90 // 108)).resize((round(48 * k) * 4,) * 2, Image.LANCZOS)
    n = comp.width
    for name, shape in [('ic_launcher', 'sq'), ('ic_launcher_round', 'ci')]:
        m = Image.new('L', (n, n), 0); dr = ImageDraw.Draw(m)
        if shape == 'sq': dr.rounded_rectangle([0, 0, n - 1, n - 1], radius=n * 0.22, fill=255)
        else: dr.ellipse([0, 0, n - 1, n - 1], fill=255)
        out = comp.copy(); out.putalpha(m)
        out.resize((round(48 * k),) * 2, Image.LANCZOS).save(f'{folder}/{name}.png')
# prévia
pv = Image.new('RGB', (1500, 560), (236, 238, 242))
comp = bg_layer.convert('RGBA'); comp.alpha_composite(fg_layer)
for i, (shape, im) in enumerate([('sq', comp), ('ci', comp), ('sq2', None)]):
    n = 400
    if im is None:
        im = Image.new('RGBA', (L, L), (215, 228, 255, 255)); t = mono.copy()
        tint = Image.new('RGBA', (L, L), (20, 50, 110, 255)); tint.putalpha(t.split()[3]); im.alpha_composite(tint)
    v = im.crop((L * 18 // 108, L * 18 // 108, L * 90 // 108, L * 90 // 108)).resize((n, n), Image.LANCZOS)
    m = Image.new('L', (n, n), 0); dr = ImageDraw.Draw(m)
    if shape == 'ci': dr.ellipse([0, 0, n - 1, n - 1], fill=255)
    else: dr.rounded_rectangle([0, 0, n - 1, n - 1], radius=n * 0.26, fill=255)
    pv.paste(v.convert('RGB'), (60 + i * 480, 60), m)
d = ImageDraw.Draw(pv)
for i, t in enumerate(['Squircle (One UI)', 'Círculo', 'Ícone temático (monocromático)']): d.text((60 + i * 480, 490), t, fill=(40, 40, 40))
pv.save('/workspace/biblia_previews/5_icone.png')
print('ok')

"""Gera mockups (não são capturas reais) das telas principais em /workspace/biblia_previews."""
from PIL import Image, ImageDraw, ImageFont
import sqlite3, json, textwrap, os
S = 3; W, H = 360 * S, 780 * S
OUT = '/workspace/biblia_previews'
ROOT = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets')
db = sqlite3.connect(os.path.join(ROOT, 'biblia.db'))
SERIF = '/usr/share/fonts/truetype/sand-box/google/Noto Serif/NotoSerif-VariableFont_wdth,wght.ttf'
SANS = '/workspace/fonts/roboto.ttf'
def f(size, serif=False, bold=False):
    ft = ImageFont.truetype(SERIF if serif else SANS, int(size * S))
    if bold:
        try: ft.set_variation_by_name('SemiBold' if serif else 'Bold')
        except Exception:
            try: ft.set_variation_by_axes([100, 600] if serif else [600, 100])
            except Exception: pass
    return ft
LIGHT = dict(bg=(251,247,240), on=(31,27,22), prim=(122,75,30), pc=(243,221,191), sc=(242,225,204), cont=(245,237,226), conth=(239,230,218), var=(81,69,58))
DARK = dict(bg=(0,0,0), on=(236,224,213), prim=(240,188,133), pc=(97,64,15), sc=(85,68,47), cont=(14,12,10), conth=(22,19,15), var=(211,196,180))
def d(x): return x * S
def sym(size): return ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', int(size * S))
def wrap(draw, text, font, width):
    words, lines, cur = text.split(), [], ''
    for w in words:
        t = (cur + ' ' + w).strip()
        if draw.textlength(t, font=font) <= width: cur = t
        else: lines.append(cur); cur = w
    if cur: lines.append(cur)
    return lines
def status(dr, c):
    dr.text((d(20), d(10)), '9:41', font=f(12), fill=c['on']); dr.text((d(300), d(10)), '▮ 88%', font=f(11), fill=c['on'])
def topbar(dr, c, title, back=False, icons=()):
    x = d(16)
    if back: dr.text((d(16), d(50)), '←', font=sym(22), fill=c['on']); x = d(56)
    dr.text((x, d(50)), title, font=f(21, True, True), fill=c['on'])
    for i, ic in enumerate(icons): dr.text((d(318 - i * 40), d(52)), ic, font=sym(18), fill=c['on'])
def navbar(im, dr, c, sel):
    dr.rectangle([0, d(700), W, H], fill=c['cont'])
    items = [('📖', 'Bíblia'), ('⚲', 'Buscar'), ('🎓', 'Estudo'), ('✦', 'Assistente'), ('☰', 'Mais')]
    for i, (ic, l) in enumerate(items):
        cx = d(36 + i * 72)
        if i == sel: dr.rounded_rectangle([cx - d(28), d(712), cx + d(28), d(744)], radius=d(16), fill=c['sc'])
        dr.text((cx, d(728)), ['❡', '⚲', '✎', '✦', '≡'][i], font=sym(17), fill=c['on'], anchor='mm')
        dr.text((cx, d(758)), l, font=f(11, bold=i == sel), fill=c['on'], anchor='mm')

def books():
    c = LIGHT; im = Image.new('RGB', (W, H), c['bg']); dr = ImageDraw.Draw(im); status(dr, c)
    topbar(dr, c, 'Bíblia Sagrada')
    dr.rounded_rectangle([d(16), d(96), d(344), d(176)], radius=d(14), fill=c['pc'])
    dr.text((d(34), d(112)), 'Continuar lendo', font=f(13, bold=True), fill=c['on'])
    dr.text((d(34), d(134)), 'João 3', font=f(24, True, True), fill=c['on'])
    dr.text((d(318), d(136)), '›', font=sym(26), fill=c['on'])
    dr.rounded_rectangle([d(16), d(190), d(344), d(230)], radius=d(20), outline=c['var'], width=S)
    dr.rounded_rectangle([d(16), d(190), d(180), d(230)], radius=d(20), fill=c['sc'])
    dr.text((d(98), d(210)), '✓ Antigo Testamento', font=f(12, bold=True), fill=c['on'], anchor='mm')
    dr.text((d(262), d(210)), 'Novo Testamento', font=f(12), fill=c['on'], anchor='mm')
    intros = json.load(open(os.path.join(ROOT, 'livros.json')))
    names = [('Gn','Gênesis',50),('Êx','Êxodo',40),('Lv','Levítico',27),('Nm','Números',36),('Dt','Deuteronômio',34),('Js','Josué',24),('Jz','Juízes',21),('Rt','Rute',4)]
    y = d(244)
    for i, (a, n, ch) in enumerate(names):
        dr.ellipse([d(24), y + d(10), d(64), y + d(50)], fill=c['sc'])
        dr.text((d(44), y + d(30)), a, font=f(13, bold=True), fill=c['on'], anchor='mm')
        dr.text((d(80), y + d(12)), n, font=f(16, bold=True), fill=c['on'])
        t = intros[i]['tema']; ft = f(12)
        while dr.textlength(t, font=ft) > d(200): t = t[:-2]
        dr.text((d(80), y + d(34)), t if t == intros[i]['tema'] else t + '…', font=ft, fill=c['var'])
        dr.text((d(336), y + d(22)), f'{ch} cap.', font=f(12), fill=c['var'], anchor='ra')
        y += d(56)
    navbar(im, dr, c, 0); im.save(f'{OUT}/1_biblia_livros.png')

def reader():
    c = LIGHT; im = Image.new('RGB', (W, H), c['bg']); dr = ImageDraw.Draw(im); status(dr, c)
    topbar(dr, c, 'João 3', back=True, icons=('Aa', '☀'))
    dr.text((d(20), d(96)), 'Capítulo 3', font=f(13, bold=True), fill=c['prim'])
    vs = db.execute('select verse,text from verses where book=43 and chapter=3 and verse between 14 and 21').fetchall()
    y = d(120); ft = f(17, True)
    for v, t in vs:
        lines = wrap(dr, f'{v}  {t}', ft, d(312))
        hh = len(lines) * d(27) + d(8)
        if v == 16: dr.rounded_rectangle([d(14), y - d(2), d(346), y + hh - d(4)], radius=d(8), fill=(253, 228, 140))
        if v == 17: dr.rounded_rectangle([d(14), y - d(2), d(346), y + hh - d(4)], radius=d(8), fill=(232, 220, 205))
        for i, l in enumerate(lines):
            if i == 0:
                num = str(v); dr.text((d(20), y - d(2)), num, font=f(11, bold=True), fill=c['prim'])
                dr.text((d(20) + dr.textlength(num + ' ', font=f(11)) + d(4), y), l[len(num):].strip() + ('' if True else ''), font=ft, fill=c['on'])
            else: dr.text((d(20), y), l, font=ft, fill=c['on'])
            if v == 16 and i == len(lines) - 1: dr.text((d(20) + dr.textlength(l + '  ', font=ft), y + d(2)), '★', font=sym(15), fill=c['prim'])
            y += d(27)
        y += d(8)
        if y > d(620): break
    # barra de seleção
    dr.rectangle([0, d(640), W, H], fill=c['cont'])
    cols = [(255,224,102),(155,229,143),(142,201,255),(255,168,200),(255,192,122)]
    for i, col in enumerate(cols): dr.ellipse([d(20 + i * 40), d(650), d(50 + i * 40), d(680)], fill=col)
    dr.text((d(290), d(658)), '1 sel.  ✕', font=sym(12), fill=c['on'])
    for i, (ic, l) in enumerate([('★', 'Favoritar'), ('✎', 'Nota'), ('❐', 'Copiar'), ('↗', 'Enviar'), ('✦', 'Explicar')]):
        cx = d(36 + i * 72)
        dr.text((cx, d(706)), ic, font=sym(20), fill=c['on'], anchor='mm'); dr.text((cx, d(732)), l, font=f(11), fill=c['on'], anchor='mm')
    im.save(f'{OUT}/2_leitor_joao3.png')

def explain():
    c = DARK; im = Image.new('RGB', (W, H), c['bg']); dr = ImageDraw.Draw(im); status(dr, c)
    topbar(dr, c, 'Salmos 23', back=True, icons=('Aa', '☀'))
    vs = db.execute('select verse,text from verses where book=19 and chapter=23').fetchall()
    y = d(100); ft = f(17, True)
    for v, t in vs[:3]:
        for l in wrap(dr, f'{v} {t}', ft, d(312)): dr.text((d(20), y), l, font=ft, fill=(120, 110, 100)); y += d(27)
    dr.rectangle([0, 0, W, d(250)], fill=None)
    ov = Image.new('RGBA', (W, H), (0, 0, 0, 150)); im.paste(ov, (0, 0), ov); dr = ImageDraw.Draw(im)
    dr.rounded_rectangle([0, d(190), W, H + d(30)], radius=d(28), fill=(28, 24, 20))
    dr.rounded_rectangle([d(164), d(202), d(196), d(206)], radius=d(2), fill=(120, 110, 100))
    dr.text((d(20), d(222)), 'Entender Salmos 23', font=f(22, True, True), fill=c['on'])
    dr.text((d(20), d(262)), 'Sobre o livro', font=f(13, bold=True), fill=c['prim'])
    dr.text((d(20), d(282)), 'Oração e louvor', font=f(14, bold=True), fill=c['on'])
    dr.text((d(20), d(302)), 'Autor: Davi e outros · c. 1400–450 a.C.', font=f(12), fill=c['var'])
    dr.text((d(20), d(332)), 'Explicação do capítulo', font=f(13, bold=True), fill=c['prim'])
    blocks = [('Resumo', 'Davi descreve Deus como o pastor que cuida, guia, protege e acolhe. O salmo passa da imagem do pastor (v. 1–4) para a do anfitrião que prepara uma mesa (v. 5–6).'),
              ('Contexto', 'Davi foi pastor antes de ser rei e conhecia o trabalho de conduzir ovelhas a pastos e águas e defendê-las de predadores.'),
              ('Lições e aplicação', '• Deus supre o essencial ("nada me faltará").\n• Sua presença acompanha mesmo no vale da sombra da morte.')]
    y = d(356)
    for t, b in blocks:
        dr.text((d(20), y), t, font=f(14, bold=True), fill=c['prim']); y += d(22)
        for para in b.split('\n'):
            for l in wrap(dr, para, f(13), d(320)): dr.text((d(20), y), l, font=f(13), fill=c['on']); y += d(19)
        y += d(10)
    dr.text((d(20), y), 'Gerar novamente', font=f(13, bold=True), fill=c['prim']); y += d(24)
    dr.text((d(20), y), 'Gerado por IA (Gemini). Confira sempre com o texto bíblico.', font=f(10), fill=c['var'])
    im.save(f'{OUT}/3_entender_capitulo_amoled.png')

def character():
    c = LIGHT; im = Image.new('RGB', (W, H), c['bg']); dr = ImageDraw.Draw(im); status(dr, c)
    p = [x for x in json.load(open(os.path.join(ROOT, 'personagens.json'))) if x['nome'] == 'Davi'][0]
    topbar(dr, c, 'Davi', back=True)
    dr.text((d(20), d(96)), 'Davi', font=f(28, True, True), fill=c['on'])
    dr.text((d(20), d(138)), p['titulo'], font=f(16), fill=c['prim'])
    y = d(172)
    dr.text((d(20), y), 'Quem foi', font=f(14, bold=True), fill=c['prim']); y += d(24)
    for l in wrap(dr, p['resumo'], f(15), d(320)): dr.text((d(20), y), l, font=f(15), fill=c['on']); y += d(22)
    y += d(10); dr.text((d(20), y), 'Onde aparece', font=f(14, bold=True), fill=c['prim']); y += d(24)
    for l in wrap(dr, p['aparece'], f(13), d(320)): dr.text((d(20), y), l, font=f(13), fill=c['on']); y += d(20)
    y += d(10); dr.text((d(20), y), 'Versículos-chave', font=f(14, bold=True), fill=c['prim']); y += d(26)
    names = {9: '1 Samuel', 10: '2 Samuel', 19: 'Salmos', 44: 'Atos'}
    codes = {'1SA': 9, '2SA': 10, 'PSA': 19, 'ACT': 44}
    for r in p['versos'][:3]:
        code, cv = r.split(' '); ch, v = cv.split(':')
        t = db.execute('select text from verses where book=? and chapter=? and verse=?', (codes[code], int(ch), int(v))).fetchone()[0]
        lines = wrap(dr, '“' + t + '”', f(13, True), d(296))[:3]
        hh = d(34) + len(lines) * d(19)
        dr.rounded_rectangle([d(16), y, d(344), y + hh], radius=d(14), fill=c['conth'])
        dr.text((d(30), y + d(10)), f'{names[codes[code]]} {cv}', font=f(13, bold=True), fill=c['prim'])
        for i, l in enumerate(lines): dr.text((d(30), y + d(30) + i * d(19)), l, font=f(13, True), fill=c['on'])
        y += hh + d(8)
    dr.rounded_rectangle([d(20), y + d(6), d(220), y + d(46)], radius=d(20), fill=c['sc'])
    dr.text((d(120), y + d(26)), 'Gerar estudo com IA', font=f(13, bold=True), fill=c['on'], anchor='mm')
    im.save(f'{OUT}/4_personagem_davi.png')

books(); reader(); explain(); character()
print('ok')

def settings():
    c = LIGHT; acc = (30, 79, 168)
    c = dict(c, prim=acc, sc=(220, 230, 248), bg=(250, 251, 254), cont=(238, 242, 250), conth=(230, 236, 248), pc=(214, 226, 250))
    im = Image.new('RGB', (W, H), c['bg']); dr = ImageDraw.Draw(im); status(dr, c)
    topbar(dr, c, 'Ajustes', back=True)
    y = d(92)
    def title(t):
        nonlocal y; dr.text((d(16), y), t, font=f(13, bold=True), fill=c['prim']); y += d(24)
    title('Tema')
    labels = ['Sistema', 'Claro', 'Escuro', 'AMOLED']
    dr.rounded_rectangle([d(16), y, d(344), y + d(38)], radius=d(19), outline=c['var'], width=S)
    for i, l in enumerate(labels):
        x0 = d(16 + i * 82)
        if i == 1: dr.rounded_rectangle([x0, y, x0 + d(82), y + d(38)], radius=d(19), fill=c['sc'])
        dr.text((x0 + d(41), y + d(19)), l, font=f(12, bold=i == 1), fill=c['on'], anchor='mm')
    y += d(54); title('Cor de destaque')
    cols = [('Clássico', (122, 75, 30)), ('Azul', (30, 79, 168)), ('Dourado', (138, 106, 0)), ('Vinho', (140, 29, 64)), ('Verde', (46, 107, 58)),
            ('Roxo', (94, 58, 168)), ('Teal', (0, 105, 107)), ('Rosa', (176, 48, 106)), ('Material You', (103, 80, 164))]
    for i, (n, col) in enumerate(cols):
        cx = d(40 + (i % 5) * 68); cy = y + d(24) + (i // 5) * d(70)
        dr.ellipse([cx - d(22), cy - d(22), cx + d(22), cy + d(22)], fill=col)
        if n == 'Azul':
            dr.ellipse([cx - d(25), cy - d(25), cx + d(25), cy + d(25)], outline=c['on'], width=d(3))
            dr.text((cx, cy), '✓', font=sym(18), fill='white', anchor='mm')
        dr.text((cx, cy + d(32)), n, font=f(10), fill=c['on'], anchor='mm')
    y += d(150); title('Tradução da Bíblia')
    trs = [('Bíblia Livre', 'Revisão moderna da Almeida (1819)', True), ('Almeida 1911', 'Ortografia original de 1911', False),
           ('Bíblia Portuguesa Mundial', 'Linguagem atual, domínio público', False), ('Nova Bíblia Viva (Biblica Open)', 'Paráfrase em linguagem simples', False)]
    for n, desc, sel in trs:
        dr.rounded_rectangle([d(16), y, d(344), y + d(50)], radius=d(14), fill=c['sc'] if sel else c['cont'])
        dr.ellipse([d(28), y + d(16), d(46), y + d(34)], outline=c['prim'], width=d(2))
        if sel: dr.ellipse([d(32), y + d(20), d(42), y + d(30)], fill=c['prim'])
        dr.text((d(58), y + d(8)), n, font=f(13, bold=True), fill=c['on']); dr.text((d(58), y + d(28)), desc, font=f(11), fill=c['var'])
        y += d(56)
    y += d(4); title('Fonte de leitura')
    fonts = [('Serifada', SERIF), ('Literata', '/usr/share/fonts/truetype/sand-box/google/Literata/Literata-VariableFont_opsz,wght.ttf'),
             ('Lora', '/usr/share/fonts/truetype/sand-box/google/Lora/Lora-VariableFont_wght.ttf'), ('Lexend', '/usr/share/fonts/truetype/sand-box/google/Lexend/Lexend-VariableFont_wght.ttf')]
    x = d(16)
    for i, (n, p) in enumerate(fonts):
        ft = ImageFont.truetype(p, d(13)); w = dr.textlength(n, font=ft) + d(24)
        dr.rounded_rectangle([x, y, x + w, y + d(32)], radius=d(8), fill=c['sc'] if i == 1 else None, outline=c['var'], width=S)
        dr.text((x + d(12), y + d(7)), n, font=ft, fill=c['on']); x += w + d(8)
    y += d(44)
    dr.text((d(16), y), 'Espaçamento entre linhas: 1,6×', font=f(12), fill=c['on']); y += d(22)
    dr.rounded_rectangle([d(16), y, d(344), y + d(6)], radius=d(3), fill=c['sc']); dr.rounded_rectangle([d(16), y, d(170), y + d(6)], radius=d(3), fill=c['prim'])
    dr.ellipse([d(162), y - d(7), d(180), y + d(13)], fill=c['prim']); y += d(26)
    title('Versículo do dia')
    dr.text((d(16), y), 'Notificação diária', font=f(14), fill=c['on']); dr.text((d(16), y + d(20)), 'Todos os dias às 08:00', font=f(11), fill=c['var'])
    dr.rounded_rectangle([d(296), y + d(4), d(344), y + d(32)], radius=d(14), fill=c['prim']); dr.ellipse([d(320), y + d(8), d(340), y + d(28)], fill='white')
    im.save(f'{OUT}/6_ajustes_cores_fontes_traducoes.png')

settings()

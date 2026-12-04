"""Gera os bancos SQLite das traduções em app/src/main/assets/.
  livre  : Bíblia Livre (eBible.org porbr2018, CC BY 3.0 BR)            -> biblia.db
  a1911  : Almeida 1911 (CrossWire PorAlmeida1911, domínio público)     -> biblia_a1911.db
  bpm    : Bíblia Portuguesa Mundial (eBible.org porbrbsl, dom. público) -> biblia_bpm.db
  nbv    : Biblica Open Nova Bíblia Viva (eBible.org poronbv, CC BY-SA 4.0) -> biblia_nbv.db
  kjv    : King James Version 1769 (eBible.org eng-kjv2006, domínio público) -> biblia_kjv.db
Uso: python3 tools/build_db.py  (precisa de /tmp/bl, /tmp/tr com os arquivos baixados; a1911 usa pysword)"""
import sqlite3, unicodedata, re, os, sys
ASSETS = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets')
CODES = "GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SOL ISA JER LAM EZE DAN HOS JOE AMO OBA JON MIC NAH HAB ZEP HAG ZEC MAL MAT MAR LUK JOH ACT ROM 1CO 2CO GAL EPH PHI COL 1TH 2TH 1TI 2TI TIT PHM HEB JAM 1PE 2PE 1JO 2JO 3JO JUD REV".split()
def plain(s):
    s = unicodedata.normalize('NFD', s.lower())
    return ''.join(c for c in s if unicodedata.category(c) != 'Mn')
def vpl(path):
    for line in open(path, encoding='utf-8'):
        m = re.match(r'^(\S+) (\d+):(\d+) (.*)$', line.rstrip('\n'))
        if m and m[1] in CODES and m[4].strip():
            yield CODES.index(m[1]) + 1, int(m[2]), int(m[3]), m[4].replace("¶", "").strip()
def sword():
    from pysword.modules import SwordModules
    ms = SwordModules('/tmp/tr/a1911.zip'); ms.parse_modules()
    bible = ms.get_bible_from_module('PorAlmeida1911')
    st = bible.get_structure()
    books = st.get_books()['ot'] + st.get_books()['nt']
    assert len(books) == 66
    for bi, bk in enumerate(books):
        for ci, n in enumerate(bk.chapter_lengths):
            for v in range(1, n + 1):
                t = bible.get(books=[bk.name], chapters=[ci + 1], verses=[v], clean=True).strip()
                if t: yield bi + 1, ci + 1, v, t
def build(out, rows):
    out = os.path.join(ASSETS, out)
    if os.path.exists(out): os.remove(out)
    db = sqlite3.connect(out)
    db.execute("CREATE TABLE verses (id INTEGER NOT NULL, book INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, text TEXT NOT NULL, plain TEXT NOT NULL, PRIMARY KEY(id))")
    data = {}
    for b, c, v, t in rows:
        t = re.sub(r'\s+([,.;:!?])', r'\1', re.sub(r'\s+', ' ', re.sub(r'\s+\]', ']', t))).strip()
        data[b * 1000000 + c * 1000 + v] = (b, c, v, t)
    db.executemany("INSERT INTO verses VALUES (?,?,?,?,?,?)", [(k, b, c, v, t, plain(t)) for k, (b, c, v, t) in sorted(data.items())])
    db.execute("CREATE INDEX idx_bc ON verses(book, chapter)")
    db.commit(); db.execute("VACUUM"); db.close()
    print(out, len(data), 'versículos', os.path.getsize(out) // 1024, 'KB')
which = sys.argv[1:] or ['livre', 'a1911', 'bpm', 'nbv', 'kjv']
if 'livre' in which: build('biblia.db', vpl('/tmp/bl/porbr2018_vpl.txt'))
if 'a1911' in which: build('biblia_a1911.db', sword())
if 'bpm' in which: build('biblia_bpm.db', vpl('/tmp/tr/porbrbsl/porbrbsl_vpl.txt'))
if 'nbv' in which: build('biblia_nbv.db', vpl('/tmp/tr/poronbv/poronbv_vpl.txt'))
if 'kjv' in which: build('biblia_kjv.db', vpl('/tmp/kjv/eng-kjv2006_vpl.txt'))

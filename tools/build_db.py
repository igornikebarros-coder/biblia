"""Gera app/src/main/assets/biblia.db a partir do texto VPL da Bíblia Livre (eBible.org, porbr2018, CC BY 3.0 BR)."""
import sqlite3, unicodedata, re, os, sys
SRC = sys.argv[1] if len(sys.argv) > 1 else '/tmp/bl/porbr2018_vpl.txt'
OUT = os.path.join(os.path.dirname(__file__), '..', 'app', 'src', 'main', 'assets', 'biblia.db')
CODES = "GEN EXO LEV NUM DEU JOS JDG RUT 1SA 2SA 1KI 2KI 1CH 2CH EZR NEH EST JOB PSA PRO ECC SOL ISA JER LAM EZE DAN HOS JOE AMO OBA JON MIC NAH HAB ZEP HAG ZEC MAL MAT MAR LUK JOH ACT ROM 1CO 2CO GAL EPH PHI COL 1TH 2TH 1TI 2TI TIT PHM HEB JAM 1PE 2PE 1JO 2JO 3JO JUD REV".split()
def plain(s):
    s = unicodedata.normalize('NFD', s.lower())
    return ''.join(c for c in s if unicodedata.category(c) != 'Mn')
if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT)
db.execute("CREATE TABLE verses (id INTEGER NOT NULL, book INTEGER NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, text TEXT NOT NULL, plain TEXT NOT NULL, PRIMARY KEY(id))")
rows = []
for line in open(SRC, encoding='utf-8'):
    m = re.match(r'^(\S+) (\d+):(\d+) (.*)$', line.rstrip('\n'))
    if not m: continue
    code, c, v, t = m.groups()
    b = CODES.index(code) + 1; c = int(c); v = int(v)
    t = re.sub(r'\s+\]', ']', t).strip()
    rows.append((b * 1000000 + c * 1000 + v, b, c, v, t, plain(t)))
db.executemany("INSERT INTO verses VALUES (?,?,?,?,?,?)", rows)
db.execute("CREATE INDEX idx_bc ON verses(book, chapter)")
db.execute("PRAGMA user_version = 1")
db.commit(); db.execute("VACUUM"); db.close()
print(len(rows), 'versículos', os.path.getsize(OUT) // 1024, 'KB')
# Capítulos por livro (para conferir Books.kt)
db = sqlite3.connect(OUT)
print(','.join(str(r[0]) for r in db.execute("SELECT MAX(chapter) FROM verses GROUP BY book ORDER BY book")))

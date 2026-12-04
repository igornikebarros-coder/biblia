# Bíblia Estudo

App Android (Kotlin + Jetpack Compose + Material 3) para ler e estudar a Bíblia em português.

- **Bíblia completa offline**: 66 livros, 1.189 capítulos, em várias traduções embutidas no APK (SQLite).
- **Leitura**: livros por AT/NT, grade de capítulos, leitor com tamanho de letra, continuar de onde parou, capítulo anterior/próximo.
- **Busca** em toda a Bíblia (ignora acentos), com filtro AT/NT.
- **Favoritos, destaques (5 cores) e notas** por versículo; tela de anotações.
- **Estudo**: introdução de cada um dos 66 livros (autor, data, tema, resumo, versículo-chave) e 52 perfis de personagens (quem foi, onde aparece, versículos-chave).
- **IA (Firebase AI Logic / Gemini)**: “Entender o capítulo”, “Explicar” versículos selecionados, estudo aprofundado de personagens e o **Assistente** (chat). Explicações ficam em cache no aparelho.
- **Login com Google** (Firebase Auth + Credential Manager) com sincronização de favoritos/destaques/notas no Firestore (`users/{uid}/biblia/{versiculo}`). A leitura funciona sem login.
- Temas **Sistema, Claro, Sépia (modo noturno de leitura), Escuro e AMOLED** + cores de destaque (Clássico, Azul, Dourado, Vinho, Verde, Roxo, Teal, Rosa, Material You).
- **5 traduções** (Bíblia Livre, Almeida 1911, Bíblia Portuguesa Mundial, Nova Bíblia Viva Biblica Open, King James Version 1769 em inglês). Com a KJV selecionada, os nomes dos livros aparecem em inglês. **Fontes de leitura** (Literata, Lora, Merriweather, Lexend, Atkinson) e espaçamento entre linhas.
- Deslizar entre abas e entre capítulos, animações com mola.
- **Versículo do dia**: notificação diária (WorkManager) e widgets 2x2, 4x2, 4x4 + 6 widgets para a tela de bloqueio do One UI 7+ (só 1x1 e 2x1 existem no teclado): Versículo completo 2x1 (o TextView reduz a letra até 7sp, alinha à esquerda com linhas balanceadas (sem justificar, que abria buracos); só se ainda não couber é que alterna páginas). Folga simétrica (14dp nas laterais), Referência 1x1, Progresso do plano 1x1, Sequência 1x1, Plano de hoje 2x1 e Pedido de oração 2x1; em Ajustes dá para escolher o versículo: automático, do dia ou fixo.
- **Planos de leitura**: Bíblia em 1 ano, NT em 90 dias, Salmos e Provérbios — progresso, sequência de dias e lembrete opcional.
- **Áudio**: leitura do capítulo com TextToSpeech do Android (voz pt-BR ou inglês conforme a tradução), play/pause, velocidade, destaque do versículo e temporizador para dormir.
- **Comparar traduções** de um versículo e **imagem para compartilhar** (fundos, 1:1 ou 9:16).
- **Quiz bíblico** (~159 perguntas com referências verificadas), **mapas e linha do tempo** offline, **dicionário** (glossário + IA), **devocional do dia** (IA, em cache) e **diário de oração** (com sincronização no Firestore quando há login).

### Traduções e licenças
| Tradução | Licença | Fonte |
|---|---|---|
| Bíblia Livre | CC BY 3.0 BR — © 2018 Diego Santos, Mario Sérgio e Marco Teles | eBible.org porbr2018 |
| Almeida 1911 | Domínio público (módulo digital GPL) | CrossWire PorAlmeida1911 |
| Bíblia Portuguesa Mundial | Domínio público | eBible.org porbrbsl |
| Biblica® Open Nova Bíblia Viva™ | CC BY-SA 4.0 — © 2007, 2010 Biblica, Inc. | eBible.org poronbv |
| King James Version (1769) | Domínio público fora do Reino Unido. Texto padronizado de 1769, via CrossWire / eBible.org (eng-kjv2006). No Reino Unido a impressão é restrita por *royal letters patent*; isso não vale fora do Reino Unido. | eBible.org eng-kjv2006 |

| | | | |
|---|---|---|---|
| ![](docs/1_biblia_livros.png) | ![](docs/2_leitor_joao3.png) | ![](docs/3_entender_capitulo_amoled.png) | ![](docs/4_personagem_davi.png) |
| ![](docs/6_ajustes_cores_fontes_traducoes.png) | ![](docs/7_widgets.png) | ![](docs/5_icone.png) | |

(As imagens acima são mockups das telas.)

## Texto bíblico e licença

**Bíblia Livre** — Copyright © 2018 Diego Santos, Mario Sérgio e Marco Teles, <https://sites.google.com/site/biblialivre/>.
Licença [Creative Commons Atribuição 3.0 Brasil (CC BY 3.0 BR)](https://creativecommons.org/licenses/by/3.0/br/).
Arquivo obtido em [eBible.org (porbr2018)](https://ebible.org/porbr2018/) e convertido com `tools/build_db.py` sem alterar o conteúdo.

Não incluímos uma “King James” em português (como a King James Fiel 1611 da BV Books ou a KJA): esses textos são protegidos por direitos autorais e não podem ser redistribuídos aqui.

O código do app está sob licença MIT (`LICENSE`). Introduções dos livros, perfis de personagens, planos, quiz, glossário, lugares e linha do tempo (`app/src/main/assets/*.json`) foram escritos para este projeto.

## Compilar

```
python3 tools/build_db.py /caminho/porbr2018_vpl.txt   # só se quiser regenerar o banco
./gradlew assembleRelease
```

A assinatura usa `signing.properties` (não versionado) com `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
Firebase: projeto `glassmark-ee5d4` (o mesmo do app Link), app Android `com.igor.biblia`.

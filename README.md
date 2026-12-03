# Bíblia Estudo

App Android (Kotlin + Jetpack Compose + Material 3) para ler e estudar a Bíblia em português.

- **Bíblia completa offline**: 66 livros, 1.189 capítulos, 31.101 versículos (Bíblia Livre) embutidos no APK em SQLite.
- **Leitura**: livros por AT/NT, grade de capítulos, leitor com tamanho de letra, continuar de onde parou, capítulo anterior/próximo.
- **Busca** em toda a Bíblia (ignora acentos), com filtro AT/NT.
- **Favoritos, destaques (5 cores) e notas** por versículo; tela de anotações.
- **Estudo**: introdução de cada um dos 66 livros (autor, data, tema, resumo, versículo-chave) e 52 perfis de personagens (quem foi, onde aparece, versículos-chave).
- **IA (Firebase AI Logic / Gemini)**: “Entender o capítulo”, “Explicar” versículos selecionados, estudo aprofundado de personagens e o **Assistente** (chat). Explicações ficam em cache no aparelho.
- **Login com Google** (Firebase Auth + Credential Manager) com sincronização de favoritos/destaques/notas no Firestore (`users/{uid}/biblia/{versiculo}`). A leitura funciona sem login.
- Temas **Sistema, Claro, Escuro e AMOLED**.

| | | | |
|---|---|---|---|
| ![](docs/1_biblia_livros.png) | ![](docs/2_leitor_joao3.png) | ![](docs/3_entender_capitulo_amoled.png) | ![](docs/4_personagem_davi.png) |

(As imagens acima são mockups das telas.)

## Texto bíblico e licença

**Bíblia Livre** — Copyright © 2018 Diego Santos, Mario Sérgio e Marco Teles, <https://sites.google.com/site/biblialivre/>.
Licença [Creative Commons Atribuição 3.0 Brasil (CC BY 3.0 BR)](https://creativecommons.org/licenses/by/3.0/br/).
Arquivo obtido em [eBible.org (porbr2018)](https://ebible.org/porbr2018/) e convertido com `tools/build_db.py` sem alterar o conteúdo.

O código do app está sob licença MIT (`LICENSE`). Introduções dos livros e perfis de personagens (`app/src/main/assets/*.json`) foram escritos para este projeto.

## Compilar

```
python3 tools/build_db.py /caminho/porbr2018_vpl.txt   # só se quiser regenerar o banco
./gradlew assembleRelease
```

A assinatura usa `signing.properties` (não versionado) com `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
Firebase: projeto `glassmark-ee5d4` (o mesmo do app Link), app Android `com.igor.biblia`.

# Meus Arquivos

Gerenciador de arquivos Android **offline**, inspirado no visual do Samsung My Files / One UI.

- Pacote: `com.mod.meusarquivos`
- Versão: **3.5** (`versionCode 8`)
- Android mínimo: 8.0 (API 26) · alvo: API 34
- Código-fonte: [`app/`](app/)

## Download

APK assinado (debug key) na aba **Releases**:
<https://github.com/djlamarck/MeusArquivos_Hibrido/releases/tag/v3.5>

## Recursos

- Navegação por pastas, categorias, busca, recentes e tema claro/escuro One UI.
- Visualizador de imagens, texto, áudio, vídeo e APK.
- PDF/EPUB/FB2/XPS/CBZ com MuPDF: rolagem contínua, zoom global por pinça, busca com marcação das ocorrências e navegação entre resultados.
- Documentos Office (DOCX, XLSX, PPTX, ODT, ODS, ODP, RTF) paginados verticalmente.
- Edição de DOCX (texto dos parágrafos) e arquivos de texto/Markdown/CSV/HTML dentro do app.
- Players de áudio e vídeo com troca de faixa (botões no áudio e swipe no vídeo).

## Estrutura

```
app/
  AndroidManifest.xml
  src/com/mod/meusarquivos/   # código Java
  res/                        # recursos e ícones
  libs/mupdf-fitz.jar         # MuPDF
  jni/arm64-v8a/              # biblioteca nativa do MuPDF
  build.sh                    # build sem Gradle
```

## Build

Requisitos: Android SDK (platform 34 e build-tools), JDK 17+, Python 3 e MuPDF já presente em `libs/` e `jni/`.

```bash
cd app
./build.sh
```

O APK sem assinatura/alinhado é gerado em `app/build/MeusArquivos-aligned.apk`. Para assinar:

```bash
KEYSTORE=/caminho/debug.keystore KS_PASS=android \
KEY_ALIAS=androiddebugkey KEY_PASS=android ./build.sh
```

## Avisos

- Projeto pessoal, sem vínculo com a Samsung, Apple ou Google.
- O MuPDF é licenciado sob **AGPL**. Este projeto é para uso pessoal; bibliotecas de terceiros mantêm suas próprias licenças.
- O APK é assinado com chave de debug, não é distribuído pela Play Store.

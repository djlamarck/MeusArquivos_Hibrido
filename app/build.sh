#!/usr/bin/env bash
set -euo pipefail

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
BUILD_TOOLS="${BUILD_TOOLS:-$SDK/build-tools/36.0.0}"
PLATFORM="${PLATFORM:-$SDK/platforms/android-34/android.jar}"
JAVA_HOME="${JAVA_HOME:-/opt/jdk25}"
AAPT2="${AAPT2:-aapt2}"
ZIPALIGN="${ZIPALIGN:-zipalign}"
OUT_DIR="${OUT_DIR:-build}"

if [ ! -f "$PLATFORM" ]; then
  echo "android.jar não encontrado em $PLATFORM" >&2
  exit 1
fi

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/gen" "$OUT_DIR/classes" "$OUT_DIR/dex"

echo "[1/6] Recursos"
"$AAPT2" compile --dir res -o "$OUT_DIR/res.zip"
"$AAPT2" link -o "$OUT_DIR/resources.apk" -I "$PLATFORM" \
  --manifest AndroidManifest.xml "$OUT_DIR/res.zip" --java "$OUT_DIR/gen"

echo "[2/6] Java"
"$JAVA_HOME/bin/javac" -source 8 -target 8 -Xlint:-options \
  -bootclasspath "$PLATFORM" -classpath libs/mupdf-fitz.jar \
  -d "$OUT_DIR/classes" $(find src "$OUT_DIR/gen" -name '*.java')

echo "[3/6] DEX"
"$JAVA_HOME/bin/jar" cf "$OUT_DIR/classes.jar" -C "$OUT_DIR/classes" .
java -cp "$BUILD_TOOLS/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 \
  --lib "$PLATFORM" --output "$OUT_DIR/dex" \
  "$OUT_DIR/classes.jar" libs/mupdf-fitz.jar

echo "[4/6] Empacotando"
python3 - "$OUT_DIR" <<'PY'
import os, sys, zipfile
outdir = sys.argv[1]
src = zipfile.ZipFile(os.path.join(outdir, 'resources.apk'))
out = zipfile.ZipFile(os.path.join(outdir, 'unsigned.apk'), 'w')
for item in src.infolist():
    data = src.read(item.filename)
    zi = zipfile.ZipInfo(item.filename, date_time=item.date_time)
    zi.compress_type = item.compress_type
    zi.external_attr = item.external_attr
    out.writestr(zi, data)
with open(os.path.join(outdir, 'dex', 'classes.dex'), 'rb') as f:
    dex = f.read()
zi = zipfile.ZipInfo('classes.dex', date_time=(2026, 1, 1, 0, 0, 0))
zi.compress_type = zipfile.ZIP_DEFLATED
out.writestr(zi, dex)
with open(os.path.join('jni', 'arm64-v8a', 'libmupdf_java.so'), 'rb') as f:
    so = f.read()
zi = zipfile.ZipInfo('lib/arm64-v8a/libmupdf_java.so', date_time=(2026, 1, 1, 0, 0, 0))
zi.compress_type = zipfile.ZIP_STORED
out.writestr(zi, so)
out.close()
print('  unsigned.apk criado')
PY

echo "[5/6] Alinhando"
"$ZIPALIGN" -p -f 4 "$OUT_DIR/unsigned.apk" "$OUT_DIR/MeusArquivos-aligned.apk"

echo "[6/6] Assinatura"
if [ -n "${KEYSTORE:-}" ]; then
  : "${KS_PASS:?Defina KS_PASS}"
  : "${KEY_ALIAS:?Defina KEY_ALIAS}"
  : "${KEY_PASS:?Defina KEY_PASS}"
  java -jar "$BUILD_TOOLS/lib/apksigner.jar" sign \
    --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KEY_PASS" \
    --ks-key-alias "$KEY_ALIAS" --v1-signing-enabled true \
    --v2-signing-enabled true --v3-signing-enabled true \
    --out "$OUT_DIR/MeusArquivos-signed.apk" "$OUT_DIR/MeusArquivos-aligned.apk"
  "$ZIPALIGN" -c -p 4 "$OUT_DIR/MeusArquivos-signed.apk"
  echo "APK assinado: $OUT_DIR/MeusArquivos-signed.apk"
else
  echo "APK alinhado (sem assinatura): $OUT_DIR/MeusArquivos-aligned.apk"
fi

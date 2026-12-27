#!/usr/bin/env bash
set -euo pipefail

# Offline deterministic APK builder using official Android SDK tools
# (aapt2 + javac + d8 + zipalign + apksigner) — zero Maven downloads needed!

SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="${SDK}/build-tools/35.0.0"
PLATFORM="${SDK}/platforms/android-35/android.jar"
OUT_DIR="build/apk-out"
KEYSTORE="${HOME}/.android/debug.keystore"

echo "==> Using SDK: ${SDK}"
rm -rf "${OUT_DIR}"
mkdir -p "${OUT_DIR}/compiled_res" "${OUT_DIR}/gen" "${OUT_DIR}/classes" "${OUT_DIR}/dex"

# 1. Compile XML resources with aapt2
echo "==> Compiling resources (aapt2 compile)..."
"${BUILD_TOOLS}/aapt2" compile --dir app/src/main/res -o "${OUT_DIR}/compiled_res.zip"

# 2. Link resources & generate R.java + base APK
echo "==> Linking resources (aapt2 link)..."
"${BUILD_TOOLS}/aapt2" link \
  -I "${PLATFORM}" \
  -A app/src/main/assets \
  --manifest app/src/main/AndroidManifest.xml \
  --java "${OUT_DIR}/gen" \
  --min-sdk-version 24 \
  --target-sdk-version 35 \
  --version-code 13 \
  --version-name "2.2.3" \
  -o "${OUT_DIR}/unaligned.apk" \
  "${OUT_DIR}/compiled_res.zip" \
  --auto-add-overlay

# 3. Compile Java sources (including generated R.java)
echo "==> Compiling Java sources (javac)..."
find app/src/main/java "${OUT_DIR}/gen" -name "*.java" > "${OUT_DIR}/sources.txt"
javac -source 11 -target 11 -encoding UTF-8 \
  -classpath "${PLATFORM}" \
  -d "${OUT_DIR}/classes" \
  @"${OUT_DIR}/sources.txt"

# 4. Dex bytecode with d8
echo "==> Converting bytecode to DEX (d8)..."
find "${OUT_DIR}/classes" -name "*.class" > "${OUT_DIR}/classes.txt"
"${BUILD_TOOLS}/d8" \
  --release \
  --min-api 24 \
  --lib "${PLATFORM}" \
  --output "${OUT_DIR}/dex" \
  $(cat "${OUT_DIR}/classes.txt")

# 5. Add classes.dex to APK
echo "==> Packaging classes.dex..."
python3 -c "
import zipfile
with zipfile.ZipFile('${OUT_DIR}/unaligned.apk', 'a', compression=zipfile.ZIP_DEFLATED) as z:
    z.write('${OUT_DIR}/dex/classes.dex', 'classes.dex')
"

# 6. Align APK on 4-byte boundary
echo "==> Aligning APK (zipalign)..."
"${BUILD_TOOLS}/zipalign" -f -p 4 "${OUT_DIR}/unaligned.apk" "${OUT_DIR}/aligned.apk"

# 7. Ensure debug signing keystore exists
if [ ! -f "${KEYSTORE}" ]; then
  mkdir -p "$(dirname "${KEYSTORE}")"
  keytool -genkeypair -v \
    -keystore "${KEYSTORE}" \
    -storepass android \
    -alias androiddebugkey \
    -keypass android \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi

# 8. Sign APK (v1 + v2 + v3) & verify
FINAL_APK="TypewriterKeyboard-v2.2.3.apk"
echo "==> Signing APK (${FINAL_APK})..."
"${BUILD_TOOLS}/apksigner" sign \
  --ks "${KEYSTORE}" \
  --ks-pass pass:android \
  --key-pass pass:android \
  --ks-key-alias androiddebugkey \
  --out "${FINAL_APK}" \
  "${OUT_DIR}/aligned.apk"

echo "==> Verifying signature..."
"${BUILD_TOOLS}/apksigner" verify --print-certs "${FINAL_APK}"

ls -lh "${FINAL_APK}"
echo "==> SUCCESS: ${FINAL_APK}"

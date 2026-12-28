#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:?defina ANDROID_HOME}"; SDK="${SDK//\\//}"
BT="$SDK/build-tools/${BUILD_TOOLS:-36.0.0}"; AJ="$SDK/platforms/${PLATFORM:-android-36}/android.jar"
KL="${KOTLIN_LIB:?defina KOTLIN_LIB com a pasta lib do Kotlin ou do Gradle}"
KEY="${KEYSTORE:-chave.jks}"; PASS="${KEYPASS:?defina KEYPASS}"
S=":"; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) S=";";; esac
STD=$(ls "$KL"/kotlin-stdlib*.jar | grep -vE "jdk|sources|js|wasm" | head -1)
CP=$(ls "$KL"/kotlin-*.jar "$KL"/trove4j*.jar "$KL"/annotations-*.jar 2>/dev/null | tr '\n' "$S")
rm -rf build && mkdir -p build/stubs build/classes build/dex
javac -nowarn -encoding UTF-8 --release 11 -d build/stubs $(find stubs -name '*.java')
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$AJ" --manifest AndroidManifest.xml -A assets build/res.zip
java -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -no-jdk -jvm-target 11 \
  -cp "$AJ${S}build/stubs${S}$STD" -d build/classes src
jar cf build/classes.jar -C build/classes .
jar cf build/stubs.jar -C build/stubs .
java -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 33 --lib "$AJ" --lib build/stubs.jar \
  --pg-conf rules.pro --output build/dex build/classes.jar "$STD"
(cd build/dex && jar uf ../base.apk classes.dex)
"$BT/zipalign" -f -p 4 build/base.apk build/aligned.apk
[ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass "$PASS" -alias painel -keyalg RSA -keysize 2048 \
  -validity 10000 -dname "CN=Liquid Panel" 2>/dev/null
java -jar "$BT/lib/apksigner.jar" sign --ks "$KEY" --ks-pass "pass:$PASS" --out LiquidPanel.apk build/aligned.apk
java -jar "$BT/lib/apksigner.jar" verify LiquidPanel.apk
rm -f LiquidPanel.apk.idsig
ls -l LiquidPanel.apk

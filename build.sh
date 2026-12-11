#!/usr/bin/env bash
# 不用 Gradle，直接拿安卓 SDK 自带工具打包：aapt2 → javac → d8 → zipalign → apksigner。
# 在 GitHub Actions 和本机 macOS SDK（自动探测 build-tools）上都能跑。签名密钥从环境变量 KS_B64 / KS_PASS 读；没有就用临时调试密钥。
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
[ -n "$SDK" ] || { echo "找不到安卓 SDK（ANDROID_HOME）" >&2; exit 1; }
BT=""
if [ -x "$SDK/build-tools/34.0.0/aapt2" ]; then
  BT="$SDK/build-tools/34.0.0"
else
  for d in $(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V -r); do
    if [ -x "$d/aapt2" ]; then BT="$d"; break; fi
  done
fi
JAR="$SDK/platforms/android-34/android.jar"
[ -n "$BT" ] && [ -x "$BT/aapt2" ] && [ -f "$JAR" ] || { echo "缺 build-tools 或 android-34 平台" >&2; exit 1; }

VERSION="$(tr -d '[:space:]' < VERSION)"
IFS=. read -r MA MI PA <<< "$VERSION"
CODE=$((MA * 10000 + MI * 100 + PA))
PKG=com.tsibec.kacha

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

# 版本号给设置页底部显示
mkdir -p "$OUT/gen/com/tsibec/kacha"
cat > "$OUT/gen/com/tsibec/kacha/BuildConfigLite.java" <<EOF
package $PKG;
final class BuildConfigLite { static final String VERSION = "$VERSION"; }
EOF

"$BT/aapt2" compile --dir app/res -o "$OUT/res.zip"
ASSETS=()
[ -d app/assets ] && ASSETS=(-A app/assets)
"$BT/aapt2" link -o "$OUT/base.apk" -I "$JAR" \
  --manifest app/AndroidManifest.xml ${ASSETS[@]+"${ASSETS[@]}"} \
  --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$CODE" --version-name "$VERSION" \
  "$OUT/res.zip"

# 用 --release 8 拿 Java 8 标准库（里面有 lambda 要用的 LambdaMetafactory），安卓的类从 android.jar 来；d8 负责把 lambda 转成安卓能跑的样子
javac -encoding UTF-8 --release 8 -Xlint:-options -nowarn \
  -classpath "$JAR" \
  -d "$OUT/classes" $(find app/src "$OUT/gen" -name '*.java')

"$BT/d8" --release --min-api 26 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

if [ -n "${KS_B64:-}" ]; then
  echo "$KS_B64" | base64 -d > "$OUT/release.p12"
  KS="$OUT/release.p12"; KS_TYPE=PKCS12; ALIAS=kacha
else
  echo "没有正式签名密钥，用临时调试密钥（装到手机上以后不能覆盖升级）" >&2
  KS="$OUT/debug.jks"; KS_TYPE=JKS; ALIAS=debug; export KS_PASS=android
  keytool -genkeypair -keystore "$KS" -storetype JKS -storepass android -keypass android \
    -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=debug" >/dev/null
fi
"$BT/apksigner" sign --ks "$KS" --ks-type "$KS_TYPE" --ks-pass env:KS_PASS --ks-key-alias "$ALIAS" \
  --out "$OUT/kacha-$VERSION.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$OUT/kacha-$VERSION.apk"
rm -f "$OUT/release.p12"
echo "打包完成：$OUT/kacha-$VERSION.apk"

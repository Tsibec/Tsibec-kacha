#!/usr/bin/env bash
# 本机快速检查：隐私日志静态检查 + javac 编译检查 + 纯 Java 单元测试。
# 需要 JDK 17 与 Android SDK 的 android-34 平台；用占位 R/BuildConfigLite 做秒级校验。
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 17)}"
JAR="$HOME/Library/Android/sdk/platforms/android-34/android.jar"

# 1. 隐私日志静态检查：只允许 KACHA_POS / KACHA_CLIP，禁止打印正文/草稿/剪贴板内容
while IFS= read -r line; do
  if ! printf '%s' "$line" | grep -qE 'KACHA_POS|KACHA_CLIP'; then
    echo "隐私检查失败：未知日志标签 -> $line" >&2
    exit 1
  fi
  if printf '%s' "$line" | grep -qE 'body|draft|getText\('; then
    echo "隐私检查失败：日志疑似包含用户输入 -> $line" >&2
    exit 1
  fi
done < <(grep -rnE 'Log\.(v|d|i|w|e|wtf)\(' app/src || true)

# 2. 编译检查 + 纯 Java 单元测试
OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT
G="$OUT/gen/com/tsibec/kacha"
mkdir -p "$G" "$OUT/classes"
cat > "$G/BuildConfigLite.java" <<'EOF'
package com.tsibec.kacha;
final class BuildConfigLite { static final String VERSION = "check"; }
EOF
{
  echo "package com.tsibec.kacha;"
  echo "public final class R {"
  for t in drawable mipmap style; do
    echo "  public static final class $t {"
    for f in app/res/$t*/*; do
      [ -e "$f" ] || continue
      n=$(basename "$f"); echo "    public static final int ${n%%.*} = 0;"
    done
    echo "  }"
  done
  echo "}"
} > "$G/R.java"
"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 8 -Xlint:-options -nowarn -Xmaxerrs 200 \
  -classpath "$JAR" -d "$OUT/classes" $(find app/src "$OUT/gen" -name '*.java') tools/UnitTest.java
"$JAVA_HOME/bin/java" -cp "$OUT/classes:$JAR" com.tsibec.kacha.UnitTest
echo "编译、隐私检查与单元测试全部通过"

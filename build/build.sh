#!/bin/bash
# 轻读 LightRead —— 手工打包脚本（aapt2 → javac → d8 → zipalign → apksigner）
# 用法：SDK=<Android SDK 路径> bash build/build.sh
set -e

APP=app
SRC=src
OUT=out
BT=${BT:-$SDK/build-tools/34.0.0}
PLAT=${PLAT:-$SDK/platforms/android-34/android.jar}
VERSION_NAME=${VERSION_NAME:-1.1}
VERSION_CODE=${VERSION_CODE:-2}
# 版本号写进清单：aapt2 以清单为准，只靠 --version-* 不生效
sed -i -E 's/android:versionCode="[0-9]+"/android:versionCode="'"$VERSION_CODE"'"/' "$APP/AndroidManifest.xml"
sed -i -E 's/android:versionName="[^"]*"/android:versionName="'"$VERSION_NAME"'"/' "$APP/AndroidManifest.xml"
[[ -x "$BT/aapt2" ]] || BT=$SDK/build-tools/34.0.0

rm -rf "$OUT"
mkdir -p "$OUT/res" "$OUT/classes" "$OUT/dex" "$OUT/gen"

echo "[1/6] aapt2 compile 资源"
"$BT/aapt2" compile --dir "$APP/res" -o "$OUT/res/resources.zip"

echo "[2/6] aapt2 link 生成 base.apk + R.java"
"$BT/aapt2" link -o "$OUT/base.apk" \
  -I "$PLAT" \
  --manifest "$APP/AndroidManifest.xml" \
  -R "$OUT/res/resources.zip" \
  --java "$OUT/gen" \
  --min-sdk-version 24 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --auto-add-overlay

echo "[3/6] javac 编译 Java"
find "$SRC" "$OUT/gen" -name "*.java" > "$OUT/sources.txt"
javac -nowarn -encoding UTF-8 -source 8 -target 8 \
  -bootclasspath "$PLAT" -d "$OUT/classes" @"$OUT/sources.txt"

echo "[4/6] d8 转 dex"
find "$OUT/classes" -name "*.class" > "$OUT/classes.txt"
# d8 是 Java 程序：优先用 build-tools 自带的 d8 脚本，否则直接跑 d8.jar（跨架构都能用）
if [[ -x "$BT/d8" ]]; then
  "$BT/d8" --min-api 24 --lib "$PLAT" --output "$OUT/dex" @"$OUT/classes.txt"
else
  D8_JAR=${D8_JAR:-$SDK/build-tools/34.0.0/lib/d8.jar}
  java -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 24 --lib "$PLAT" --output "$OUT/dex" @"$OUT/classes.txt"
fi

echo "[5/6] 打包 + 对齐"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
python3 build/pack.py "$OUT/unsigned.apk" "$OUT/dex/classes.dex" "$OUT/withdex.apk" || {
  # 没有 python 时退回 zip 命令行
  cp "$OUT/unsigned.apk" "$OUT/withdex.apk"
  (cd "$OUT/dex" && zip -q -X "$OLDPWD/$OUT/withdex.apk" classes.dex 2>/dev/null || true)
}
"$BT/zipalign" -f -p 4 "$OUT/withdex.apk" "$OUT/aligned.apk"

echo "[6/6] 签名"
SIGNER="$BT/apksigner"
if [[ -x "$SIGNER" ]]; then
  "$SIGNER" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey --out "pluggread-$VERSION_NAME.apk" "$OUT/aligned.apk"
  "$SIGNER" verify "pluggread-$VERSION_NAME.apk"
else
  APKSIGNER_JAR=${APKSIGNER_JAR:-$SDK/build-tools/34.0.0/lib/apksigner.jar}
  java -jar "$APKSIGNER_JAR" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey --out "pluggread-$VERSION_NAME.apk" "$OUT/aligned.apk"
  java -jar "$APKSIGNER_JAR" verify "pluggread-$VERSION_NAME.apk"
fi

ls -la "pluggread-$VERSION_NAME.apk"
echo "BUILD OK"

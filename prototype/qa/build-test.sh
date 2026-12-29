#!/data/data/com.termux/files/usr/bin/sh
set -eu
cd "$(dirname "$0")/.."
t=build/testapp
mkdir -p "$t"
cp -r assets res "$t/"
cp qa/verify.js "$t/assets/"
cp qa/Check.java "$t/"
sed 's/local.pixelagent.codexpreview/local.pixelagent.codexpreviewtest/g;s/Pixel Codex 预览/交互临时测试/;s|<application |<instrumentation android:name=".Check" android:targetPackage="local.pixelagent.codexpreviewtest"/><application |' AndroidManifest.xml > "$t/AndroidManifest.xml"
sed 's/local.pixelagent.codexpreview/local.pixelagent.codexpreviewtest/g' Preview.java > "$t/Preview.java"
sed 's/Preview.java/Preview.java Check.java/;s|codexpreview/|codexpreviewtest/|;s|^keys=.*|keys="$PWD/build"|' build.sh > "$t/build.sh"
sh "$t/build.sh"

#!/data/data/com.termux/files/usr/bin/sh
set -eu
cd "$(dirname "$0")"
umask 077
tools="${ANDROID_TOOLS:-$HOME/pixel-agent/photo-link/build}"
d="${ANDROID_DEPS:-$tools/deps$PREFIX}"
export LD_LIBRARY_PATH="$d/lib:$PREFIX/lib"
mkdir -p build/classes
javac -encoding UTF-8 --release 11 -cp "$tools/android.jar" -d build/classes ./*.java
java -cp "${D8_JAR:-$HOME/pixel-agent/android-bridge/rename/r8.jar}" com.android.tools.r8.D8 --lib "$tools/android.jar" --min-api 33 --output build build/classes/local/pixelagent/codex/*.class
"$d/bin/aapt" package -f -M AndroidManifest.xml -S res -A assets -I "$tools/android.jar" -F build/base.apk
(cd build && "$d/bin/aapt" add base.apk classes.dex)
"$d/bin/zipalign" -f 4 build/base.apk build/aligned.apk
keys="${PIXEL_SIGNING_DIR:-$HOME/.local/share/pixel-codex-signing}"
mkdir -p "$keys"
if [ ! -f "$keys/key.p12" ]; then
  python -c 'import secrets;print(secrets.token_hex(24))' > "$keys/password"
  keytool -genkeypair -alias pixelcodex -keystore "$keys/key.p12" -storepass:file "$keys/password" -keyalg RSA -keysize 3072 -validity 10000 -dname CN=PixelCodex
fi
java -jar "$d/share/java/apksigner.jar" sign --ks "$keys/key.p12" --ks-pass file:"$keys/password" --out build/PixelCodex.apk build/aligned.apk
java -jar "$d/share/java/apksigner.jar" verify --verbose build/PixelCodex.apk

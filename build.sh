#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd -- "$(dirname -- "$0")" && pwd)"
sdk_dir="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -z "$sdk_dir" ]]; then
    echo "Set ANDROID_SDK_ROOT to your Android SDK." >&2
    exit 1
fi
tools_dir="$sdk_dir/build-tools/35.0.0"
android_jar="$sdk_dir/platforms/android-35/android.jar"
boot_classpath="$android_jar:$tools_dir/core-lambda-stubs.jar"
work_dir="$project_dir/build"
app_dir="$project_dir/app/src/main"
version=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$app_dir/AndroidManifest.xml")
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || exit 1
apk_path="${1:-$work_dir/Memos-Android-v$version.apk}"
rm -rf -- "$work_dir/generated" "$work_dir/classes" "$work_dir/dex"
rm -f -- "$work_dir/resources.zip" "$work_dir/unsigned.apk" "$work_dir/aligned.apk"

if [[ ! -x "$tools_dir/aapt2" || ! -f "$android_jar" ]]; then
    echo "Install Android SDK Platform 35 and Build-Tools 35.0.0." >&2
    exit 1
fi
mkdir -p "$work_dir/generated" "$work_dir/classes" "$work_dir/dex" "$(dirname -- "$apk_path")"

"$tools_dir/aapt2" compile --dir "$app_dir/res" -o "$work_dir/resources.zip"
"$tools_dir/aapt2" link -I "$android_jar" --manifest "$app_dir/AndroidManifest.xml" \
    -A "$app_dir/assets" --java "$work_dir/generated" -o "$work_dir/unsigned.apk" "$work_dir/resources.zip"

mapfile -d '' -t sources < <(find "$app_dir/java" "$work_dir/generated" -name '*.java' -print0)
if [[ -n "${MEMOS_ECJ_JAR:-}" ]]; then
    java -jar "$MEMOS_ECJ_JAR" -1.8 -nowarn -encoding UTF-8 -bootclasspath "$boot_classpath" \
        -d "$work_dir/classes" "${sources[@]}"
else
    "${JAVA_HOME:+$JAVA_HOME/bin/}javac" -source 8 -target 8 -encoding UTF-8 -bootclasspath "$boot_classpath" \
        -d "$work_dir/classes" "${sources[@]}"
fi
mapfile -d '' -t classes < <(find "$work_dir/classes" -name '*.class' -print0)
"$tools_dir/d8" --lib "$android_jar" --min-api 26 --output "$work_dir/dex" "${classes[@]}"
zip -q -j "$work_dir/unsigned.apk" "$work_dir/dex/classes.dex"
"$tools_dir/zipalign" -f 4 "$work_dir/unsigned.apk" "$work_dir/aligned.apk"

if [[ -z "${MEMOS_KEYSTORE:-}" ]]; then
    signing_dir="$project_dir/.signing"
    mkdir -p -m 700 "$signing_dir"
    MEMOS_KEYSTORE="$signing_dir/memos.p12"
    if [[ ! -f "$signing_dir/password" ]]; then
        ( umask 077; python3 -c 'import secrets; print(secrets.token_urlsafe(32))' > "$signing_dir/password" )
    fi
    read -r MEMOS_SIGNING_PASSWORD < "$signing_dir/password"
    export MEMOS_SIGNING_PASSWORD
    if [[ ! -f "$MEMOS_KEYSTORE" ]]; then
        ( umask 077; keytool -genkeypair -keystore "$MEMOS_KEYSTORE" -storetype PKCS12 \
            -storepass:env MEMOS_SIGNING_PASSWORD -alias memos -keyalg RSA -keysize 3072 \
            -validity 10000 -dname 'CN=Memos Android' )
    fi
fi
: "${MEMOS_SIGNING_PASSWORD:?Set the keystore password in MEMOS_SIGNING_PASSWORD.}"
"$tools_dir/apksigner" sign --ks "$MEMOS_KEYSTORE" --ks-key-alias "${MEMOS_KEY_ALIAS:-memos}" \
    --ks-pass env:MEMOS_SIGNING_PASSWORD --v4-signing-enabled false --out "$apk_path" "$work_dir/aligned.apk"
"$tools_dir/apksigner" verify --verbose "$apk_path"

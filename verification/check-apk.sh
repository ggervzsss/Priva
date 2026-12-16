#!/usr/bin/env bash
# Static release checks. Runtime migration, authentication and network tests are separate.
set -euo pipefail
apk=${1:-app/build/outputs/apk/release/app-release-unsigned.apk}
sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Set ANDROID_HOME}}
tools="$sdk/build-tools/36.0.0"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
"$tools/aapt2" dump badging "$apk" > "$work/badging"
"$tools/aapt2" dump xmltree "$apk" --file AndroidManifest.xml > "$work/manifest"
grep -E "minSdkVersion|targetSdkVersion|uses-permission|launchable-activity" "$work/badging"
grep -qx "minSdkVersion:'33'" "$work/badging"
grep -qx "targetSdkVersion:'36'" "$work/badging"
if grep -E 'android.permission.(INTERNET|ACCESS_NETWORK_STATE|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE|MANAGE_EXTERNAL_STORAGE|POST_NOTIFICATIONS)' "$work/manifest"; then exit 1; fi
grep 'android:allowBackup.*false' "$work/manifest"
grep 'android:fullBackupContent.*false' "$work/manifest"
grep 'android:usesCleartextTraffic.*false' "$work/manifest"
pkg=$(sed -n "s/^package: name='\([^']*\)'.*/\1/p" "$work/badging")
test "$pkg" = app.priva.vault
# Fail closed when a dependency adds a permission or an unexpected component.
grep '^uses-permission' "$work/badging" | LC_ALL=C sort > "$work/actual"
printf "uses-permission: name='%s'\n" android.permission.HIDE_OVERLAY_WINDOWS android.permission.USE_BIOMETRIC \
    "$pkg.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" | LC_ALL=C sort > "$work/allowed"
diff -u "$work/allowed" "$work/actual"
grep -q "launchable-activity: name='app.priva.vault.MainActivity'" "$work/badging"
# Read the resource referenced by the final manifest, even after R8 renames the XML.
rules=$(sed -n 's/.*android:dataExtractionRules.*=@//p' "$work/manifest")
test -n "$rules"
"$tools/aapt2" dump resources "$apk" > "$work/resources"
path=$(awk -v id="$rules" '$1=="resource" && $2==id && $3=="xml/exclusions" {getline; print $3}' "$work/resources")
test -n "$path"
"$tools/aapt2" dump xmltree "$apk" --file "$path" > "$work/rules"
for transport in cloud-backup device-transfer; do
    awk -v tag="$transport" '/^    E:/ {matchTag = ($2==tag)} matchTag' "$work/rules" > "$work/section"
    test "$(grep -c 'E: exclude ' "$work/section")" = 9
    test "$(grep -Fc 'path="."' "$work/section")" = 9
    for domain in root file database sharedpref external device_root device_file device_sharedpref device_database; do
        grep -Fq "domain=\"$domain\"" "$work/section"
    done
    echo "$transport exclusions verified"
done
if grep -E 'androidx\.profileinstaller\.ProfileInstallReceiver|EmojiCompatInitializer|android:fontProviderAuthority' "$work/manifest"; then
    echo "Unexpected receiver or downloadable font provider in packaged manifest" >&2
    exit 1
fi
# Match each component and its own attributes. An exported approval activity or
# a missing/swapped system bind permission must prevent signing.
awk '
    function emit() {
        if (component != "") print component, name, exported, permission
    }
    /^      E: / { application = ($2 == "application") }
    !application { next }
    /^          E: / {
        emit()
        component = ""
        if ($2 ~ /^(activity|activity-alias|receiver|service|provider)$/) component = $2
        name = exported = permission = "-"
    }
    /^            A: / && component != "" {
        split($0, value, "=")
        split(value[2], words, " ")
        gsub(/"/, "", words[1])
        if ($2 ~ /android:name\(/) name = words[1]
        if ($2 ~ /android:permission\(/) permission = words[1]
        if ($2 ~ /android:exported\(/) exported = words[1]
    }
    END { emit() }
' "$work/manifest" | LC_ALL=C sort > "$work/components"
cat > "$work/expected-components" <<'COMPONENTS'
activity app.priva.vault.MainActivity true -
activity app.priva.vault.PasswordActivity false -
provider androidx.startup.InitializationProvider false -
service app.priva.vault.PrivaAutofill true android.permission.BIND_AUTOFILL_SERVICE
service app.priva.vault.PrivaCredentials true android.permission.BIND_CREDENTIAL_PROVIDER_SERVICE
COMPONENTS
diff -u "$work/expected-components" "$work/components"
if grep -q 'application-debuggable' "$work/badging"; then exit 1; fi
if (( $# == 3 )); then
    grep -F "versionCode='$2' versionName='$3'" "$work/badging" || {
        echo "APK does not match the expected version $3 ($2)" >&2
        exit 1
    }
else
    grep -E "^package: .*versionCode='[1-9][0-9]*' versionName='[^']+'" "$work/badging"
fi
unzip -Z1 "$apk" > "$work/entries"
for arch in arm64-v8a x86_64; do
    for lib in libargon2jni libargon2native; do
        grep -Fxq "lib/$arch/$lib.so" "$work/entries"
    done
done
"$tools/zipalign" -c -P 16 4 "$apk"
while IFS= read -r lib; do
    unzip -p "$apk" "$lib" > "$work/lib.so"
    readelf -lW "$work/lib.so" | awk '$1=="LOAD"{ print $NF }' > "$work/segments"
    test -s "$work/segments"
    while read -r align; do
        if (( align < 16384 )); then echo "Insufficient alignment in $lib"; exit 1; fi
    done < "$work/segments"
    echo "$lib verified"
done < <(unzip -Z1 "$apk" |grep -E '^lib/(arm64-v8a|x86_64)/.*so$')

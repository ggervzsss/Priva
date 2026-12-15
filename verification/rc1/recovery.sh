#!/usr/bin/env bash
# Run from the project root. Only operates on a fresh, disposable acceptance install.
set -euo pipefail
serial=${1:?Pass an Android 13 or 16 adb serial}
id=app.priva.vault.acceptance
device() { adb -s "$serial" "$@"; }
api=$(device shell getprop ro.build.version.sdk | tr -d '\r')
[[ $api == 33 || $api == 36 ]] || exit 2
[[ $(device shell am get-current-user | tr -d '\r') == 0 ]] || exit 2
packages=$(device shell pm list packages -u --user 0 "$id")
[[ -z $packages ]] || { echo "Refusing an existing QA installation" >&2; exit 2; }
installed=no
tests=no
removeQa() {
    if [[ $tests == yes ]]; then device uninstall "$id.test" >&2; fi
    if [[ $installed == yes ]]; then device uninstall "$id" >&2; fi
}
trap removeQa EXIT
device install --user 0 app/build/outputs/apk/acceptance/app-acceptance.apk >&2
installed=yes
device install --user 0 app/build/outputs/apk/androidTest/acceptance/app-acceptance-androidTest.apk >&2
tests=yes
runCase() {
    device shell am instrument -w -e class "app.priva.vault.RecoveryTest#$1" \
        -e operation "$operation" -e stage "$stage" "$id.test/androidx.test.runner.AndroidJUnitRunner"
}
assertSuccess() {
    local report
    report=$(runCase "$1")
    grep -q 'OK (1 test)' <<< "$report" || { echo "$report" >&2; return 1; }
}
echo 'api,operation,stage,result'
for operation in create merge rotate export; do
    stages=(STAGING SYNCED AUTHENTICATED COMMITTED)
    if [[ $operation == export ]]; then stages=(PENDING WRITTEN VERIFIED PUBLISHED); fi
    for stage in "${stages[@]}"; do
        device shell pm clear --user 0 "$id" | grep -q Success
        echo "Testing $operation/$stage" >&2
        report=$(runCase interrupt) || true
        marker=$(device exec-out run-as "$id" cat cache/boundary | head -1)
        [[ $marker == "$operation/$stage" ]] || { echo "$report" >&2; exit 1; }
        # No pass is possible on a crash alone. The second process must check the exact snapshot.
        assertSuccess recover
        echo "$api,$operation,$stage,pass"
    done
done
for operation in rollback publicationFailures; do
    stage=multiple
    device shell pm clear --user 0 "$id" | grep -q Success
    assertSuccess "$operation"
    echo "$api,$operation,$stage,pass"
done

#!/usr/bin/env bash
# Read aggregate counters for Priva on a disposable emulator. Run before and after
# the online launch and unlock. An empty sample alone cannot establish zero traffic.
set -euo pipefail
serial=${1:?Provide the emulator serial}
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
device() { adb -s "$serial" "$@"; }
uid=$(device shell pm list packages -U --user 0 | sed -n 's/^package:app\.priva\.vault uid:\([0-9]*\).*/\1/p')
[[ "$uid" =~ ^[0-9]+$ ]]
echo "Priva UID $uid"
device shell dumpsys connectivity | grep 'Active default network:'
device shell dumpsys netstats --poll >/dev/null
device shell dumpsys netstats detail |
    awk -v uid="$uid" '$0 ~ ("(uid=|uid: | )" uid "([^0-9]|$)") {sub(/^.*uid=/,"uid="); print}'
device shell logcat -d -s FontLog:I |
    awk '/[Ee]moji|app\.priva\.vault/ {n++} END {print "Matching font log lines",n+0}'

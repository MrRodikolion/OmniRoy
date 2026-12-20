#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
uname -m
java -version
coproc APP { exec java -Djava.awt.headless=true -jar omniroy-console.jar robot.properties; }
pid=$APP_PID
exec 3<&"${APP[0]}" 4>&"${APP[1]}"
expect() {
    local line
    if ! IFS= read -r -t 10 line <&3; then
        echo "FAIL: missing $1" >&2
        exit 1
    fi
    line=${line%$'\r'}
    echo "$line"
    if [[ "$line" != "$1" ]]; then
        echo "FAIL: expected $1" >&2
        exit 1
    fi
}
expect 'READY console-only'
printf 'drive 90 3\n' >&4
expect 'DRIVE 90 3.0'
expect 'STOP timeout'
printf 'status\ndrive 360 1\nstop\nexit\n' >&4
expect 'STATUS IDLE board=DISABLED telemetry=NA target=none'
expect 'ERROR range'
expect 'STOP manual'
expect 'STOP shutdown'
wait "$pid"
echo 'PASS: console scenario'

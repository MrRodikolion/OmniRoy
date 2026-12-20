#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
mkdir -p build/classes build/tests
javac --release 17 -encoding UTF-8 -d build/classes src/com/omniroy/*/*.java
jar --create --file omniroy-console.jar --main-class com.omniroy.app.JetsonApp -C build/classes . robot.properties
javac --release 17 -encoding UTF-8 -cp omniroy-console.jar -d build/tests tests/ConsoleTest.java
sep=:
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) sep=';' ;;
esac
java -cp "build/tests${sep}omniroy-console.jar" ConsoleTest
bash check.sh

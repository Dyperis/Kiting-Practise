#!/bin/sh
# build.sh — compile the whole project and run the JUnit test suite.
#
# Use this every time you change anything in src/ so the test file is NEVER
# left out of compilation. The tests in src/JUnitTest.java require JUnit 5,
# whose standalone jar lives in lib/. Plain `javac src/*.java` WITHOUT this
# classpath will always fail on the org.junit imports — that is expected and
# does NOT mean the build is broken. Always build through this script.
#
# Usage:  ./build.sh          -> compile + run all tests
#         ./build.sh compile  -> compile only (main sources + tests)
#
# Note: JUnitTest currently only covers Hitbox/Pathfinder (pure geometry), so
# it does not exercise Player/Game/GamePanel/Swing. A green run means nothing
# broke in those files; it does not prove new game logic works.

set -e
cd "$(dirname "$0")"

# Pick whichever JUnit 5 console-standalone jar is present in lib/.
JUNIT_JAR=""
for candidate in lib/junit-platform-console-standalone-6.1.3.jar \
                 lib/junit-platform-console-standalone.jar; do
    if [ -f "$candidate" ]; then
        JUNIT_JAR="$candidate"
        break
    fi
done

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT"

echo "==> Compiling src/*.java (including JUnitTest.java)"
if [ -n "$JUNIT_JAR" ]; then
    javac -cp "$JUNIT_JAR" -d "$OUT" src/*.java
else
    echo "    WARNING: no JUnit jar found in lib/; compiling non-test sources only"
    find src -name '*.java' ! -name 'JUnitTest.java' -print0 \
        | xargs -0 javac -d "$OUT"
fi
echo "COMPILE_OK"

if [ "$1" = "compile" ]; then
    exit 0
fi

if [ -z "$JUNIT_JAR" ]; then
    echo "==> Skipping tests (no JUnit jar available)"
    exit 0
fi

echo "==> Running JUnit tests"
exec java -jar "$JUNIT_JAR" execute \
    --class-path "$OUT" \
    --scan-class-path \
    --fail-if-no-tests

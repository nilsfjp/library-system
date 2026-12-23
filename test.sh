#!/usr/bin/env bash
set -euo pipefail

# Compile and run the library system via Maven
# Example: bash ./test.sh

CLASSPATH_FILE="target/runtime-classpath.txt"

echo "Compiling with Maven..."
mvn -q compile dependency:build-classpath \
    -DincludeScope=runtime \
    -Dmdep.outputFile="$CLASSPATH_FILE"

echo "Running Library System..."
exec java -cp "target/classes:$(cat "$CLASSPATH_FILE")" Main

#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BUILD="$ROOT/tests/build"
mkdir -p "$BUILD"
find "$ROOT/app/backend/src/main/java" "$ROOT/tests" -name "*.java" > "$ROOT/tests/sources.txt"
javac -d "$BUILD" @"$ROOT/tests/sources.txt"
java -ea -cp "$BUILD" ClassificationParserTest
java -ea -cp "$BUILD" ImageRepositoryFilterTest
node "$ROOT/tests/e2e-smoke.test.mjs"

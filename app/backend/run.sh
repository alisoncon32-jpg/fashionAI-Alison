#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
BUILD="$ROOT/build/classes"
mkdir -p "$BUILD"
find "$ROOT/src/main/java" -name "*.java" > "$ROOT/build/sources.txt"
javac -d "$BUILD" @"$ROOT/build/sources.txt"
java -cp "$BUILD" com.fashion.AppServer

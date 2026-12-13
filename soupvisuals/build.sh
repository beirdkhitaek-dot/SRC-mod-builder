#!/usr/bin/env bash
# Builds the Android/Pojav version of SoupVisuals from the original jar.
#   ASM_CP=<asm.jar>:<asm-tree.jar>  ./build.sh
# Output: build/SoupVisuals-<base>-<suffix>.jar   (suffix comes from the VERSION file, e.g. android.1)
set -euo pipefail
cd "$(dirname "$0")"

: "${ASM_CP:?set ASM_CP to the asm and asm-tree jars, separated by ':'}"
SRC=$(ls SoupVisuals-*.jar | head -1)
BASE=${SRC#SoupVisuals-}; BASE=${BASE%.jar}          # e.g. 1.21.11-3.2.0
SUFFIX=$(tr -d '[:space:]' < VERSION)                 # e.g. android.1
OUT="build/SoupVisuals-${BASE}-${SUFFIX}.jar"

rm -rf build && mkdir -p build/helper build/tool
javac --release 21 -cp "$SRC" -d build/helper patcher/NoopDiscord.java
javac --release 21 -cp "$ASM_CP" -d build/tool patcher/Patch.java
java -cp "build/tool:$ASM_CP" Patch "$SRC" "$OUT" build/helper "$SUFFIX"

echo "$OUT" > build/jar-path.txt
echo "$BASE" > build/base-version.txt
echo "$SUFFIX" > build/suffix.txt
ls -la "$OUT"

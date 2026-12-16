#!/usr/bin/env bash
# Dumps real Minecraft 1.21.11 (Mojang-mapped) + Fabric API signatures so code is written against facts.
# ci/classes.txt          -> javap -p      -> /tmp/probe.txt
# ci/bytecode-classes.txt -> javap -c -p   -> /tmp/bytecode.txt
OUT=/tmp/probe.txt; BC=/tmp/bytecode.txt
: > "$OUT"; : > "$BC"
cat > /tmp/cp.init.gradle <<'G'
allprojects {
  tasks.register('printCp') {
    doLast { new File('/tmp/cp.txt').text = configurations.compileClasspath.files.join(':') }
  }
}
G
gradle -q --no-daemon -I /tmp/cp.init.gradle printCp >> "$OUT" 2>&1
CP=$(cat /tmp/cp.txt)
while read -r c; do
  [ -z "$c" ] && continue
  echo "" >> "$OUT"; echo "################ $c" >> "$OUT"
  javap -p -cp "$CP" "$c" >> "$OUT" 2>&1 || echo "MISSING $c" >> "$OUT"
done < ci/classes.txt
while read -r c; do
  [ -z "$c" ] && continue
  echo "" >> "$BC"; echo "################ $c" >> "$BC"
  javap -c -p -cp "$CP" "$c" >> "$BC" 2>&1 || echo "MISSING $c" >> "$BC"
done < ci/bytecode-classes.txt
wc -l "$OUT" "$BC"

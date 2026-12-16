#!/usr/bin/env bash
# Dumps real Minecraft 1.21.11 (Mojang-mapped) + Fabric API signatures so code is written against facts.
OUT=/tmp/probe.txt
: > "$OUT"
cat > /tmp/cp.init.gradle <<'G'
allprojects {
  tasks.register('printCp') {
    doLast { new File('/tmp/cp.txt').text = configurations.compileClasspath.files.join(':') }
  }
}
G
gradle -q --no-daemon -I /tmp/cp.init.gradle printCp >> "$OUT" 2>&1
CP=$(cat /tmp/cp.txt)
echo "### CLASSPATH entries: $(echo "$CP" | tr ':' '\n' | wc -l)" >> "$OUT"
MCJAR=$(echo "$CP" | tr ':' '\n' | grep -i minecraft | head -3)
echo "### MC jars: $MCJAR" >> "$OUT"
echo "### class-name greps" >> "$OUT"
for j in $(echo "$CP" | tr ':' '\n' | grep -iE 'minecraft|fabric-api|fabric-rendering|fabric-events' ); do
  unzip -l "$j" 2>/dev/null | awk '{print $4}' | grep -E 'BlockEntityRender|SectionRender|ParticleGroup|CameraRenderState|SubmitNodeCollector|HudElement|HudRender|AttackEntityCallback|MouseButton|KeyEvent|/Identifier|ResourceLocation.class|CharacterEvent|InputWithModifiers' >> "$OUT"
done
for c in "$@"; do
  echo "" >> "$OUT"; echo "################ $c" >> "$OUT"
  javap -p -cp "$CP" "$c" >> "$OUT" 2>&1 || echo "MISSING $c" >> "$OUT"
done
wc -l "$OUT"

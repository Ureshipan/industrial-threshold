#!/usr/bin/env bash
set -eu
: "${JAVA_HOME:?Java 21 required}" "${NEOFORGE_SERVER:?Path to installed NeoForge 21.1.267 server}"
test "${MINECRAFT_EULA:-}" = true
root=$(pwd)
dest=$(mktemp -d "$root/build/m6/soak-XXXXXX")
echo "$dest"
mkdir -p "$dest/classes/META-INF" "$dest/mods"
ln -s "$(realpath "$NEOFORGE_SERVER/libraries")" "$dest/libraries"
cpfile=$(find -L "$dest/libraries" -name '*.jar' | paste -sd:)
"$JAVA_HOME/bin/javac" -proc:none -cp "$root/build/moddev/artifacts/neoforge-21.1.267.jar:$cpfile" -d "$dest/classes" qa/performance/SoakProbe.java
printf 'modLoader="javafml"\nloaderVersion="[4,)"\nlicense="MIT"\n[[mods]]\nmodId="it_soak_probe"\nversion="1"\ndisplayName="QA probe"\n' > "$dest/classes/META-INF/neoforge.mods.toml"
"$JAVA_HOME/bin/jar" cf "$dest/mods/probe.jar" -C "$dest/classes" .
if [ "$#" -gt 0 ]; then cp "$1" "$dest/mods"; fi
cd "$dest"
echo eula=true > eula.txt
printf 'server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-seed=175001\nview-distance=4\nsimulation-distance=4\nlevel-type=minecraft:flat\n' > server.properties
exec "$JAVA_HOME/bin/java" -Xms512M -Xmx1400M -XX:ActiveProcessorCount=3 @libraries/net/neoforged/neoforge/21.1.267/unix_args.txt nogui > soak.log 2>&1

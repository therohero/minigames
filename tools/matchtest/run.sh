#!/usr/bin/env bash
# Plays whole matches with simulated players on throwaway Paper servers: tools/matchtest/run.sh [cookies] [solo] [duo] [maps] [old_duels] [old_ffa] [arrows] [thrown] [shot] (default: all).
# Needs a Paper server folder outside the repo that has been started once, with the EULA accepted: $MATCHTEST_DIR/server, by default ~/.cache/mgtest/server (on disk, as /tmp is often in RAM).
# Never point it at a server that is in use. The test servers are copies of it next to it.
set -u
here=$(dirname "$(realpath "$0")"); repo=$(realpath "$here/../.."); T=${MATCHTEST_DIR:-$HOME/.cache/mgtest}
[ -f "$T/server/paper.jar" ] || { echo "No Paper server in $T/server"; exit 2; }
"$repo/gradlew" -p "$repo" :plugin:build -q || exit 1
rm -rf "$T/build"; mkdir -p "$T"/build/{loader,tests} "$T/out"
cp "$repo/plugin/build/libs/Minigames.jar" "$T/build/mg.jar"
CP=$(find "$T/server/libraries" "$T/server/versions" -name "*.jar" | tr '\n' ':')
javac -nowarn -d "$T/build/loader" -cp "$CP" "$here/Loader.java" || exit 1
javac -nowarn -d "$T/build/tests" -cp "$T/build/mg.jar:$CP" "$here"/{Cookies,Uhc,Maps,Old,Projectile}Test.java || exit 1
jar uf "$T/build/mg.jar" -C "$T/build/tests" .
printf 'name: MatchTest\nversion: 1\nmain: t.Loader\napi-version: "26.3"\ndepend: [Minigames]\n' > "$T/build/loader/plugin.yml"
jar cf "$T/build/loader.jar" -C "$T/build/loader" .
one() { # name, port, test class
  local S=$T/mt_$1
  if [ ! -d "$S" ]; then
    mkdir -p "$S/plugins"; (cd "$T/server" && cp -r paper.jar libraries versions cache eula.txt server.properties bukkit.yml spigot.yml config "$S/")
    sed -i "s/^server-port=.*/server-port=$2/;s/^server-ip=.*/server-ip=127.0.0.1/;s/^online-mode=.*/online-mode=false/;s/^view-distance=.*/view-distance=3/;s/^simulation-distance=.*/simulation-distance=3/" "$S/server.properties"
  fi
  rm -f "$T/out/$1.txt" "$S/plugins/Minigames/stats.yml"
  cp "$T/build/mg.jar" "$S/plugins/Minigames.jar"; cp "$T/build/loader.jar" "$S/plugins/MatchTest.jar"
  (cd "$S" && OUT=$T/out PART=$1 MATCHTEST=$3 timeout -k 5 "${LIMIT:-150}" nice java -Xmx2500M -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -jar paper.jar nogui > run.log 2>&1)
  { echo "== $1"; cat "$T/out/$1.txt"; grep -E "ERROR|Exception|at dev.minigames" "$S/run.log" | head -15; } > "$T/out/$1.report" 2>&1
}
[ $# -gt 0 ] || set -- cookies solo duo maps old_duels old_ffa arrows thrown shot
for p in "$@"; do
  case $p in cookies) one cookies 25596 CookiesTest & ;; solo) one solo 25597 UhcTest & ;; duo) one duo 25598 UhcTest & ;; maps) one maps 25595 MapsTest & ;; old_duels) one old_duels 25594 OldTest & ;; old_ffa) one old_ffa 25593 OldTest & ;; arrows) one arrows 25592 ProjectileTest & ;; thrown) one thrown 25591 ProjectileTest & ;; shot) one shot 25590 ProjectileTest & ;; *) echo "unknown part $p"; exit 2 ;; esac
  while [ "$(jobs -rp | wc -l)" -ge 2 ]; do wait -n; done # a third server only makes all of them slower
done
wait
bad=0
for p in "$@"; do cat "$T/out/$p.report"; grep -q "^RESULT good [0-9]* bad 0$" "$T/out/$p.report" || bad=1; done
exit $bad

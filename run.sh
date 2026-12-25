#!/usr/bin/env bash
set -euo pipefail
mkdir -p .lib .classes docs
for module in jackson-core jackson-databind jackson-annotations; do
  file="$module-2.19.2.jar"
  path="com/fasterxml/jackson/core/$module/2.19.2/$file"
  if [[ ! -s ".lib/$file" ]]; then
    curl -fsSL --retry 2 "https://repo.maven.apache.org/maven2/$path" -o ".lib/$file.tmp" ||
      curl -fsSL "https://maven-central.storage-download.googleapis.com/maven2/$path" -o ".lib/$file.tmp"
    mv ".lib/$file.tmp" ".lib/$file"
  fi
done
javac --release 17 -cp '.lib/*' -d .classes src/*.java
java -ea -cp '.classes:.lib/*' "${1:-SignalDesk}"

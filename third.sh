set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TOOLS="$ROOT/../tools"
export JAVA_HOME="$TOOLS/jdk/Contents/Home"
export MAVEN_HOME="$TOOLS/maven"
cd "$ROOT"
exec "$MAVEN_HOME/bin/mvn" -B spring-boot:run "$@"

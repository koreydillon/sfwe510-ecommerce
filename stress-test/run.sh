#!/usr/bin/env bash
# Runs the Gatling stress test inside the Docker network, so it reaches the gateway and
# Keycloak by the same names the services use (token issuer = http://keycloak:8080).
# Needs only Docker on the host. The HTML report lands in stress-test/target/gatling/.
#
#   ./run.sh                                  # 50 users, 20 s ramp, 90 s run
#   ./run.sh -Dusers=150 -DdurationSeconds=120
set -uo pipefail
cd "$(dirname "$0")"

docker run --rm \
  --network ecommerce-backend \
  -v "$PWD":/work \
  -v "$HOME/.m2":/root/.m2 \
  -w /work \
  maven:3.9-eclipse-temurin-11 \
  mvn -B -q gatling:test "$@" || status=$?

latest=$(ls -td target/gatling/*/ 2>/dev/null | head -n 1)
if [ -n "$latest" ]; then
  echo "Report: $PWD/${latest}index.html"
  if command -v open >/dev/null 2>&1; then open "${latest}index.html"; fi
fi
# Non-zero when a Gatling assertion (95% success, p95 under 2 s) was not met.
exit "${status:-0}"

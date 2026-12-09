#!/usr/bin/env bash
# Provisions a fresh Ubuntu 22.04/24.04 cloud VM (AWS EC2, DigitalOcean, Azure, ...) and starts
# the whole system with Docker Compose. Pass it as the instance's user data, or run it as root.
# Needs about 4 vCPUs and 16 GB of memory (for example AWS t3.xlarge) and 30 GB of disk.
# Open inbound ports 22, 8072 (gateway), 8080 (Keycloak tokens), 9411 (Zipkin), 8070 (Eureka).
set -euxo pipefail
REPO_URL="${REPO_URL:-https://github.com/koreydillon/sfwe510-ecommerce.git}"
BRANCH="${BRANCH:-phase-3}"
APP_DIR=/opt/sfwe510-ecommerce

export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y ca-certificates curl git jq
if ! command -v docker >/dev/null 2>&1; then
  curl -fsSL https://get.docker.com | sh
fi
systemctl enable --now docker
# Let the default login user run docker without sudo.
for u in ubuntu azureuser admin; do id "$u" >/dev/null 2>&1 && usermod -aG docker "$u" || true; done

# The services and the token issuer use the name "keycloak"; make it resolve on the host too.
grep -q " keycloak$" /etc/hosts || echo "127.0.0.1 keycloak" >> /etc/hosts

if [ ! -d "$APP_DIR/.git" ]; then
  git clone --branch "$BRANCH" "$REPO_URL" "$APP_DIR"
else
  git -C "$APP_DIR" fetch origin && git -C "$APP_DIR" checkout "$BRANCH" && git -C "$APP_DIR" pull --ff-only
fi
chown -R "$(id -un 1000 2>/dev/null || echo root)": "$APP_DIR" || true

cd "$APP_DIR/docker"
docker compose up --build -d
echo "Started. Gateway http://<public-ip>:8072  Zipkin http://<public-ip>:9411/zipkin/  Eureka http://<public-ip>:8070"

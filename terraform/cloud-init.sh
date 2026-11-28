#!/bin/bash
set -euo pipefail

# Provision 4GB swap so all 10 Docker containers + Maven builds run smoothly on B2s/B2ms VMs
if [ ! -f /swapfile ]; then
  fallocate -l 4G /swapfile
  chmod 600 /swapfile
  mkswap /swapfile
  swapon /swapfile
  echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y ca-certificates curl gnupg git

install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
chmod a+r /etc/apt/keyrings/docker.asc

echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" > /etc/apt/sources.list.d/docker.list
apt-get update -y
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin

systemctl enable docker
systemctl start docker

mkdir -p /opt/learnknow
git clone "${git_repo_url}" /opt/learnknow
cd /opt/learnknow

cat > .env <<EOF
DB_USERNAME=postgres
DB_PASSWORD=${db_password}
JWT_SECRET=${jwt_secret}
JWT_EXPIRATION_MS=86400000
EOF

docker compose up -d --build

#!/usr/bin/env bash
set -euo pipefail

IMAGE=europe-north1-docker.pkg.dev/nais-management-233d/tilbake/tilbakekreving-gradle-mcp:latest
PORT=38417
TESTCONTAINERS_PROFILE=gradle-testcontainers
MCP_CONTEXT=colima
DOCKER_SSH_USER=gradle
CONTAINER=gradle-mcp

project_dir="$(git -C "$(dirname "$0")" rev-parse --show-toplevel)"
if [[ ! -f "$project_dir/gradlew" ]]; then
    echo "No gradlew found in $project_dir" >&2
    exit 1
fi
key_dir="${XDG_CONFIG_HOME:-$HOME/.config}/gradle-mcp"
key_file="$key_dir/docker_key"

if [[ ! -f "$key_file" ]]; then
    echo "Generating SSH key for the Docker tunnel in $key_file"
    install -d -m 700 "$key_dir"
    ssh-keygen -q -t ed25519 -N "" -C gradle-mcp-docker -f "$key_file"
fi

echo "Starting Colima instance '$TESTCONTAINERS_PROFILE' without mounts"
colima start "$TESTCONTAINERS_PROFILE" --cpus 4 --memory 6 --disk 40 --mount none --network-address=false

# Colima forwards the instance's SSH server to a port on the Mac's localhost, which containers reach as host.docker.internal.
ssh_port="$(colima ssh-config -p "$TESTCONTAINERS_PROFILE" | awk '$1 == "Port" { print $2; exit }')"
if [[ -z "$ssh_port" ]]; then
    echo "Could not find the SSH port of '$TESTCONTAINERS_PROFILE' in 'colima ssh-config'" >&2
    exit 1
fi

echo "Allowing the tunnel key to forward Docker as '$DOCKER_SSH_USER' in '$TESTCONTAINERS_PROFILE'"
colima ssh -p "$TESTCONTAINERS_PROFILE" -- sudo sh -s -- "$DOCKER_SSH_USER" "$(cat "$key_file.pub")" <<'EOF'
set -e
user="$1"
key="$2"
id "$user" >/dev/null 2>&1 || useradd --create-home --shell /bin/sh --groups docker "$user"
install -d -m 700 -o "$user" -g "$user" "/home/$user/.ssh"
printf 'restrict,port-forwarding,command="/usr/bin/false" %s\n' "$key" > "/home/$user/.ssh/authorized_keys"
chown "$user:$user" "/home/$user/.ssh/authorized_keys"
chmod 600 "/home/$user/.ssh/authorized_keys"
EOF

host_key="$(colima ssh -p "$TESTCONTAINERS_PROFILE" -- cat /etc/ssh/ssh_host_ed25519_key.pub | awk '{print $1 " " $2}')"

echo "Pulling $IMAGE and starting the MCP container for $project_dir"
docker --context "$MCP_CONTEXT" pull "$IMAGE"
docker --context "$MCP_CONTEXT" rm -f "$CONTAINER" >/dev/null 2>&1 || true
docker --context "$MCP_CONTEXT" run -d --name "$CONTAINER" \
    --restart unless-stopped \
    -p "127.0.0.1:$PORT:38417" \
    -v "$project_dir:/workspace" \
    --mount type=tmpfs,destination=/workspace/.git \
    -v gradle-mcp-sdkman:/home/ubuntu/.sdkman/candidates \
    -v gradle-mcp-gradle:/home/ubuntu/.gradle \
    -v gradle-mcp-build-out:/build-out \
    --add-host host.docker.internal:host-gateway \
    -e DOCKER_HOST=unix:///tmp/docker.sock \
    -e TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock \
    -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
    -e DOCKER_SSH_TARGET="$DOCKER_SSH_USER@host.docker.internal" \
    -e DOCKER_SSH_PORT="$ssh_port" \
    -e DOCKER_SSH_KEY="$(cat "$key_file")" \
    -e DOCKER_SSH_KNOWN_HOST="[host.docker.internal]:$ssh_port $host_key" \
    "$IMAGE"

echo "Gradle MCP running on http://localhost:$PORT/mcp, token in $project_dir/.gradle-mcp.secret"
echo "Follow the logs with: docker --context $MCP_CONTEXT logs -f $CONTAINER"

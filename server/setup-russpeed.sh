#!/usr/bin/env bash
# RUSSPEED: install a single-client WireGuard server on Ubuntu 22.04/24.04.
# Run on a fresh VPS as root: bash setup-russpeed.sh
set -Eeuo pipefail

WG_IF="wg0"
WG_PORT="51820"
WG_NET="10.66.66"
SERVER_ADDR="${WG_NET}.1/24"
CLIENT_ADDR="${WG_NET}.2/32"
WG_DIR="/etc/wireguard"
CLIENT_OUT="/root/russpeed-client.conf"

if [[ "${EUID}" -ne 0 ]]; then
  echo "Run as root: sudo bash $0" >&2
  exit 1
fi
if ! grep -qiE 'ubuntu' /etc/os-release; then
  echo "This installer currently supports Ubuntu VPS only." >&2
  exit 1
fi
if [[ -e "${WG_DIR}/wg0.conf" ]]; then
  echo "A WireGuard server config already exists at ${WG_DIR}/wg0.conf; refusing to overwrite it." >&2
  exit 1
fi

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y wireguard iptables curl

WAN_IF="$(ip -4 route list default | awk '{print $5; exit}')"
if [[ -z "${WAN_IF}" ]]; then
  echo "Could not detect the default network interface." >&2
  exit 1
fi
PUBLIC_IP="$(curl -4fsS --max-time 8 https://api.ipify.org || true)"
if [[ -z "${PUBLIC_IP}" ]]; then
  echo "Could not detect public IPv4. Set Endpoint manually in the generated client profile." >&2
  PUBLIC_IP="YOUR_VPS_PUBLIC_IP"
fi

umask 077
install -d -m 700 "${WG_DIR}"
SERVER_PRIVATE="$(wg genkey)"
SERVER_PUBLIC="$(printf '%s' "${SERVER_PRIVATE}" | wg pubkey)"
CLIENT_PRIVATE="$(wg genkey)"
CLIENT_PUBLIC="$(printf '%s' "${CLIENT_PRIVATE}" | wg pubkey)"
PRESHARED="$(wg genpsk)"

printf '%s\n' "${SERVER_PRIVATE}" > "${WG_DIR}/server_private.key"
printf '%s\n' "${SERVER_PUBLIC}" > "${WG_DIR}/server_public.key"

cat > "${WG_DIR}/wg0.conf" <<EOF
[Interface]
Address = ${SERVER_ADDR}
ListenPort = ${WG_PORT}
PrivateKey = ${SERVER_PRIVATE}
PostUp = iptables -A FORWARD -i %i -j ACCEPT; iptables -A FORWARD -o %i -j ACCEPT; iptables -t nat -A POSTROUTING -o ${WAN_IF} -j MASQUERADE
PostDown = iptables -D FORWARD -i %i -j ACCEPT; iptables -D FORWARD -o %i -j ACCEPT; iptables -t nat -D POSTROUTING -o ${WAN_IF} -j MASQUERADE

[Peer]
PublicKey = ${CLIENT_PUBLIC}
PresharedKey = ${PRESHARED}
AllowedIPs = ${CLIENT_ADDR}
EOF
chmod 600 "${WG_DIR}/wg0.conf" "${WG_DIR}/server_private.key"
chmod 644 "${WG_DIR}/server_public.key"

cat > /etc/sysctl.d/99-russpeed-wireguard.conf <<EOF
net.ipv4.ip_forward=1
EOF
sysctl --system >/dev/null

if command -v ufw >/dev/null 2>&1 && ufw status | grep -q "Status: active"; then
  ufw allow "${WG_PORT}/udp"
fi

systemctl enable --now wg-quick@${WG_IF}

cat > "${CLIENT_OUT}" <<EOF
[Interface]
PrivateKey = ${CLIENT_PRIVATE}
Address = ${CLIENT_ADDR}
DNS = 1.1.1.1
MTU = 1280

[Peer]
PublicKey = ${SERVER_PUBLIC}
PresharedKey = ${PRESHARED}
Endpoint = ${PUBLIC_IP}:${WG_PORT}
AllowedIPs = 0.0.0.0/0
PersistentKeepalive = 25
EOF
chmod 600 "${CLIENT_OUT}"

echo
echo "RUSSPEED WireGuard server is running."
echo "Server public endpoint: ${PUBLIC_IP}:${WG_PORT}/udp"
echo "Client profile saved at: ${CLIENT_OUT}"
echo "IMPORTANT: retrieve this file over a secure SSH session and import it into RUSSPEED."
echo "Never commit the client profile or send it in chat; it contains the client's private key."
echo "If your VPS provider has an external firewall, allow inbound UDP port ${WG_PORT} there too."

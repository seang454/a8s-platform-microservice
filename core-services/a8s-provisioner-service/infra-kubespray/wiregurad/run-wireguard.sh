#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

INVENTORY="${WG_INVENTORY:-inventory/hosts.ini}"
KEYS_DIR="${WG_KEYS_DIR:-$SCRIPT_DIR/keys}"

if [ ! -f "$INVENTORY" ]; then
  echo "❌ Inventory file '$INVENTORY' not found."
  exit 1
fi

ACTION="${1:-deploy}"

case "$ACTION" in
  verify|check|test)
    shift || true
    echo "================================================================="
    echo " Verifying WireGuard Full Mesh Handshakes and Ping"
    echo "================================================================="
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -i "$INVENTORY" verify.yml -e "wg_keys_dir=$KEYS_DIR" "$@"
    ;;
  deploy)
    shift || true
    echo "================================================================="
    echo " Deploying WireGuard Full Mesh ($INVENTORY)"
    echo "================================================================="
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -i "$INVENTORY" site.yml -e "wg_keys_dir=$KEYS_DIR" "$@"
    ;;
  *)
    echo "================================================================="
    echo " Deploying WireGuard Full Mesh ($INVENTORY)"
    echo "================================================================="
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -i "$INVENTORY" site.yml -e "wg_keys_dir=$KEYS_DIR" "$@"
    ;;
esac

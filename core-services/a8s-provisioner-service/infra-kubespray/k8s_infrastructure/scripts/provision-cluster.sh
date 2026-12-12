#!/usr/bin/env bash
set -euo pipefail

# =============================================================================
# Unified Headless Multi-Tenant Cluster Provisioning Pipeline (Enterprise Edition)
# Supports BOTH K3S (via Ansible k3s_setup) & K8S (via Ansible Kubespray)
# across BOTH SINGLE & HYBRID (Unlimited Cloud + On-Premise Data Centers),
# with Zero-Trust Security Profiles, WireGuard PresharedKey, CIS Hardening,
# Zero Master-1 SPOF Localhost HA API LB, and Graceful Drain.
# =============================================================================

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
INFRA_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
REPO_ROOT="$(cd "$INFRA_ROOT/.." && pwd)"
PROVIDERS_DIR="$INFRA_ROOT/providers"
WIREGUARD_DIR="$REPO_ROOT/wiregurad"
K3S_SETUP_DIR="$REPO_ROOT/k3s_setup"
if [[ -z "${KUBESPRAY_DIR:-}" ]]; then
  if [[ -d "$REPO_ROOT/ansible_kubespray_k8s/kubespray" ]]; then
    KUBESPRAY_DIR="$REPO_ROOT/ansible_kubespray_k8s/kubespray"
  else
    KUBESPRAY_DIR="/opt/kubespray"
  fi
fi
HARDENING_PLAYBOOK="$REPO_ROOT/ansible_kubespray_k8s/playbook/os-hardening.yml"
DRAIN_PLAYBOOK="$REPO_ROOT/ansible_kubespray_k8s/playbook/drain-nodes.yml"
ETCD_BACKUP_PLAYBOOK="$REPO_ROOT/ansible_kubespray_k8s/playbook/etcd-backup.yml"
AGENT_PLAYBOOK="$REPO_ROOT/ansible_kubespray_k8s/playbook/install-a8s-agent.yml"
TOFU_BIN="${TOFU_BIN:-tofu}"

# Optional Remote Locked Terraform Backend (local | pg | gcs)
TF_BACKEND_TYPE="${A8S_TF_BACKEND_TYPE:-local}"
TF_BACKEND_GCS_BUCKET="${A8S_TF_BACKEND_GCS_BUCKET:-}"
TF_BACKEND_PG_CONN_STR="${A8S_TF_BACKEND_PG_CONN_STR:-}"

# Optional Scheduled etcd S3 / GCS Snapshots
ETCD_S3_BUCKET="${A8S_ETCD_S3_BUCKET:-}"
ETCD_S3_ENDPOINT="${A8S_ETCD_S3_ENDPOINT:-}"
ETCD_S3_ACCESS_KEY="${A8S_ETCD_S3_ACCESS_KEY:-}"
ETCD_S3_SECRET_KEY="${A8S_ETCD_S3_SECRET_KEY:-}"

ACTION="apply"
SPEC_FILE=""
RUN_DIR=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --action)  ACTION="$2"; shift 2 ;;
    --spec)    SPEC_FILE="$2"; shift 2 ;;
    --run-dir) RUN_DIR="$2"; shift 2 ;;
    *) echo "Unknown argument: $1" >&2; exit 1 ;;
  esac
done

if [[ -z "$SPEC_FILE" || ! -f "$SPEC_FILE" ]]; then
  echo "ERROR: --spec JSON file is required and must exist." >&2
  exit 1
fi

if [[ -z "$RUN_DIR" ]]; then
  RUN_DIR="$(dirname "$SPEC_FILE")"
fi
mkdir -p "$RUN_DIR"

CLUSTER_ID="$(jq -r '.cluster_id' "$SPEC_FILE")"
CLUSTER_NAME="$(jq -r '.cluster_name' "$SPEC_FILE")"
TOPOLOGY_MODE="$(jq -r '.topology_mode // "SINGLE"' "$SPEC_FILE" | tr '[:lower:]' '[:upper:]')"
WIREGUARD_REQUIRED="$(jq -r '.wireguard_required // false' "$SPEC_FILE")"
CLUSTER_ENGINE="$(jq -r '.cluster_engine // "K3S"' "$SPEC_FILE" | tr '[:lower:]' '[:upper:]')"
K8S_VERSION="$(jq -r '.k8s_version // ""' "$SPEC_FILE")"
AGENT_MANIFEST_URL="$(jq -r '.agent_manifest_url // ""' "$SPEC_FILE")"
SSH_USER="$(jq -r '.ssh_user // "ubuntu"' "$SPEC_FILE")"
PLACEMENT_COUNT="$(jq '.placements | length' "$SPEC_FILE")"

# Security & HA Policy Flags
SEC_PROFILE="$(jq -r '.security.profile // "PRODUCTION_HA"' "$SPEC_FILE")"
SEC_SECRETS_ENC="$(jq -r '.security.secrets_encryption // true' "$SPEC_FILE")"
SEC_LOCAL_API_LB="$(jq -r '.security.localhost_api_load_balancer // true' "$SPEC_FILE")"
SEC_WG_PSK="$(jq -r '.security.wireguard_preshared_key // false' "$SPEC_FILE")"
SEC_CIS_HARDENING="$(jq -r '.security.os_cis_hardening // true' "$SPEC_FILE")"
SEC_GRACEFUL_DRAIN="$(jq -r '.security.graceful_drain_on_scale // true' "$SPEC_FILE")"

if [[ "$PLACEMENT_COUNT" -lt 1 ]]; then
  echo "ERROR: cluster-spec.json must contain at least 1 placement." >&2
  exit 1
fi

if [[ "$PLACEMENT_COUNT" -gt 1 || "$TOPOLOGY_MODE" == "HYBRID" ]]; then
  WIREGUARD_REQUIRED="true"
fi

echo "================================================================="
echo " A8S Provisioner | Action: $ACTION | Engine: $CLUSTER_ENGINE | Mode: $TOPOLOGY_MODE"
echo " Profile: $SEC_PROFILE | WireGuard: $WIREGUARD_REQUIRED | Placements: $PLACEMENT_COUNT"
echo " Cluster: $CLUSTER_NAME ($CLUSTER_ID)"
echo "================================================================="

# -----------------------------------------------------------------------------
# Step 0: Per-Cluster Ephemeral SSH Keypair, K3s Token & WireGuard PresharedKey
# -----------------------------------------------------------------------------
SSH_PRIVATE_KEY="$RUN_DIR/id_ed25519"
SSH_PUBLIC_KEY_FILE="$RUN_DIR/id_ed25519.pub"
if [[ ! -f "$SSH_PRIVATE_KEY" ]]; then
  ssh-keygen -t ed25519 -N "" -C "a8s-${CLUSTER_ID}" -f "$SSH_PRIVATE_KEY" >/dev/null
  chmod 600 "$SSH_PRIVATE_KEY"
fi
ANSIBLE_PUB_KEY="$(cat "$SSH_PUBLIC_KEY_FILE")"
USER_SSH_PUB_KEY="$(jq -r '.ssh_public_key // ""' "$SPEC_FILE")"
if [[ -n "$USER_SSH_PUB_KEY" && "$USER_SSH_PUB_KEY" != "$ANSIBLE_PUB_KEY" ]]; then
  SSH_PUBLIC_KEY_CONTENT="${ANSIBLE_PUB_KEY}"$'\n'"${USER_SSH_PUB_KEY}"
else
  SSH_PUBLIC_KEY_CONTENT="$ANSIBLE_PUB_KEY"
fi

# Copy private key to container-local /tmp so chmod 600 is always enforced (even on Windows Docker bind-mounts)
ANSIBLE_SSH_KEY="/tmp/a8s_${CLUSTER_ID}_id_ed25519"
cp "$SSH_PRIVATE_KEY" "$ANSIBLE_SSH_KEY"
chmod 600 "$ANSIBLE_SSH_KEY"

K3S_TOKEN_FILE="$RUN_DIR/k3s_token"
if [[ ! -f "$K3S_TOKEN_FILE" ]]; then
  python3 -c 'import secrets; print(secrets.token_hex(24))' > "$K3S_TOKEN_FILE"
  chmod 600 "$K3S_TOKEN_FILE"
fi
K3S_TOKEN="$(cat "$K3S_TOKEN_FILE")"

WG_PSK=""
if [[ "$WIREGUARD_REQUIRED" == "true" && "$SEC_WG_PSK" == "true" ]]; then
  WG_PSK_FILE="$RUN_DIR/wg_psk"
  if [[ ! -f "$WG_PSK_FILE" ]]; then
    python3 -c 'import base64, os; print(base64.b64encode(os.urandom(32)).decode())' > "$WG_PSK_FILE"
    chmod 600 "$WG_PSK_FILE"
  fi
  WG_PSK="$(cat "$WG_PSK_FILE")"
fi

# Capture previous node list before scale-down so we can gracefully cordon & drain removed nodes
PREV_NODES_FILE="$RUN_DIR/merged_nodes.json"
if [[ "$ACTION" == "scale" && "$SEC_GRACEFUL_DRAIN" == "true" && -f "$PREV_NODES_FILE" && -f "$RUN_DIR/kubespray_inventory.ini" ]]; then
  cp "$PREV_NODES_FILE" "$RUN_DIR/prev_nodes.json"
fi

# -----------------------------------------------------------------------------
# Step 1: Run OpenTofu across every selected Cloud / On-Premise Placement
# -----------------------------------------------------------------------------
MERGED_NODES_FILE="$RUN_DIR/merged_nodes.json"
echo "[]" > "$MERGED_NODES_FILE"

CP_OFFSET=0
WK_OFFSET=0
SEEN_GCP_NAT_REGIONS=" "

for (( i=0; i<PLACEMENT_COUNT; i++ )); do
  PROVIDER_MODULE="$(jq -r ".placements[$i].provider_module" "$SPEC_FILE")"
  REGION_CODE="$(jq -r ".placements[$i].region_code" "$SPEC_FILE")"
  CP_COUNT="$(jq -r ".placements[$i].control_plane_count // 0" "$SPEC_FILE")"
  WK_COUNT="$(jq -r ".placements[$i].worker_count // 0" "$SPEC_FILE")"
  CP_TYPE="$(jq -r ".placements[$i].control_plane_instance_type // .placements[$i].instance_type" "$SPEC_FILE")"
  WK_TYPE="$(jq -r ".placements[$i].worker_instance_type // .placements[$i].instance_type" "$SPEC_FILE")"
  DISK_GB="$(jq -r ".placements[$i].disk_gb // 50" "$SPEC_FILE")"
  PROVIDER_CONFIG="$(jq -c ".placements[$i].provider_config // {}" "$SPEC_FILE")"
  PUBLIC_IP_NODES="$(jq -c '.public_ip_nodes // []' "$SPEC_FILE")"
  CP_TYPES_JSON="$(jq -c '.control_plane_instance_types // []' "$SPEC_FILE")"
  WK_TYPES_JSON="$(jq -c '.worker_instance_types // []' "$SPEC_FILE")"

  MODULE_DIR="$PROVIDERS_DIR/$PROVIDER_MODULE"
  if [[ ! -d "$MODULE_DIR" ]]; then
    echo "ERROR: Provider module directory not found: $MODULE_DIR" >&2
    exit 1
  fi

  WORKSPACE="cluster-${CLUSTER_ID}-p${i}"
  VARS_FILE="$RUN_DIR/placement-${i}.tfvars.json"
  ENABLE_WG="false"
  if [[ "$WIREGUARD_REQUIRED" == "true" ]]; then
    ENABLE_WG="true"
  fi

  ENABLE_CLOUD_NAT="false"
  if [[ "$PROVIDER_MODULE" == "gcp" ]]; then
    GCP_NAT_REGION="$(echo "$REGION_CODE" | sed -E 's/-[a-z]$//')"
    NEEDS_NAT="$(python3 - "$CP_COUNT" "$WK_COUNT" "$CP_OFFSET" "$WK_OFFSET" "$PUBLIC_IP_NODES" <<'PYEOF'
import json, sys
cp_c, wk_c, cp_off, wk_off = int(sys.argv[1]), int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4])
pub = set(json.loads(sys.argv[5]))
if not pub:
    print("false")
else:
    names = [f"master{cp_off + idx + 1:02d}" for idx in range(cp_c)] + [f"worker{wk_off + idx + 1:02d}" for idx in range(wk_c)]
    print("true" if any(n not in pub for n in names) else "false")
PYEOF
)"
    if [[ "$NEEDS_NAT" == "true" && "$SEEN_GCP_NAT_REGIONS" != *" $GCP_NAT_REGION "* ]]; then
      GCP_NAT_EXISTS="$(python3 - "$GCP_NAT_REGION" "$PROVIDER_CONFIG" <<'PYEOF'
import base64, json, os, sys, time, urllib.parse, urllib.request
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding

region = sys.argv[1]
prov_cfg = json.loads(sys.argv[2]) if len(sys.argv) > 2 and sys.argv[2] else {}
network_name = prov_cfg.get("network") or "default"
sa = None
creds_val = os.environ.get("GOOGLE_APPLICATION_CREDENTIALS") or os.environ.get("GOOGLE_CREDENTIALS") or ""
if creds_val and os.path.isfile(creds_val):
    with open(creds_val, "r", encoding="utf-8") as f:
        sa = json.load(f)
elif creds_val.strip().startswith("{"):
    sa = json.loads(creds_val)
if not sa:
    print("NAT check skipped: no GCP credentials env found", file=sys.stderr)
    print("false")
    sys.exit(0)
try:
    project_id = prov_cfg.get("project_id") or sa.get("project_id")
    if not project_id or not sa.get("private_key") or not sa.get("client_email"):
        print("NAT check skipped: missing project_id/private_key/client_email", file=sys.stderr)
        print("false")
        sys.exit(0)
    now = int(time.time())
    b64 = lambda b: base64.urlsafe_b64encode(b).rstrip(b"=").decode("ascii")
    header = b64(json.dumps({"alg": "RS256", "typ": "JWT"}).encode())
    claims = b64(json.dumps({
        "iss": sa["client_email"],
        "scope": "https://www.googleapis.com/auth/compute.readonly",
        "aud": "https://oauth2.googleapis.com/token",
        "iat": now,
        "exp": now + 300,
    }).encode())
    signing_input = f"{header}.{claims}".encode()
    private_key = serialization.load_pem_private_key(sa["private_key"].encode(), password=None)
    sig = private_key.sign(signing_input, padding.PKCS1v15(), hashes.SHA256())
    jwt = f"{header}.{claims}.{b64(sig)}"
    token_req = urllib.request.Request(
        "https://oauth2.googleapis.com/token",
        data=urllib.parse.urlencode({
            "grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer",
            "assertion": jwt,
        }).encode(),
    )
    with urllib.request.urlopen(token_req, timeout=10) as resp:
        token = json.loads(resp.read().decode())["access_token"]
    url = f"https://compute.googleapis.com/compute/v1/projects/{project_id}/regions/{region}/routers"
    req = urllib.request.Request(url, headers={"Authorization": f"Bearer {token}"})
    with urllib.request.urlopen(req, timeout=10) as resp:
        routers = json.loads(resp.read().decode()).get("items", [])
    for r in routers:
        r_net = (r.get("network") or "").rsplit("/", 1)[-1]
        if r_net != network_name:
            continue
        for nat in r.get("nats", []):
            if nat.get("sourceSubnetworkIpRangesToNat") == "ALL_SUBNETWORKS_ALL_IP_RANGES":
                print("true")
                sys.exit(0)
    print("false")
except Exception as exc:
    print(f"NAT check warning: {exc}", file=sys.stderr)
    print("false")
PYEOF
)"
      if [[ "$GCP_NAT_EXISTS" == "true" ]]; then
        echo "ℹ️ Cloud NAT (ALL_SUBNETWORKS_ALL_IP_RANGES) already exists in gcp/$GCP_NAT_REGION; reusing existing NAT."
        SEEN_GCP_NAT_REGIONS="${SEEN_GCP_NAT_REGIONS}${GCP_NAT_REGION} "
      else
        ENABLE_CLOUD_NAT="true"
        SEEN_GCP_NAT_REGIONS="${SEEN_GCP_NAT_REGIONS}${GCP_NAT_REGION} "
      fi
    fi
  fi

  PLACEMENT_SSH_PUB_KEY="$ANSIBLE_PUB_KEY"
  if [[ "$PROVIDER_MODULE" == "gcp" ]]; then
    PLACEMENT_SSH_PUB_KEY="$SSH_PUBLIC_KEY_CONTENT"
  fi

  jq -n \
    --arg cluster_id "$CLUSTER_ID" \
    --arg cluster_name "$CLUSTER_NAME" \
    --argjson placement_index "$i" \
    --argjson enable_cloud_nat "$ENABLE_CLOUD_NAT" \
    --argjson control_plane_count "$CP_COUNT" \
    --argjson worker_count "$WK_COUNT" \
    --argjson control_plane_index_offset "$CP_OFFSET" \
    --argjson worker_index_offset "$WK_OFFSET" \
    --arg region_code "$REGION_CODE" \
    --arg control_plane_instance_type "$CP_TYPE" \
    --arg worker_instance_type "$WK_TYPE" \
    --argjson disk_gb "$DISK_GB" \
    --arg ssh_user "$SSH_USER" \
    --arg ssh_public_key "$PLACEMENT_SSH_PUB_KEY" \
    --argjson enable_wireguard_firewall "$ENABLE_WG" \
    --argjson provider_config "$PROVIDER_CONFIG" \
    --argjson public_ip_nodes "$PUBLIC_IP_NODES" \
    --argjson control_plane_instance_types "$CP_TYPES_JSON" \
    --argjson worker_instance_types "$WK_TYPES_JSON" \
    '{
      cluster_id: $cluster_id,
      cluster_name: $cluster_name,
      placement_index: $placement_index,
      enable_cloud_nat: $enable_cloud_nat,
      control_plane_count: $control_plane_count,
      worker_count: $worker_count,
      control_plane_index_offset: $control_plane_index_offset,
      worker_index_offset: $worker_index_offset,
      region_code: $region_code,
      control_plane_instance_type: $control_plane_instance_type,
      worker_instance_type: $worker_instance_type,
      control_plane_instance_types: $control_plane_instance_types,
      worker_instance_types: $worker_instance_types,
      disk_gb: $disk_gb,
      ssh_user: $ssh_user,
      ssh_public_key: $ssh_public_key,
      enable_wireguard_firewall: $enable_wireguard_firewall,
      provider_config: $provider_config,
      public_ip_nodes: $public_ip_nodes
    }' > "$VARS_FILE"

  echo "--- [Placement $i] $PROVIDER_MODULE ($REGION_CODE) | CP=$CP_COUNT WK=$WK_COUNT | Backend=$TF_BACKEND_TYPE ---"
  BACKEND_OVERRIDE="$MODULE_DIR/backend_override.tf"
  rm -f "$BACKEND_OVERRIDE"
  if [[ "$TF_BACKEND_TYPE" == "gcs" && -n "$TF_BACKEND_GCS_BUCKET" ]]; then
    cat > "$BACKEND_OVERRIDE" <<EOF
terraform {
  backend "gcs" {
    bucket = "${TF_BACKEND_GCS_BUCKET}"
    prefix = "a8s-clusters/${CLUSTER_ID}/placement-${i}"
  }
}
EOF
  elif [[ "$TF_BACKEND_TYPE" == "pg" && -n "$TF_BACKEND_PG_CONN_STR" ]]; then
    cat > "$BACKEND_OVERRIDE" <<EOF
terraform {
  backend "pg" {
    conn_str    = "${TF_BACKEND_PG_CONN_STR}"
    schema_name = "tfstate_${PROVIDER_MODULE}"
  }
}
EOF
  fi

  "$TOFU_BIN" -chdir="$MODULE_DIR" init -reconfigure -input=false -no-color
  "$TOFU_BIN" -chdir="$MODULE_DIR" workspace select -or-create "$WORKSPACE"

  if [[ "$ACTION" == "destroy" ]]; then
    "$TOFU_BIN" -chdir="$MODULE_DIR" destroy -auto-approve -input=false -no-color -var-file="$VARS_FILE"
  else
    APPLY_LOG="$RUN_DIR/tofu-apply-${i}.log"
    set +e
    "$TOFU_BIN" -chdir="$MODULE_DIR" apply -auto-approve -input=false -no-color -var-file="$VARS_FILE" 2>&1 | tee "$APPLY_LOG"
    APPLY_EC=${PIPESTATUS[0]}
    set -e
    if [[ "$APPLY_EC" -ne 0 && "$PROVIDER_MODULE" == "gcp" ]] && grep -q "ALL_SUBNETWORKS_ALL_IP_RANGES exists" "$APPLY_LOG"; then
      echo "ℹ️ Existing Cloud NAT detected in gcp/${REGION_CODE}; reusing existing NAT and retrying placement ${i}..."
      jq '.enable_cloud_nat = false' "$VARS_FILE" > "${VARS_FILE}.tmp" && mv "${VARS_FILE}.tmp" "$VARS_FILE"
      "$TOFU_BIN" -chdir="$MODULE_DIR" apply -auto-approve -input=false -no-color -var-file="$VARS_FILE"
    elif [[ "$APPLY_EC" -ne 0 ]]; then
      exit "$APPLY_EC"
    fi
    rm -f "$APPLY_LOG"
    NODES_JSON="$("$TOFU_BIN" -chdir="$MODULE_DIR" output -json nodes 2>/dev/null || echo '[]')"
    jq -s '.[0] + .[1]' "$MERGED_NODES_FILE" <(echo "$NODES_JSON") > "$MERGED_NODES_FILE.tmp"
    mv "$MERGED_NODES_FILE.tmp" "$MERGED_NODES_FILE"
  fi
  rm -f "$BACKEND_OVERRIDE"

  CP_OFFSET=$((CP_OFFSET + CP_COUNT))
  WK_OFFSET=$((WK_OFFSET + WK_COUNT))
done

if [[ "$ACTION" == "destroy" ]]; then
  echo "✅ All placements destroyed cleanly for cluster $CLUSTER_ID."
  exit 0
fi

TOTAL_NODES="$(jq 'length' "$MERGED_NODES_FILE")"
if [[ "$TOTAL_NODES" -lt 1 ]]; then
  echo "ERROR: No nodes were produced by OpenTofu placements." >&2
  exit 1
fi

# Zero-Downtime Drain of any nodes removed during scale-down
if [[ "$ACTION" == "scale" && "$SEC_GRACEFUL_DRAIN" == "true" && -f "$RUN_DIR/prev_nodes.json" ]]; then
  REMOVED_JSON="$(jq -c -n --slurpfile prev "$RUN_DIR/prev_nodes.json" --slurpfile curr "$MERGED_NODES_FILE" \
    '($prev[0] | map(.name)) - ($curr[0] | map(.name))')"
  if [[ "$REMOVED_JSON" != "[]" && -f "$DRAIN_PLAYBOOK" ]]; then
    echo "--- Gracefully draining removed node(s): $REMOVED_JSON ---"
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -b \
      -i "$RUN_DIR/kubespray_inventory.ini" \
      "$DRAIN_PLAYBOOK" \
      -e "{\"drain_nodes\": $REMOVED_JSON}" || true
  fi
fi

# -----------------------------------------------------------------------------
# Step 2: Generate Per-Cluster WireGuard, Kubespray & K3s Inventories
# -----------------------------------------------------------------------------
WG_INVENTORY="$RUN_DIR/wireguard_hosts.ini"
KS_INVENTORY="$RUN_DIR/kubespray_inventory.ini"
K3S_INVENTORY="$RUN_DIR/k3s_inventory.ini"
WG_KEYS_DIR="$RUN_DIR/wg-keys"
mkdir -p "$WG_KEYS_DIR"

python3 - "$MERGED_NODES_FILE" "$WG_INVENTORY" "$KS_INVENTORY" "$K3S_INVENTORY" "$WIREGUARD_REQUIRED" "$ANSIBLE_SSH_KEY" <<'PYEOF'
import json, sys

nodes_file, wg_path, ks_path, k3s_path, wg_req_str, ssh_key = sys.argv[1:7]
use_wg = wg_req_str.lower() == "true"
with open(nodes_file) as f:
    nodes = json.load(f)

ssh_common = "-o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null -o ServerAliveInterval=30 -o ServerAliveCountMax=10 -o TCPKeepAlive=yes"

wg_lines = ["[wireguard]"]
ks_all = ["[all]"]
ks_cp = ["[kube_control_plane]"]
ks_etcd = ["[etcd]"]
ks_workers = ["[kube_node]"]

k3s_masters = ["[masters]"]
k3s_workers = ["[workers]"]
k3s_lbs = ["[loadbalancers]"]

# Smart Odd-etcd Quorum Guard:
# All Masters serve Control-Plane traffic (kube-apiserver, scheduler, controller-manager),
# while only the largest odd subset (1, 3, 5, 7) runs etcd voters.
# Prevents 2-vs-2 / 3-vs-3 split-brain ties AND satisfies Kubespray's odd-etcd preflight check
# without creating any extra VMs or blocking even master counts.
total_cp = sum(1 for n in nodes if n.get("role") == "control_plane")
odd_etcd_limit = total_cp if (total_cp % 2 == 1) else max(1, total_cp - 1)
cp_seen = 0

bastion_node = next((n for n in nodes if n.get("public_ip")), None)
bastion_ip = bastion_node.get("public_ip") if bastion_node else ""
bastion_user = (bastion_node.get("ssh_user") or "ubuntu") if bastion_node else "ubuntu"

for idx, n in enumerate(nodes):
    name = n["name"]
    ssh_host = n.get("public_ip") or n.get("private_ip")
    priv_ip = n.get("private_ip") or ssh_host
    pub_ip = n.get("public_ip") or ""
    behind_nat = bool(n.get("behind_nat", False)) or (not pub_ip)
    ssh_user = n.get("ssh_user") or "ubuntu"
    cloud = n.get("cloud") or "custom"
    wg_ip = f"10.200.0.{10 + idx}"

    host_ssh_extra = ""
    if not pub_ip and bastion_ip:
        proxy_cmd = (
            f"ssh -i {ssh_key} -o StrictHostKeyChecking=no -o UserKnownHostsFile=/dev/null "
            f"-W %h:%p {bastion_user}@{bastion_ip}"
        )
        host_ssh_extra = f" ansible_ssh_common_args='{ssh_common} -o ProxyCommand=\"{proxy_cmd}\"'"

    endpoint_part = f" wireguard_endpoint={pub_ip}" if (pub_ip and not behind_nat) else ""
    wg_lines.append(
        f"{name} ansible_host={ssh_host} ansible_user={ssh_user} "
        f"ansible_ssh_private_key_file={ssh_key} wireguard_ip={wg_ip} private_ip={priv_ip}"
        f"{endpoint_part} behind_nat={'true' if behind_nat else 'false'} cloud={cloud}{host_ssh_extra}"
    )

    cluster_ip = wg_ip if use_wg else priv_ip

    ks_line = (
        f"{name} ansible_host={ssh_host} ip={cluster_ip} access_ip={cluster_ip} "
        f"ansible_user={ssh_user} ansible_ssh_private_key_file={ssh_key}{host_ssh_extra}"
    )
    is_cp = n.get("role") == "control_plane"
    is_etcd_voter = False
    if is_cp:
        is_etcd_voter = cp_seen < odd_etcd_limit
        cp_seen += 1
        ks_cp.append(name)
        if is_etcd_voter:
            ks_line += f" etcd_member_name={name}"
            ks_etcd.append(name)
    ks_workers.append(name)
    ks_all.append(ks_line)

    k3s_line = (
        f"{name} ansible_host={ssh_host} k3s_node_ip={cluster_ip} k3s_public_ip={pub_ip} "
        f"ansible_user={ssh_user} ansible_ssh_private_key_file={ssh_key}{host_ssh_extra}"
    )
    if is_cp:
        k3s_line += f" k3s_disable_etcd={'false' if is_etcd_voter else 'true'}"
        k3s_masters.append(k3s_line)
    else:
        k3s_workers.append(k3s_line)

print(f"Control-Plane Masters: {total_cp} | Odd etcd Voters: {odd_etcd_limit} | Stateless API Masters: {max(0, total_cp - odd_etcd_limit)}")

with open(wg_path, "w") as f:
    f.write("\n".join(wg_lines) + f"\n\n[wireguard:vars]\nansible_ssh_common_args='{ssh_common}'\n")

ks_sections = [
    "\n".join(ks_all),
    "\n".join(ks_cp),
    "\n".join(ks_etcd),
    "\n".join(ks_workers),
    "[k8s_cluster:children]\nkube_control_plane\nkube_node",
    f"[all:vars]\nansible_python_interpreter=/usr/bin/python3\nansible_ssh_common_args='{ssh_common}'"
]
with open(ks_path, "w") as f:
    f.write("\n\n".join(ks_sections) + "\n")

flannel_iface = "wg0" if use_wg else ""
k3s_sections = [
    "\n".join(k3s_lbs),
    "\n".join(k3s_masters),
    "\n".join(k3s_workers),
    f"[all:vars]\nansible_python_interpreter=/usr/bin/python3\nansible_ssh_common_args='{ssh_common}'\nk3s_flannel_iface={flannel_iface}\nkeepalived_vip="
]
with open(k3s_path, "w") as f:
    f.write("\n\n".join(k3s_sections) + "\n")
PYEOF

echo "✅ Inventories generated in $RUN_DIR (nodes=$TOTAL_NODES, engine=$CLUSTER_ENGINE, wg=$WIREGUARD_REQUIRED)"

# -----------------------------------------------------------------------------
# Step 3: Wait for SSH on all newly created nodes
# -----------------------------------------------------------------------------
echo "--- Waiting for SSH readiness across $TOTAL_NODES node(s) ---"
ANSIBLE_HOST_KEY_CHECKING=False ansible all -i "$KS_INVENTORY" -m wait_for_connection -a "timeout=300 delay=5"

# -----------------------------------------------------------------------------
# Step 3.5: Enterprise CIS OS Hardening (when enabled by SecurityProfile)
# -----------------------------------------------------------------------------
if [[ "$SEC_CIS_HARDENING" == "true" && -f "$HARDENING_PLAYBOOK" ]]; then
  echo "--- Applying CIS OS & SSH Hardening ($SEC_PROFILE) ---"
  ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -b -i "$KS_INVENTORY" "$HARDENING_PLAYBOOK"
fi

# -----------------------------------------------------------------------------
# Step 4: Configure WireGuard Full-Mesh (HYBRID or Cross-Region Single Cloud)
# -----------------------------------------------------------------------------
if [[ "$WIREGUARD_REQUIRED" == "true" ]]; then
  echo "--- Deploying WireGuard Full-Mesh (PresharedKey=${SEC_WG_PSK}) ---"
  WG_EXTRA_ARGS=()
  if [[ -n "$WG_PSK" ]]; then
    WG_EXTRA_ARGS+=("-e" "wireguard_preshared_key=$WG_PSK")
  fi
  WG_INVENTORY="$WG_INVENTORY" WG_KEYS_DIR="$WG_KEYS_DIR" "$WIREGUARD_DIR/run-wireguard.sh" deploy "${WG_EXTRA_ARGS[@]}"
  WG_INVENTORY="$WG_INVENTORY" WG_KEYS_DIR="$WG_KEYS_DIR" "$WIREGUARD_DIR/run-wireguard.sh" verify
  echo "✅ WireGuard mesh verified."
else
  echo "--- Skipping WireGuard (co-located single-region VPC/LAN) ---"
fi

# -----------------------------------------------------------------------------
# Step 5: Deploy / Scale Cluster (K3S via k3s_setup OR K8S via Kubespray)
# -----------------------------------------------------------------------------
ACTIVE_INVENTORY="$KS_INVENTORY"

if [[ "$CLUSTER_ENGINE" == "K3S" ]]; then
  ACTIVE_INVENTORY="$K3S_INVENTORY"
  EFFECTIVE_K3S_VERSION="${K8S_VERSION:-v1.34.3+k3s1}"
  echo "--- Running Ansible k3s_setup ($EFFECTIVE_K3S_VERSION | secrets_enc=$SEC_SECRETS_ENC | local_ha_lb=$SEC_LOCAL_API_LB) ---"
  (
    cd "$K3S_SETUP_DIR"
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -b \
      -i "$K3S_INVENTORY" \
      site.yml \
      -e "k3s_version=$EFFECTIVE_K3S_VERSION" \
      -e "k3s_token=$K3S_TOKEN" \
      -e "k3s_secrets_encryption=$SEC_SECRETS_ENC" \
      -e "k3s_localhost_api_lb=$SEC_LOCAL_API_LB" \
      -e "k3s_etcd_s3_bucket=$ETCD_S3_BUCKET" \
      -e "k3s_etcd_s3_endpoint=$ETCD_S3_ENDPOINT" \
      -e "k3s_etcd_s3_access_key=$ETCD_S3_ACCESS_KEY" \
      -e "k3s_etcd_s3_secret_key=$ETCD_S3_SECRET_KEY"
  )
else
  PLAYBOOK="cluster.yml"
  if [[ "$ACTION" == "scale" ]]; then
    PLAYBOOK="scale.yml"
  fi

  EXTRA_K8S_ARGS=(
    "-e" "kube_encrypt_secret_data=$SEC_SECRETS_ENC"
    "-e" "loadbalancer_apiserver_localhost=$SEC_LOCAL_API_LB"
  )
  if [[ "$WIREGUARD_REQUIRED" == "true" ]]; then
    EXTRA_K8S_ARGS+=(
      "-e" "calico_ip_auto_method=interface=wg0"
      "-e" "calico_ipip_mode=Never"
      "-e" "calico_vxlan_mode=Always"
      "-e" "calico_veth_mtu=1350"
      "-e" "calico_mtu=1350"
    )
  fi
  if [[ -n "$K8S_VERSION" && "$K8S_VERSION" != *"+k3s"* ]]; then
    if grep -q "${K8S_VERSION#v}" "$KUBESPRAY_DIR/roles/kubespray-defaults/defaults/main/checksums.yml" "$KUBESPRAY_DIR/roles/download/defaults/main/checksums.yml" 2>/dev/null; then
      EXTRA_K8S_ARGS+=("-e" "kube_version=$K8S_VERSION")
    else
      echo "ℹ️ Requested kube_version '$K8S_VERSION' is not in this Kubespray release's checksums; using Kubespray's default supported kube_version."
    fi
  fi

  echo "--- Running Ansible Kubespray ($PLAYBOOK | secrets_enc=$SEC_SECRETS_ENC | local_ha_lb=$SEC_LOCAL_API_LB) ---"
  (
    cd "$KUBESPRAY_DIR"
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -b \
      -i "$KS_INVENTORY" \
      "$PLAYBOOK" \
      "${EXTRA_K8S_ARGS[@]}"
  )

  if [[ "$SEC_PROFILE" != "DEV" && -f "$ETCD_BACKUP_PLAYBOOK" ]]; then
    echo "--- Scheduling 6-hourly etcd snapshot backups ---"
    ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -b \
      -i "$KS_INVENTORY" \
      "$ETCD_BACKUP_PLAYBOOK" \
      -e "cluster_id=$CLUSTER_ID" \
      -e "etcd_s3_bucket=$ETCD_S3_BUCKET" \
      -e "etcd_s3_endpoint=$ETCD_S3_ENDPOINT" || true
  fi
fi

# -----------------------------------------------------------------------------
# Step 6: Install a8s-agent (triggers Auto-Bootstrap + Auto-ArgoCD in a8s-cluster)
# -----------------------------------------------------------------------------
if [[ -n "$AGENT_MANIFEST_URL" ]]; then
  echo "--- Registering $CLUSTER_ENGINE cluster with a8s-cluster (installing a8s-agent) ---"
  ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -b \
    -i "$ACTIVE_INVENTORY" \
    "$AGENT_PLAYBOOK" \
    -e "agent_manifest_url=$AGENT_MANIFEST_URL"
fi

echo "✅ $CLUSTER_ENGINE Cluster $CLUSTER_NAME ($CLUSTER_ID) provisioned successfully! [Profile: $SEC_PROFILE]"

if [[ "${A8S_EMIT_JOB_OUTPUT:-false}" == "true" && "$ACTION" != "destroy" ]]; then
  echo "===A8S_JOB_OUTPUT_BEGIN==="
  jq -n \
    --slurpfile nodes "$RUN_DIR/merged_nodes.json" \
    --arg sshKey "$(cat "$RUN_DIR/id_ed25519" 2>/dev/null || true)" \
    '{nodes: ($nodes[0] // []), sshPrivateKey: $sshKey}'
  echo "===A8S_JOB_OUTPUT_END==="
fi

# =============================================================================
# a8s-kubespray-runner — Cross-Platform Linux Runner Image (Windows Dev / K8s Jobs)
# Clones pinned upstream Kubespray into /opt/kubespray and installs Python 3.11 +
# Ansible + OpenTofu so a8s-provisioner-service never needs upstream Kubespray
# committed into Git.
#
# Build from core-services/a8s-provisioner-service/infra-kubespray:
#   docker build -f docker/kubespray-runner/Dockerfile -t a8s-kubespray-runner:latest .
# =============================================================================
FROM python:3.11-slim

ARG OPENTOFU_VERSION=1.9.0
ARG KUBESPRAY_VERSION=v2.26.0

RUN apt-get update && apt-get install -y --no-install-recommends \
      bash \
      ca-certificates \
      curl \
      git \
      jq \
      openssh-client \
      rsync \
      unzip \
    && rm -rf /var/lib/apt/lists/*

# Install OpenTofu binary
RUN curl -fsSL "https://github.com/opentofu/opentofu/releases/download/v${OPENTOFU_VERSION}/tofu_${OPENTOFU_VERSION}_linux_amd64.zip" -o /tmp/tofu.zip \
    && unzip -q /tmp/tofu.zip -d /usr/local/bin tofu \
    && chmod +x /usr/local/bin/tofu \
    && rm -f /tmp/tofu.zip

# Clone pinned Kubespray & install Python dependencies into /opt/kubespray-venv
RUN git clone --depth 1 --branch "${KUBESPRAY_VERSION}" https://github.com/kubernetes-sigs/kubespray.git /opt/kubespray \
    && python3 -m venv /opt/kubespray-venv \
    && /opt/kubespray-venv/bin/pip install --no-cache-dir --upgrade pip \
    && /opt/kubespray-venv/bin/pip install --no-cache-dir -r /opt/kubespray/requirements.txt

ENV PATH="/opt/kubespray-venv/bin:${PATH}"
ENV KUBESPRAY_DIR="/opt/kubespray"
ENV ANSIBLE_HOST_KEY_CHECKING=False
ENV ANSIBLE_LOCAL_TEMP=/tmp
ENV TMPDIR=/tmp

# Bake provisioning scripts, OpenTofu modules, and Ansible playbooks for Kubernetes Job mode
# (Local DOCKER mode overrides /workspace/terraform via host bind-mount)
COPY k8s_infrastructure /workspace/terraform/k8s_infrastructure
COPY k3s_setup /workspace/terraform/k3s_setup
COPY wiregurad /workspace/terraform/wiregurad
COPY ansible_kubespray_k8s /workspace/terraform/ansible_kubespray_k8s
RUN chmod +x /workspace/terraform/k8s_infrastructure/scripts/*.sh /workspace/terraform/wiregurad/*.sh

WORKDIR /workspace/terraform
ENTRYPOINT ["/bin/bash"]

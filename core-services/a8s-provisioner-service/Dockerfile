# =============================================================================
# Production Kubernetes Image for a8s-provisioner-service (NATIVE mode — NO DinD!)
# Bundles Java 21 + OpenTofu + Python 3.11 + Ansible + Kubespray + infra-modules
# + infra-kubespray in a single self-contained Linux container.
#
# Build from a8s-platform root after ./gradlew :core-services:a8s-provisioner-service:provisioner-main:bootJar:
#   docker build -f core-services/a8s-provisioner-service/Dockerfile -t a8s-provisioner-service:latest .
# =============================================================================
FROM eclipse-temurin:21-jre-jammy

ARG OPENTOFU_VERSION=1.9.0
ARG KUBESPRAY_VERSION=v2.26.0

RUN apt-get update && apt-get install -y --no-install-recommends \
      bash \
      ca-certificates \
      curl \
      git \
      jq \
      openssh-client \
      python3 \
      python3-pip \
      python3-venv \
      rsync \
      unzip \
    && rm -rf /var/lib/apt/lists/*

# Install OpenTofu binary
RUN curl -fsSL "https://github.com/opentofu/opentofu/releases/download/v${OPENTOFU_VERSION}/tofu_${OPENTOFU_VERSION}_linux_amd64.zip" -o /tmp/tofu.zip \
    && unzip -q /tmp/tofu.zip -d /usr/local/bin tofu \
    && chmod +x /usr/local/bin/tofu \
    && rm -f /tmp/tofu.zip

# Clone pinned Kubespray & install Ansible dependencies into /opt/kubespray-venv
RUN git clone --depth 1 --branch "${KUBESPRAY_VERSION}" https://github.com/kubernetes-sigs/kubespray.git /opt/kubespray \
    && python3 -m venv /opt/kubespray-venv \
    && /opt/kubespray-venv/bin/pip install --no-cache-dir --upgrade pip \
    && /opt/kubespray-venv/bin/pip install --no-cache-dir -r /opt/kubespray/requirements.txt

WORKDIR /app

COPY core-services/a8s-provisioner-service/infra-kubespray /app/infra-kubespray
COPY core-services/a8s-provisioner-service/provisioner-main/build/libs/*.jar /app/app.jar

RUN chmod +x /app/infra-kubespray/k8s_infrastructure/scripts/provision-cluster.sh \
             /app/infra-kubespray/wiregurad/run-wireguard.sh

ENV PATH="/opt/kubespray-venv/bin:${PATH}"
ENV KUBESPRAY_DIR="/opt/kubespray"
ENV A8S_OPENTOFU_BINARY="/usr/local/bin/tofu"
ENV A8S_KUBESPRAY_REPO_DIR="/app/infra-kubespray"
ENV A8S_ANSIBLE_RUNNER_MODE="NATIVE"
ENV A8S_PROVISIONER_WORK_DIR="/var/lib/a8s-provisioner"
ENV ANSIBLE_HOST_KEY_CHECKING=False

EXPOSE 20277
ENTRYPOINT ["java", "-jar", "/app/app.jar"]

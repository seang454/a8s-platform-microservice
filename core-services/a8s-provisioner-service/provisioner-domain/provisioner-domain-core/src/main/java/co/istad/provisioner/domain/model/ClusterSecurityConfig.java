package co.istad.provisioner.domain.model;

import co.istad.provisioner.domain.enums.SecurityProfile;

import java.util.ArrayList;
import java.util.List;

/**
 * Resolved Enterprise Security & High-Availability configuration passed to OpenTofu & Ansible.
 */
public record ClusterSecurityConfig(
        SecurityProfile profile,
        Boolean privateApiServer,
        List<String> allowedApiCidrs,
        List<String> allowedSshCidrs,
        Boolean secretsEncryption,
        Boolean localhostApiLoadBalancer,
        Boolean wireguardPresharedKey,
        Boolean osCisHardening,
        Boolean gracefulDrainOnScale
) {
    public ClusterSecurityConfig resolveWithDefaults(boolean isMultiMaster, boolean isHybrid) {
        SecurityProfile effectiveProfile = profile != null ? profile : SecurityProfile.PRODUCTION_HA;
        boolean defaultPrivateApi = effectiveProfile == SecurityProfile.ENTERPRISE;
        boolean defaultSecretsEnc = effectiveProfile != SecurityProfile.DEV;
        boolean defaultLocalLb = isMultiMaster || effectiveProfile != SecurityProfile.DEV;
        boolean defaultWgPsk = isHybrid && effectiveProfile != SecurityProfile.DEV;
        boolean defaultCis = effectiveProfile != SecurityProfile.DEV;
        boolean defaultDrain = effectiveProfile != SecurityProfile.DEV;

        return new ClusterSecurityConfig(
                effectiveProfile,
                privateApiServer != null ? privateApiServer : defaultPrivateApi,
                allowedApiCidrs != null ? allowedApiCidrs : List.of(),
                allowedSshCidrs != null ? allowedSshCidrs : List.of("0.0.0.0/0"),
                secretsEncryption != null ? secretsEncryption : defaultSecretsEnc,
                localhostApiLoadBalancer != null ? localhostApiLoadBalancer : defaultLocalLb,
                wireguardPresharedKey != null ? wireguardPresharedKey : defaultWgPsk,
                osCisHardening != null ? osCisHardening : defaultCis,
                gracefulDrainOnScale != null ? gracefulDrainOnScale : defaultDrain
        );
    }

    public List<String> summarizeFeatures() {
        List<String> features = new ArrayList<>();
        if (Boolean.TRUE.equals(privateApiServer)) {
            features.add("Private K8s API (6443 closed publicly — a8s-agent WSS only)");
        } else if (allowedApiCidrs != null && !allowedApiCidrs.isEmpty()) {
            features.add("Scoped K8s API CIDRs (" + String.join(", ", allowedApiCidrs) + ")");
        }
        if (Boolean.TRUE.equals(localhostApiLoadBalancer)) {
            features.add("Zero Master-1 SPOF (Localhost HA API Proxy 127.0.0.1:6443)");
        }
        if (Boolean.TRUE.equals(secretsEncryption)) {
            features.add("Kubernetes Secrets Encrypted at Rest (etcd)");
        }
        if (Boolean.TRUE.equals(wireguardPresharedKey)) {
            features.add("WireGuard Post-Quantum PresharedKey Mesh");
        }
        if (Boolean.TRUE.equals(osCisHardening)) {
            features.add("CIS OS Hardening (Key-only SSH, Unattended Security Patches)");
        }
        if (Boolean.TRUE.equals(gracefulDrainOnScale)) {
            features.add("Zero-Downtime Rolling Cordon & Drain on Scale");
        }
        return features;
    }
}

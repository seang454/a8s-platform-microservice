package co.istad.provisioner.domain.enums;

public enum SecurityProfile {
    /** Dev / Sandbox: 1 master, public API, fast setup. */
    DEV,
    /** Production HA: 3 masters, localhost HA API LB (zero Master-1 SPOF), encrypted etcd secrets, OS hardening, graceful drain. */
    PRODUCTION_HA,
    /** Enterprise Zero-Trust: Production HA + Private API (6443 closed publicly, a8s-agent WSS only), WireGuard PresharedKey, strict CIS hardening. */
    ENTERPRISE
}

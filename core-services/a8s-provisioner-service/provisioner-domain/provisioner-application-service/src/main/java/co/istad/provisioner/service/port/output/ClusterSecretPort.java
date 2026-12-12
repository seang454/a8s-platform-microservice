package co.istad.provisioner.service.port.output;

public interface ClusterSecretPort {
    String decrypt(String ciphertext);
}

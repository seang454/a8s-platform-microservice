package co.istad.dbaas.domain.valueobject;

import co.istad.a8scommoncore.domain.ValueObject;

public record DatabaseConnectionInfo(
    String host,
    int port,
    String databaseName,
    String adminUsername,
    String vaultSecretPath,
    boolean tlsEnabled
) implements ValueObject {}

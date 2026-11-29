package co.istad.notification.domain.valueobject;

import co.istad.a8scommoncore.domain.ValueObject;
import java.util.Objects;
import java.util.UUID;

public record Recipient(
    UUID userUuid,
    String email,
    String phoneNumber
) implements ValueObject {

    public Recipient {
        Objects.requireNonNull(userUuid, "Recipient user UUID must not be null");
    }
}

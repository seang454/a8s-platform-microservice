package org.springframework.data.util;

/**
 * Compatibility bridge for libraries (like Axon Framework) compiled against Spring Data 3.x
 * where TypeInformation was located in org.springframework.data.util.
 * In Spring Data 4.x / Spring Boot 4, TypeInformation was relocated to org.springframework.data.core.
 */
public interface TypeInformation<T> extends org.springframework.data.core.TypeInformation<T> {
}

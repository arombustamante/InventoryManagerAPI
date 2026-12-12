package com.arombustamante.inventorymanagerapi.security;

import org.springframework.security.core.AuthenticationException;

/**
 * Thrown when the Bearer token is expired, malformed or signed with another key.
 */
public class InvalidTokenException extends AuthenticationException {

    public InvalidTokenException(String message, Throwable cause) {
        super(message, cause);
    }

}

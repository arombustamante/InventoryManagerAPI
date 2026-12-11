package com.arombustamante.inventorymanagerapi.util;

import io.jsonwebtoken.Jwts;

import javax.crypto.SecretKey;
import java.util.Base64;

/**
 * Prints a new Base64-encoded HS256 key to use as the JWT_SECRET environment variable.
 */
public class KeyGenerator {

    public static void main(String[] args) {
        SecretKey key = Jwts.SIG.HS256.key().build();
        System.out.println(Base64.getEncoder().encodeToString(key.getEncoded()));
    }

}

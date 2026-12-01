package com.baaymor.noteshare;

import java.time.Instant;

/**
 * Note ephemère.
 *
 * @param id        identifiant opaque (UUID sans tirets)
 * @param content   contenu textuel
 * @param createdAt date de creation
 * @param expiresAt date d'expiration (null = pas d'expiration)
 */
public record Note(String id, String content, Instant createdAt, Instant expiresAt) {

    /**
     * Indique si la note est expiree a l'instant donne.
     *
     * @param now instant de reference
     * @return true si la note a depasse sa date d'expiration
     */
    public boolean isExpired(Instant now) {
        return expiresAt != null && now.isAfter(expiresAt);
    }
}

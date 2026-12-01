package com.baaymor.noteshare;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Corps de la requete de creation d'une note.
 *
 * @param content    contenu de la note (obligatoire)
 * @param ttlMinutes duree de vie en minutes (optionnelle)
 */
public record CreateNoteRequest(
        @NotBlank(message = "content est obligatoire")
        @Size(max = 10000, message = "content ne peut pas depasser 10000 caracteres")
        String content,

        @Positive(message = "ttlMinutes doit etre strictement positif")
        Integer ttlMinutes) {
}

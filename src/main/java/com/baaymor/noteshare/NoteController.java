package com.baaymor.noteshare;

import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import jakarta.validation.Valid;

/**
 * API REST de gestion des notes ephemères.
 */
@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    /**
     * Cree une note et renvoie son identifiant d'acces.
     *
     * @param request contenu et duree de vie
     * @return 201 avec l'identifiant et la date d'expiration
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateNoteRequest request) {
        Note note = noteService.create(request.content(), request.ttlMinutes());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(note.id())
                .toUri();
        return ResponseEntity.created(location)
                .body(Map.of(
                        "id", note.id(),
                        "expiresAt", note.expiresAt().toString()));
    }

    /**
     * Lit une note par son identifiant.
     *
     * @param id identifiant de la note
     * @return 200 avec la note, 404 si absente ou expiree
     */
    @GetMapping("/{id}")
    public ResponseEntity<Map<String, String>> read(@PathVariable String id) {
        return noteService.findById(id)
                .map(note -> ResponseEntity.ok(Map.of(
                        "id", note.id(),
                        "content", note.content(),
                        "createdAt", note.createdAt().toString(),
                        "expiresAt", note.expiresAt().toString())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * Supprime une note.
     *
     * @param id identifiant de la note
     * @return 204 si supprimee, 404 sinon
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        return noteService.delete(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}

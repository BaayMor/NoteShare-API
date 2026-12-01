package com.baaymor.noteshare;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Stockage en memoire des notes et metriques metier associees.
 *
 * <p>Les notes sont conservees dans une {@link ConcurrentHashMap} : le projet
 * reste volontairement sans base de donnees pour rester simple. Les metriques
 * exposees sur {@code /actuator/prometheus} servent de support au TP de
 * supervision.</p>
 */
@Service
public class NoteService {

    private static final Logger LOG = LoggerFactory.getLogger(NoteService.class);

    private final Map<String, Note> store = new ConcurrentHashMap<>();

    private final Counter createdCounter;
    private final Counter accessedOk;
    private final Counter accessedMissing;
    private final Counter accessedExpired;

    private final int defaultTtlMinutes;
    private final int maxContentLength;

    public NoteService(MeterRegistry registry,
                       @Value("${noteshare.default-ttl-minutes:60}") int defaultTtlMinutes,
                       @Value("${noteshare.max-content-length:10000}") int maxContentLength) {
        this.defaultTtlMinutes = defaultTtlMinutes;
        this.maxContentLength = maxContentLength;

        this.createdCounter = Counter.builder("noteshare.notes.creation")
                .description("Nombre de notes creees depuis le demarrage")
                .register(registry);
        this.accessedOk = Counter.builder("noteshare.notes.accessed")
                .description("Tentatives de lecture de notes")
                .tag("result", "ok")
                .register(registry);
        this.accessedMissing = Counter.builder("noteshare.notes.accessed")
                .tag("result", "missing")
                .register(registry);
        this.accessedExpired = Counter.builder("noteshare.notes.accessed")
                .tag("result", "expired")
                .register(registry);

        Gauge.builder("noteshare.notes.active", store, Map::size)
                .description("Nombre de notes actuellement en memoire")
                .register(registry);
    }

    /**
     * Cree une nouvelle note.
     *
     * @param content    contenu non vide
     * @param ttlMinutes duree de vie en minutes (null = valeur par defaut)
     * @return la note creee
     */
    public Note create(String content, Integer ttlMinutes) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Le contenu de la note ne peut pas etre vide");
        }
        if (content.length() > maxContentLength) {
            throw new IllegalArgumentException(
                    "Le contenu depasse la taille maximale de " + maxContentLength + " caracteres");
        }

        int ttl = (ttlMinutes == null || ttlMinutes <= 0) ? defaultTtlMinutes : ttlMinutes;
        Instant now = Instant.now();
        Note note = new Note(
                UUID.randomUUID().toString().replace("-", ""),
                content,
                now,
                now.plus(ttl, ChronoUnit.MINUTES));

        store.put(note.id(), note);
        createdCounter.increment();
        LOG.info("Note {} creee (expiration dans {} min)", note.id(), ttl);
        return note;
    }

    /**
     * Lit une note si elle existe et n'est pas expiree.
     *
     * @param id identifiant de la note
     * @return note presente et valide, sinon vide
     */
    public Optional<Note> findById(String id) {
        Note note = store.get(id);
        if (note == null) {
            accessedMissing.increment();
            return Optional.empty();
        }
        if (note.isExpired(Instant.now())) {
            store.remove(id);
            accessedExpired.increment();
            return Optional.empty();
        }
        accessedOk.increment();
        return Optional.of(note);
    }

    /**
     * Supprime une note.
     *
     * @param id identifiant de la note
     * @return true si une note a bien ete supprimee
     */
    public boolean delete(String id) {
        return store.remove(id) != null;
    }

    /**
     * Purge periodique des notes expirees (toutes les 60 secondes).
     */
    @Scheduled(fixedDelay = 60000)
    public void purgeExpired() {
        Instant now = Instant.now();
        int before = store.size();
        store.entrySet().removeIf(entry -> entry.getValue().isExpired(now));
        int purged = before - store.size();
        if (purged > 0) {
            LOG.info("Purge de {} note(s) expiree(s)", purged);
        }
    }

    /** @return nombre de notes en memoire (utilise par les tests) */
    public int size() {
        return store.size();
    }
}

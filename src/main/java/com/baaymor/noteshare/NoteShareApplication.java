package com.baaymor.noteshare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Point d'entree de l'API NoteShare.
 *
 * <p>NoteShare stocke des notes textuelles ephemères en memoire et les expose
 * par un identifiant opaque. Le projet sert de support aux TP DevSecOps :
 * build Maven, image Docker, pipeline CI/CD durci (Gitleaks, Trivy,
 * SonarCloud) et supervision Prometheus/Grafana.</p>
 */
@SpringBootApplication
@EnableScheduling
public class NoteShareApplication {

    public static void main(String[] args) {
        SpringApplication.run(NoteShareApplication.class, args);
    }
}

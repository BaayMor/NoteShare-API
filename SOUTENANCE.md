# Fiche de soutenance — NoteShare API

Document à garder ouvert pendant la présentation. Complète `PRESENTATION.md`.

---

## A. Démarrer le projet sur ton PC

### Méthode recommandée (une commande)

Ouvre PowerShell dans le dossier livré :

```powershell
cd "C:\Users\Dell\Documents\NoteShare-API"
.\scripts\start-demo.ps1
```

Le script fait, dans l'ordre :
1. vérifie que Docker Desktop tourne ;
2. démarre (ou relance) le conteneur `noteshare-api` sur le port **8080** avec la clé `demo-key` ;
3. lance `docker compose` dans `monitoring/` : **Prometheus 9090** et **Grafana 3001** ;
4. attend que `/actuator/health` réponde `UP` ;
5. ouvre Grafana dans le navigateur.

### Méthode manuelle (si le script est bloqué)

```powershell
docker run -d --name noteshare-api -p 8080:8080 -e NOTESHARE_API_KEY=demo-key morrseck/noteshare-api:latest
cd "C:\Users\Dell\Documents\NoteShare-API\monitoring"
docker compose up -d
```

### Vérifications avant de commencer

| À vérifier | Commande / URL | Résultat attendu |
|---|---|---|
| Conteneur | `docker ps` | `noteshare-api  Up (healthy)` |
| API | http://localhost:8080/actuator/health | `{"status":"UP"}` |
| Prometheus | http://localhost:9090/api/v1/targets | job `noteshare-api` = `up` |
| Grafana | http://localhost:3001 | login `admin` / `admin`, dashboard ouvert |

### Arrêt à la fin

```powershell
.\scripts\stop-demo.ps1
```

---

## B. Déroulé de la soutenance (10 à 12 minutes)

### 1. Introduction — 30 s (à dire)

> « J'ai réalisé NoteShare API : une API REST qui crée des notes éphémères. On obtient un
> identifiant opaque, la note s'autodétruit à l'expiration. J'ai choisi un sujet simple,
> sans base de données ni JWT, pour pouvoir me concentrer sur la chaîne DevSecOps : Git,
> Docker, analyse de sécurité et supervision. »

**Montre :** le README, la stack technique.

### 2. Architecture — 1 min (à dire)

> « Le client envoie une clé dans l'en-tête X-API-Key. Le filtre vérifie la clé avant le
> contrôleur. Le contrôleur appelle un service qui stocke les notes dans une ConcurrentHashMap
> et purge les notes expirées toutes les 60 secondes. Actuator expose les métriques Micrometer,
> Prometheus les collecte toutes les 5 secondes et Grafana les affiche. »

**Montre :** le schéma dans `PRESENTATION.md`, puis les 7 classes Java.

### 3. Démo API en direct — 2 min

**Montre :** la création, la lecture, le 401, le 404, puis `/actuator/prometheus`.

```powershell
$h = @{ "X-API-Key" = "demo-key"; "Content-Type" = "application/json" }
$note = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/notes -Headers $h -Body '{"content":"note de demo","ttlMinutes":5}'
$note.id
Invoke-RestMethod -Uri "http://localhost:8080/api/notes/$($note.id)" -Headers $h
```

Pour le 401 : appelle `POST /api/notes` **sans** l'en-tête → `401 Unauthorized`.
Pour le 404 : lis un identifiant inexistant → `404 Not Found`.

> « La comparaison de clé utilise `MessageDigest.isEqual`, une comparaison en temps constant :
> Elle empêche de deviner la clé octet par octet en mesurant le temps de réponse. »

### 4. Monitoring — 2 min

**Montre :** Grafana (`localhost:3001`), le dashboard **NoteShare API — Vue d'ensemble**.

> « Le dashboard est provisionné par le dépôt : aucune configuration manuelle. Il y a huit
> panneaux : notes créées, notes actives, requêtes par minute, erreurs 4xx/5xx, créations par
> minute, accès par résultat, latence p95 et mémoire JVM. Le panneau `result="missing"` est
> utile : une hausse peut signaler quelqu'un qui énumère les identifiants. »

### 5. Pipeline CI/CD — 3 min

**Montre :** https://github.com/BaayMor/NoteShare-API/actions (run vert), puis le graphe des 6 jobs dans `ci.yml`.

> « Six jobs : Gitleaks cherche les secrets, Maven compile et teste, SonarCloud fait l'analyse
> statique et impose le Quality Gate, Docker construit l'image et teste qu'elle répond, Trivy
> bloque si une CVE CRITICAL ou HIGH reste, et seulement alors l'image est publiée sur Docker Hub.
> Le push n'a lieu que sur main. »

**Montre :** le run rouge de la PR de démo https://github.com/BaayMor/NoteShare-API/pull/1/checks.

> « Sur la branche demo/v1-insecure, j'ai volontairement introduit une clé en dur et une image
> non patchée : Gitleaks et Trivy échouent, la PR ne peut pas être fusionnée. C'est la preuve que
> les barrières fonctionnent. main, elle, reste verte. »

### 6. Conclusion — 30 s

> « Ce que je retiens : un secret détecté doit être révoqué, pas seulement supprimé ; un checkpoint
> de sécurité doit bloquer la livraison ; et la supervision permet de voir ce qui se passe après
> le déploiement. »

---

## C. Q&A technique — réponses prêtes

### Général et choix de conception

**Q. Pourquoi ce sujet ?**
> C'est un « mini pastebin » : assez simple pour rester lisible, mais assez complet pour couvrir
> les quatre TP : une API, un build, une image Docker, une pipeline de sécurité et une supervision.

**Q. C'est quoi une note éphémère ?**
> Une note avec une durée de vie (TTL). À l'expiration elle n'est plus lisible et une tâche
> planifiée la supprime de la mémoire.

**Q. Pourquoi pas de base de données ?**
> Pour rester simple, comme demandé. Limite à assumer : les notes disparaissent au redémarrage
> et le stockage n'est pas partagé entre instances. En production, je passerais à Redis avec TTL.

**Q. Combien d'endpoints ?**
> Trois endpoints métier (`POST`, `GET`, `DELETE /api/notes`) + deux endpoints d'exploitation
> (`/actuator/health`, `/actuator/prometheus`).

**Q. Qu'as-tu appris ?**
> À automatiser les contrôles de sécurité dans la pipeline, à documenter les exceptions au lieu
> de les masquer, et à utiliser des métriques pour observer une application après déploiement.

**Q. As-tu été aidé par une IA ?**
> Oui, pour accélérer l'écriture et le débogage. J'ai vérifié chaque étape localement (build, tests,
> conteneurs, scans, pipeline) et je suis capable d'expliquer chaque ligne du projet.

### Spring Boot / API

**Q. Rôle de Spring Boot ici ?**
> Il fournit l'injection de dépendances, la configuration, le serveur Tomcat embarqué et Actuator.
> `@SpringBootApplication` démarre tout.

**Q. Différence entre `@Component` et `@RestController` ?**
> `@Component` enregistre un bean générique (le filtre, le service) ; `@RestController` est un
> `@Controller` + `@ResponseBody` : les retours sont directement sérialisés en JSON.

**Q. Pourquoi `ConcurrentHashMap` ?**
> Plusieurs requêtes peuvent créer/lire/supprimer en même temps : cette map est thread-safe sans
> verrou manuel.

**Q. Comment fonctionne le TTL ?**
> À la création je calcule `Instant.now().plus(ttl, MINUTES)`. À la lecture je compare la date
> courante ; une méthode `@Scheduled(fixedDelay = 60000)` purge périodiquement les notes expirées.

**Q. À quoi sert `@Valid` ?**
> À valider le corps JSON avant le contrôleur (contenu non vide, longueur max, TTL). Une violation
> renvoie 400 avec le détail des champs via `@RestControllerAdvice`.

**Q. Pourquoi un UUID sans tirets ?**
> C'est un identifiant opaque de 32 caractères hexadécimaux : difficile à deviner et facile à
> transmettre.

**Q. C'est quoi Actuator ?**
> Des endpoints d'exploitation : health pour l'orchestrateur, prometheus pour la supervision.

### Sécurité

**Q. Pourquoi une clé API plutôt qu'un JWT ?**
> Il n'y a pas d'utilisateurs ni de rôles ici : une clé partagée suffit et reste beaucoup plus
> simple. Un JWT serait justifié avec une authentification multi-utilisateurs.

**Q. Où est stockée la clé ?**
> Nulle part dans le code : `application.properties` lit `${NOTESHARE_API_KEY}`, fournie par
> l'environnement local ou par un secret GitHub Actions.

**Q. Qu'est-ce qu'une attaque par timing ?**
> Si la comparaison s'arrête au premier octet différent, le temps de réponse révèle combien
> d'octets sont corrects. `MessageDigest.isEqual` compare en temps constant.

**Q. Quelles failles as-tu introduites dans la branche démo ?**
> Une clé écrite en dur dans `ApiKeyFilter` et une image de base Alpine 3.20 sans mise à jour
> des paquets. Résultat : Gitleaks et Trivy échouent.

**Q. Que s'est-il passé avec GitHub Push Protection ?**
> GitHub a refusé mon premier push (`GH013`) parce que la clé ressemblait à une vraie clé Stripe.
> C'est une barrière côté plateforme, en plus de Gitleaks côté CI.

**Q. Que faire si un secret est réellement commité ?**
> 1) révoquer/rotationner le secret ; 2) réécrire l'historique (`git filter-repo` ou BFG) ;
> 3) forcer le push ; 4) vérifier les logs d'utilisation. Supprimer la ligne dans un commit
> suivant ne suffit pas car l'historique garde le secret.

**Q. Pourquoi l'utilisateur `app` dans le Dockerfile ?**
> Si un attaquant prend le contrôle du processus, il n'a pas les droits root dans le conteneur.

### Docker

**Q. C'est quoi un build multi-stage ?**
> Une première étape avec Maven (beaucoup d'outils) compile ; la seconde ne copie que le jar
> dans une image JRE minimale. Résultat : une image plus petite et avec moins de surface d'attaque.

**Q. Pourquoi `apk upgrade` ?**
> L'image Alpine de base contient des paquets (openssl, musl, zlib) qui peuvent avoir des CVE.
> La mise à jour les corrige.

**Q. Pourquoi un HEALTHCHECK ?**
> Un conteneur « Up » ne garantit pas que l'application répond. Le healthcheck interroge
> `/actuator/health`, donc il détecte une API bloquée.

**Q. Taille de l'image ?**
> Environ 101 Mo compressée sur Docker Hub.

**Q. Différence entre `:latest` et `:sha` ?**
> `:latest` suit la dernière version ; `:<sha>` pointe vers un commit précis : traçabilité et
> possiblité de revenir en arrière.

**Q. Pourquoi `host.docker.internal` dans Prometheus ?**
> Prometheus tourne dans Docker alors que l'API tourne sur l'hôte (ou dans un autre conteneur).
> `extra_hosts: host-gateway` rend ce nom résolvable, y compris sous Linux.

### GitHub Actions

**Q. Pourquoi six jobs séparés ?**
> Ils sont visibles séparément, s'exécutent en parallèle quand c'est possible, et on voit
> immédiatement quelle barrière a échoué.

**Q. À quoi servent `needs` et `if` ?**
> `needs` construit le graphe de dépendances ; `if` empêche le push Docker Hub hors de `main`.

**Q. Quels secrets as-tu créés ?**
> `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `SONAR_TOKEN`, `SONAR_ORGANIZATION`,
> `SONAR_PROJECT_KEY`. `GITHUB_TOKEN` est fourni automatiquement.

**Q. Une erreur que tu as rencontrée dans la CI ?**
> `if:` au niveau d'un job utilisait le contexte `env`, refusé par GitHub. J'ai déplacé la
> condition au niveau de l'étape. J'ai aussi corrigé des versions d'actions invalides.

**Q. Que contiennent les artifacts ?**
> Les rapports SARIF de Gitleaks et Trivy (exploitables par GitHub Code Scanning) et les
> rapports de tests Maven.

### Gitleaks

**Q. Comment Gitleaks détecte un secret ?**
> Par expressions régulières (forme des tokens) et par entropie (une chaîne aléatoire longue
> dans une variable nommée `key` ou `token`). Il scanne aussi l'historique Git.

**Q. Qu'est-ce qu'un faux positif ?**
> Une ligne de documentation ou de CI qui ressemble à un secret. Je les ai listées dans
> `.gitleaksignore` avec le commit, le fichier, la règle et la ligne, accompagnées d'un commentaire.

**Q. Différence de portée entre push et PR ?**
> En push, l'action ne scanne que le ou les commits poussés ; en PR, elle scanne tout l'écart
> entre la base et la tête (`base...head`). C'est pour ça que la démo passe par une PR.

**Q. Différence avec Push Protection ?**
> Gitleaks est un contrôle CI décidé par le projet ; Push Protection est un contrôle imposé par
> GitHub au moment du push. Les deux ont bloqué des versions différentes de ma démo.

### Trivy

**Q. Que scanne Trivy ici ?**
> Le système de l'image (Alpine) et les bibliothèques Java embarquées dans le jar.

**Q. Pourquoi seulement CRITICAL et HIGH ?**
> Pour bloquer sur le risque majeur sans noyer l'équipe sous des centaines de LOW/MEDIUM.

**Q. À quoi sert `ignore-unfixed` ?**
> À ne pas bloquer sur une CVE pour laquelle aucun correctif n'existe encore.

**Q. Pourquoi un `.trivyignore` ?**
> Deux CVE Spring n'ont de correctif que dans la version 7 (Spring Boot 4). Comme l'application
> n'utilise pas les vues XSLT/SSE concernées, j'ai documenté une acceptation de risque, avec
> une action de suivi (migration).

**Q. Comment es-tu passé de ~15 CVE à 0 ?**
> Montée de Spring Boot, surcharge des versions Spring Framework/Tomcat/Jackson/Micrometer,
> puis `apk upgrade` dans l'image. Le reste a été traité par les exceptions justifiées.

### SonarCloud

**Q. Qu'est-ce que le SAST ?**
> Static Application Security Testing : analyse du code source sans l'exécuter, pour trouver
> bugs, code smells et vulnerabilities.

**Q. C'est quoi le Quality Gate ?**
> Un ensemble de conditions (fiabilité, sécurité, maintenabilité, hotspots revus) qui déterminent
> si la qualité est acceptable. Ici il est `OK`.

**Q. Quels résultats ?**
> 0 bug, 0 vulnérabilité, 0 code smell, 0 % de duplication, 80,3 % de couverture de lignes.

**Q. Pourquoi l'analyse automatique posait problème ?**
> SonarCloud activait l'*Automatic Analysis* sur chaque push, ce qui interdit toute analyse CI
> (le scanner s'arrêtait avec le code 3). Je l'ai désactivée dans Administration → Analysis Method.

**Q. Comment la couverture arrive-t-elle dans Sonar ?**
> JaCoCo produit `jacoco.xml`, et le scanner reçoit
> `-Dsonar.coverage.jacoco.xmlReportPaths=...`.

### Monitoring

**Q. Différence entre Counter et Gauge ?**
> Un Counter ne fait qu'augmenter (notes créées) ; une Gauge peut monter et descendre (notes
> actives).

**Q. Pourquoi le métrique s'appelle `_creation_total` et pas `_created_total` ?**
> Micrometer réserve le suffixe `_created` pour les horodatages OpenMetrics et le retire du nom.

**Q. Prometheus tire ou pousse ?**
> Il tire (`pull`) : il interroge `/actuator/prometheus` toutes les 5 secondes.

**Q. Pourquoi Grafana sur 3001 ?**
> Le port 3000 n'est pas exposé dans le compose ; j'ai choisi 3001 et documenté la correction.

**Q. Le dashboard est-il fait à la main ?**
> Non : datasource, dossier et dashboard sont versionnés dans `monitoring/grafana/`, donc
> recreés automatiquement à chaque `docker compose up`.

### Git et méthode

**Q. Pourquoi plusieurs petits commits ?**
> Pour que l'historique raconte l'ordre logique : socle, tests, Dockerfile, CI, monitoring, docs.

**Q. Pourquoi une branche `demo/v1-insecure` ?**
> Pour produire les captures « pipeline rouge » sans polluer `main`.

**Q. Pourquoi `fetch-depth: 0` dans le checkout ?**
> Pour que Gitleaks ait tout l'historique à scanner.

**Q. Que faire si je dois reprendre le projet ?**
> `git clone`, `.\scripts\start-demo.ps1`, puis lire `PRESENTATION.md` et ce document.

---

## D. Dépannage en direct devant la dame

| Problème | Réaction |
|---|---|
| Le dashboard Grafana est vide | Générer une note (commande ci-dessus), attendre 10–15 s, ou `docker compose restart prometheus` |
| `401` sur une requête | Oubli de l'en-tête `X-API-Key` : ajouter `-Headers $h` |
| Port 8080 occupé | `docker rm -f noteshare-api`, puis relancer le script |
| La cible Prometheus est `DOWN` | L'API n'est pas démarrée : `.\scripts\start-demo.ps1` |
| Mot de passe Grafana refusé | `admin` / `admin` (compose) |
| Le navigateur ouvre une vieille page | Actualiser ; le dashboard provisionné s'appelle *NoteShare API — Vue d'ensemble* |

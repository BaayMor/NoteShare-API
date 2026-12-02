# NoteShare API

API REST de **notes textuelles éphémères** : on crée une note, on obtient un identifiant
opaque pour la relire, et elle disparaît d'elle-même à l'expiration.

Le projet sert de support aux TP DevSecOps : versionnement Git, build Maven, image Docker,
pipeline CI/CD sécurisé (Gitleaks, Trivy, SonarCloud) et supervision Prometheus/Grafana.

![CI/CD](https://github.com/BaayMor/NoteShare-API/actions/workflows/ci.yml/badge.svg)

---

## Sommaire

1. [Stack technique](#stack-technique)
2. [Démarrage rapide](#démarrage-rapide)
3. [API](#api)
4. [Métriques et supervision](#métriques-et-supervision)
5. [Pipeline CI/CD](#pipeline-cicd)
6. [Secrets GitHub à configurer](#secrets-github-à-configurer)
7. [Démonstration TP2 : branche `demo/v1-insecure`](#démonstration-tp2--branche-demov1-insecure)
8. [Réponses aux questions des comptes rendus](#réponses-aux-questions-des-comptes-rendus)
9. [Arborescence](#arborescence)

---

## Stack technique

| Élément | Version |
|---|---|
| Java | 21 |
| Spring Boot | 3.5.14 |
| Build | Maven (wrapper-less, `mvn`) |
| Image de base runtime | `eclipse-temurin:21-jre-alpine` |
| Supervision | Actuator + Micrometer + Prometheus + Grafana |
| CI/CD | GitHub Actions |

---

## Démarrage rapide

> 🎤 **Pour présenter le projet** : [`PRESENTATION.md`](PRESENTATION.md) (démo guidée) et
> [`SOUTENANCE.md`](SOUTENANCE.md) (script oral + Q&A technique).
> Scripts : `scripts/start-demo.ps1` / `scripts/stop-demo.ps1` (démarrage complet en une commande).

### En local

```bash
mvn clean package
NOTESHARE_API_KEY=dev-key java -jar target/noteshare-api-1.0.0.jar
```

Sous PowerShell :

```powershell
$env:NOTESHARE_API_KEY="dev-key"; java -jar target\noteshare-api-1.0.0.jar
```

L'API répond sur `http://localhost:8080`.

### Avec Docker

```bash
docker build -t morrseck/noteshare-api:local .
docker run -p 8080:8080 -e NOTESHARE_API_KEY=dev-key morrseck/noteshare-api:local
```

### Tests

```bash
mvn test
```

---

## API

Toutes les routes `/api/**` exigent l'en-tête `X-API-Key`.

### Créer une note

```bash
curl -X POST http://localhost:8080/api/notes \
  -H 'Content-Type: application/json' \
  -H 'X-API-Key: dev-key' \
  -d '{"content":"mon secret","ttlMinutes":10}'
```

```json
{ "id": "e8d12e15a583403c8f6d2272df94ae38", "expiresAt": "2026-12-01T19:53:32.341426Z" }
```

### Lire une note

```bash
curl http://localhost:8080/api/notes/e8d12e15a583403c8f6d2272df94ae38 -H 'X-API-Key: dev-key'
```

### Supprimer une note

```bash
curl -X DELETE http://localhost:8080/api/notes/e8d12e15a583403c8f6d2272df94ae38 -H 'X-API-Key: dev-key'
```

| Code | Signification |
|---|---|
| `201` | note créée |
| `200` | note lue |
| `204` | note supprimée |
| `400` | contenu vide ou trop long, `ttlMinutes` invalide |
| `401` | en-tête `X-API-Key` absent ou incorrect |
| `404` | note inconnue ou expirée |

---

## Métriques et supervision

Endpoints Actuator :

- `GET /actuator/health`
- `GET /actuator/prometheus`

Métriques métier exposées (`noteshare_*`) :

| Métrique | Type | Sens |
|---|---|---|
| `noteshare_notes_creation_total` | counter | notes créées |
| `noteshare_notes_accessed_total{result="ok\|missing\|expired"}` | counter | tentatives de lecture |
| `noteshare_notes_active` | gauge | notes présentes en mémoire |

> Le compteur s'appelle `_creation_total` et non `_created_total` : Micrometer réserve le
> suffixe `_created` (horodatage OpenMetrics) et le supprime du nom exposé.

### Lancer Prometheus + Grafana

```bash
cd monitoring
docker compose up -d
```

| Service | URL | Identifiants |
|---|---|---|
| Prometheus | http://localhost:9090 | — |
| Grafana | **http://localhost:3001** | `admin` / `admin` |

> Le port 3001 est celui du `docker-compose.yml` (`3001:3000`). Certains énoncés indiquent
> 3000 : c'est une coquille, le port 3000 n'est pas exposé.

### Dashboard prêt à l'emploi

Grafana est **provisionné automatiquement** : aucune manipulation manuelle.

- Datasource `Prometheus` (uid `prometheus`, URL `http://prometheus:9090`) déclarée dans
  `monitoring/grafana/provisioning/datasources/prometheus.yml`
- Dashboard **« NoteShare API — Vue d'ensemble »** (uid `noteshare-overview`) chargé depuis
  `monitoring/grafana/dashboards/noteshare.json`, dans le dossier **NoteShare**
- Il s'ouvre directement après connexion (`GF_DASHBOARDS_DEFAULT_HOME_DASHBOARD_PATH`)

| Panneau | Requête PromQL |
|---|---|
| Notes créées (total) | `sum(noteshare_notes_creation_total)` |
| Notes actives | `sum(noteshare_notes_active)` |
| Requêtes HTTP / min | `sum(rate(http_server_requests_seconds_count[5m])) * 60` |
| Réponses 4xx/5xx / min | `sum(rate(http_server_requests_seconds_count{status=~"4..\|5.."}[5m])) * 60` |
| Créations / min | `sum(rate(noteshare_notes_creation_total[$__rate_interval])) * 60` |
| Accès / min par résultat | `sum by (result) (rate(noteshare_notes_accessed_total[$__rate_interval])) * 60` |
| Latence HTTP p95 | `histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket[5m]))) * 1000` |
| Mémoire JVM (heap) | `sum(jvm_memory_used_bytes{area="heap"}) / 1024 / 1024` |

Un panneau utile pour le rapport (détection d'énumération d'identifiants) :

```promql
sum(rate(noteshare_notes_accessed_total{result="missing"}[5m]))
```

Vérification rapide du provisioning :

```bash
curl http://localhost:9090/api/v1/targets   # job noteshare-api = "up"
```

Le dashboard est aussi consultable directement (after login Grafana) :
`http://localhost:3001/api/dashboards/uid/noteshare-overview`.

---

## Pipeline CI/CD

Fichier : `.github/workflows/ci.yml`

| # | Job | Outil | Rôle | Bloque le pipeline ? |
|---|---|---|---|---|
| 1 | `secrets-scan` | **Gitleaks** | détecte les secrets dans le code et l'historique | oui |
| 2 | `build` | Maven | compile + tests + couverture JaCoCo | oui |
| 3 | `sonar` | **SonarCloud** | qualité et sécurité du code (SAST) | oui (Quality Gate) |
| 4 | `docker` | Docker | construit l'image et vérifie que l'API répond | oui |
| 5 | `trivy` | **Trivy** | CVE `CRITICAL`/`HIGH` de l'image | oui |
| 6 | `push` | Docker Hub | publie `:latest` et `:<sha>` (branche `main` seulement) | — |

Artifacts produits : `gitleaks-report` (`results.sarif`), `surefire-reports`,
`trivy-report` (`trivy-results.sarif`).

### Résultats mesurés sur `main`

| Indicateur | Valeur |
|---|---|
| Jobs | **6/6 verts** |
| Tests unitaires | 5/5 |
| Couverture (SonarCloud) | 80,3 % des lignes, 59,4 % des branches |
| Quality Gate | **OK** |
| Bugs / vulnérabilités / code smells | 0 / 0 / 0 |
| Duplication | 0,0 % |
| Vulnérabilités image (Trivy) | 0 |
| Image Docker publiée | `morrseck/noteshare-api:latest` (~101 Mo compressée) |

### Résultats de la démonstration TP2 (PR `demo/v1-insecure` → `main`)

| Job | Résultat | Cause |
|---|---|---|
| **Gitleaks** | ❌ | clé `api_key` en dur (`generic-api-key`) |
| Build & Test | ✅ | le code compile et les tests passent |
| SonarCloud | ✅ | analyse de la PR |
| Docker | ✅ | l'image démarre et répond |
| **Trivy** | ❌ | CVE `CRITICAL`/`HIGH` dans l'image de base non patchée |
| Push Docker Hub | ⏭️ | jamais publié depuis une PR |

Le job `sonar` est ignoré automatiquement si `SONAR_TOKEN` n'est pas défini.

> ⚠️ **SonarCloud : désactiver l'analyse automatique.** Sur un projet GitHub, SonarCloud
> active par défaut l'*Automatic Analysis*. Elle entre en conflit avec l'analyse CI
> (le scanner s'arrête avec le code de sortie 3). Une seule fois, dans
> **Administration → Analysis Method**, passe **Automatic Analysis** sur *OFF*.
> Sans cela, le job `sonar` échoue volontairement avec un message explicite.

---

## Secrets GitHub à configurer

**Settings → Secrets and variables → Actions → New repository secret**

| Secret | Valeur | Où l'obtenir |
|---|---|---|
| `DOCKERHUB_USERNAME` | `morrseck` | ton compte Docker Hub |
| `DOCKERHUB_TOKEN` | jeton d'accès | Docker Hub → Account settings → **Personal access tokens** → *Generate new token* (scope *Read & Write*) |
| `SONAR_TOKEN` | jeton SonarCloud | sonarcloud.io → avatar → **My Account → Security** → *Generate tokens* |
| `SONAR_ORGANIZATION` | slug de l'organisation | sonarcloud.io → organisation → *Organization settings* |
| `SONAR_PROJECT_KEY` | clé du projet | sonarcloud.io → projet → *Project Information → Key* (souvent `BaayMor_NoteShare-API`) |

`GITHUB_TOKEN` est fourni automatiquement par GitHub : rien à créer.

> ⚠️ **Prérequis SonarCloud** : le projet doit être importé sur sonarcloud.io **et**
> l'analyse automatique désactivée (*Administration → Analysis Method → Automatic Analysis : OFF*).

> ⚠️ Si tu pousses avec un **Personal Access Token** (et non GitHub Desktop / VS Code),
> il doit avoir le scope **`workflow`**, sinon GitHub refuse tout commit contenant
> `.github/workflows/`.

---

## Démonstration TP2 : branche `demo/v1-insecure`

La branche `demo/v1-insecure` contient **volontairement** deux failles pédagogiques :

1. une clé `api_key` à haute entropie écrite en dur dans `ApiKeyFilter` (clé « de
   secours » qui contourne la configuration) → **Gitleaks échoue** ;
2. un `Dockerfile` basé sur `eclipse-temurin:21-jre-alpine-3.20` sans `apk upgrade`
   (image non patchée) → **Trivy remonte des CVE `HIGH` et `CRITICAL`**.

Elle sert à produire les captures « pipeline rouge » demandées dans les comptes rendus.
La branche `main`, elle, reste propre et doit rester verte.

### Pourquoi le pipeline reste rouge après suppression de la ligne ?

Gitleaks analyse **tout l'historique Git** (`fetch-depth: 0`), pas seulement l'état actuel.
Supprimer la ligne dans un nouveau commit ne retire pas le secret des commits précédents.
Il faut :

1. **révoquer** le secret (le considérer comme compromis) ;
2. réécrire l'historique (`git filter-repo` ou BFG Repo-Cleaner) puis forcer le push ;
3. ou repartir d'une branche propre — c'est le choix fait ici avec `main`.

---

## Réponses aux questions des comptes rendus

### TP2 — Gitleaks

**Que fait Gitleaks ?**
Il parcourt le code et l'historique Git à la recherche de motifs de secrets (clés d'API,
tokens GitHub, mots de passe, clés privées) via des expressions régulières et des règles
d'entropie. Il échoue le build avant même que le secret ne soit publié.

**Pourquoi le pipeline a-t-il échoué ?**
La branche `demo/v1-insecure` contient une clé `api_key` écrite en dur (mot-clé + valeur à
haute entropie). Gitleaks la classe `generic-api-key`, `secrets-scan` renvoie un code de
sortie non nul et la Pull Request ne peut pas être fusionnée.

> ℹ️ **Portée du scan.** En mode `push`, `gitleaks-action` ne scanne que les commits poussés
> (`before..after`) ; en mode PR, il scanne `base...head`. Un scan de tout l'historique se
> fait en local avec `gitleaks detect --source . --log-opts=--all`.
>
> ℹ️ **GitHub Push Protection.** Une première version de la démo utilisait une clé au format
> Stripe (`sk_live_…`) : GitHub a refusé le push (`GH013`) avant même le pipeline. C'est la
> deuxième barrière, côté plateforme, en complément de Gitleaks côté CI.

**Quels problèmes Gitleaks empêche-t-il ?**
La fuite d'identifiants dans un dépôt (public ou privé) : clés cloud, tokens CI, mots de
passe de base, certificats. C'est l'une des premières causes de compromission.

**Que montre le rapport `results.sarif` ?**
Pour chaque secret : la règle déclenchée, le fichier, la ligne, le commit et l'extrait
masqué. Il est exploitable par GitHub Code Scanning.

**Que faire si un secret est détecté ?** Révoquer/rotationner immédiatement, réécrire
l'historique, ajouter une règle d'ignore justifiée si c'est un faux positif, et vérifier
les logs d'utilisation du secret.

### TP2 — Trivy

**Que vérifie l'étape Docker ?**
Que l'image construite démarre réellement et répond : `docker run`, attente, puis appel
HTTP sur `/actuator/health` et `POST /api/notes`. Un build Maven vert ne garantit pas que
le conteneur fonctionne (port, variables d'environnement, chemin du jar).

**Pourquoi tester localement avant le push ?**
Pour ne pas publier sur Docker Hub une image cassée ou vulnérable, et pour garder le
registre propre (les images publiques sont consommées par d'autres).

**Paramètres Trivy :**

| Paramètre | Effet |
|---|---|
| `image-ref` | image analysée |
| `format` | `table` (lisible en log) ou `sarif`/`json` (exploitable) |
| `severity` | `CRITICAL,HIGH` : on ne bloque que le risque majeur |
| `exit-code: '1'` | transforme les findings en échec de job |
| `ignore-unfixed` | ignore les CVE sans correctif disponible (évite un pipeline bloqué) |
| `vuln-type` | `os,library` : paquets système + dépendances |

### TP3 — SonarCloud

**Rôle de SonarCloud dans une pipeline DevSecOps ?**
Analyse statique (SAST) de la qualité et de la sécurité : bugs, code smells, vulnérabilités,
duplication, couverture de tests. Combiné à Gitleaks (secrets) et Trivy (dépendances et
image), il couvre trois couches différentes de la sécurité.

**Règles à ajouter au Quality Gate** (proposition argumentée) :

- 0 vulnérabilité et 0 *security hotspot* non revu ;
- 0 bug bloquant/critique (`Reliability = A`) ;
- couverture de code sur le nouveau code ≥ 80 % ;
- duplication sur le nouveau code ≤ 3 % ;
- `Maintainability = A` ;
- revue obligatoire de tout *security hotspot* avant merge.

**Différence Trivy / Gitleaks / SonarCloud :**

| Outil | Cible | Nature de l'analyse |
|---|---|---|
| **Gitleaks** | code + historique Git | secrets et identifiants en clair |
| **Trivy** | image Docker, dépendances, IaC | vulnérabilités connues (CVE) |
| **SonarCloud** | code source | qualité, bugs, vulnérabilités, couverture |

---

## Arborescence

```
NoteShare-API/
├── .gitleaksignore                # faux positifs documentes
├── PRESENTATION.md                # guide de demonstration
├── SOUTENANCE.md                 # script oral + Q&A technique
├── scripts/
│   ├── start-demo.ps1             # API + Prometheus + Grafana
│   └── stop-demo.ps1
├── .github/workflows/ci.yml     # pipeline 6 jobs
├── monitoring/
│   ├── docker-compose.yml       # Prometheus 9090 + Grafana 3001
│   ├── prometheus.yml           # scrape /actuator/prometheus
│   └── grafana/
│       ├── provisioning/
│       │   ├── datasources/prometheus.yml
│       │   └── dashboards/dashboards.yml
│       └── dashboards/noteshare.json  # 8 panneaux prêts à l'emploi
├── src/main/java/com/baaymor/noteshare/
│   ├── NoteShareApplication.java
│   ├── Note.java
│   ├── NoteService.java         # stockage + métriques Micrometer
│   ├── NoteController.java
│   ├── CreateNoteRequest.java
│   ├── GlobalExceptionHandler.java
│   └── ApiKeyFilter.java        # auth X-API-Key, comparaison temps constant
├── src/main/resources/application.properties
├── src/test/java/.../NoteControllerTest.java
├── Dockerfile                   # multi-stage, utilisateur non-root
└── pom.xml
```

---

## Nettoyage

```bash
docker rm -f noteshare-test
cd monitoring && docker compose down
```

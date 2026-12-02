# NoteShare API — Guide de présentation

Support de présentation des TP DevSecOps. Le projet est une **API REST de notes
éphémères** : on crée une note, on obtient un identifiant opaque, et elle disparaît
 automatiquement à l'expiration. Aucune base de données : tout est en mémoire.

## 1. Pitch en 30 secondes

> « J'ai construit une petite API Spring Boot sécurisée, containerisée, puis une
> pipeline GitHub Actions qui vérifie les secrets (Gitleaks), compile et teste
> (Maven/JaCoCo), analyse la qualité (SonarCloud), construit l'image Docker,
> scanne les CVE (Trivy) et ne publie sur Docker Hub que si tout est vert.
> Enfin, Prometheus et Grafana supervisent l'API en temps réel. »

## 2. Architecture

```
   Utilisateur / client HTTP
            │  X-API-Key
            ▼
   ┌──────────────────────────────────────┐
   │  NoteShare API  (Spring Boot 3.5.14) │
   │  ApiKeyFilter → NoteController        │
   │  NoteService (ConcurrentHashMap + TTL)│
   │  Actuator + Micrometer                │
   └──────────────┬───────────────────────┘
                  │ /actuator/prometheus
                  ▼
            Prometheus (9090) ──► Grafana (3001)
                                  dashboard provisionné

   GitHub push ──► Actions ──► Gitleaks / Maven / Sonar / Docker / Trivy / Hub
```

## 3. Démarrage en une commande (Windows)

```powershell
.\scripts\start-demo.ps1
```

Le script :
- lance le conteneur API (image publique `morrseck/noteshare-api:latest`, clé `demo-key`) ;
- lance Prometheus + Grafana via `docker compose` ;
- ouvre Grafana dans le navigateur.

Arrêt : `.\scripts\stop-demo.ps1`.

Vérification manuelle :

```powershell
curl.exe http://localhost:8080/actuator/health
curl.exe http://localhost:9090/api/v1/targets
```

## 4. Démo guidée (5 minutes)

1. **Créer une note** (PowerShell) :

   ```powershell
   $h = @{ "X-API-Key" = "demo-key"; "Content-Type" = "application/json" }
   $note = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/notes -Headers $h -Body '{"content":"note de demo","ttlMinutes":5}'
   $note
   ```

2. **Lire la note** :
   ```powershell
   Invoke-RestMethod -Uri "http://localhost:8080/api/notes/$($note.id)" -Headers $h
   ```

3. **Montrer l'authentification** :
   ```powershell
   try { Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/notes -Body '{"content":"sans cle"}' } catch { $_.Exception.Response.StatusCode }
   # -> 401 Unauthorized
   ```

4. **Montrer les métriques** : http://localhost:8080/actuator/prometheus
   (`noteshare_notes_creation_total`, `noteshare_notes_accessed_total{result="..."}`,
   `noteshare_notes_active`).

5. **Montrer le dashboard** : http://localhost:3001 →
   *NoteShare API — Vue d'ensemble* (8 panneaux, rafraîchissement 5 s).

## 5. Correspondance avec les TP

| TP | Ce qui est démontré | Preuve dans le dépôt |
|---|---|---|
| TP1 — Git / CI | 6 jobs GitHub Actions, secrets, push conditionnel | `.github/workflows/ci.yml`, run vert sur `main` |
| TP2 — Gitleaks | secret détecté, PR bloquée ; Push Protection GitHub | `.gitleaksignore`, `.gitleaksignore` (exceptions documentées), PR `demo/v1-insecure` |
| TP2 — Docker/Trivy | image multi-stage non-root, 0 CVE en `main`, CVE en démo | `Dockerfile`, `.trivyignore`, run rouge de la PR |
| TP3 — SonarCloud | SAST, Quality Gate, couverture JaCoCo | dashboard SonarCloud, `pom.xml` |
| TP4 — Monitoring | Prometheus + Grafana provisionnés | `monitoring/` (compose, datasource, dashboard) |

## 6. Liens utiles

- Dépôt : https://github.com/BaayMor/NoteShare-API
- Pipeline verte : https://github.com/BaayMor/NoteShare-API/actions
- PR de démonstration rouge : https://github.com/BaayMor/NoteShare-API/pull/1/checks
- SonarCloud : https://sonarcloud.io/dashboard?id=BaayMor_NoteShare-API
- Docker Hub : https://hub.docker.com/r/morrseck/noteshare-api
- Prometheus : http://localhost:9090
- Grafana : http://localhost:3001 (`admin` / `admin`)

## 7. Dépannage rapide

| Symptôme | Cause probable | Correction |
|---|---|---|
| Cible Prometheus `DOWN` | API non démarrée | `.\scripts\start-demo.ps1` |
| Grafana vide | API démarrée après Prometheus | attendre 15 s ou `docker compose restart prometheus` |
| `401` sur `/api/notes` | en-tête `X-API-Key` absent | utiliser la clé du script (`demo-key`) |
| `GH013` au push | secret détecté par GitHub | révoquer la clé, puis suivre le lien d'autorisation fourni |
| Job `sonar` rouge (exit 3) | Automatic Analysis activée | SonarCloud → Administration → Analysis Method → OFF |

> Les secrets GitHub ne sont **jamais** stockés dans le dépôt : ils sont lus depuis
> `secrets.*` dans `.github/workflows/ci.yml` et saisis dans
> *Settings → Secrets and variables → Actions*.

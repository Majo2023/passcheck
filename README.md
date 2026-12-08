# PassCheck

[![CI](https://github.com/Majo2023/passcheck/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Majo2023/passcheck/actions/workflows/ci.yml)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=Majo2023_passcheck&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=Majo2023_passcheck)
[![Couverture](https://sonarcloud.io/api/project_badges/measure?project=Majo2023_passcheck&metric=coverage)](https://sonarcloud.io/summary/new_code?id=Majo2023_passcheck)

API REST qui évalue la robustesse d'un mot de passe : un score de 0 à 4, un niveau
(`TRES_FAIBLE` … `TRES_FORT`) et des conseils.

C'est un mini-projet de compréhension : il refait, sur un nouveau sujet, toute la chaîne
DevSecOps des TP1 à TP4 (`democyber`), du poste local jusqu'au déploiement Kubernetes,
en corrigeant les limites relevées dans le bilan de ces TP.

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/check `
  -ContentType 'application/json' -Body '{"password":"azerty"}'
# score : 0, level : TRES_FAIBLE, suggestions : {Ce mot de passe fait partie des plus utilisés...}
```

Le mot de passe passe dans le **corps** d'un `POST`, jamais dans l'URL, et il n'est
**jamais journalisé**, même quand la validation le refuse. Un test le vérifie.

## La chaîne, du poste au cluster

```mermaid
flowchart LR
    dev["Poste local<br/>VS Code, mvnw verify"] -->|git push d'une branche| pr["Pull request"]
    pr --> ci
    subgraph ci["GitHub Actions (ci.yml)"]
        direction LR
        g["Gitleaks<br/>secrets, tout l'historique"] --> t["mvnw verify<br/>26 tests, JaCoCo &ge; 80 %"]
        t --> s["SonarCloud<br/>Quality Gate bloquant"]
        s --> b["docker build"]
        b --> h["Test HTTP<br/>+ utilisateur non-root"]
        h --> tr["Trivy<br/>SARIF + barrière HIGH/CRITICAL"]
    end
    ci -->|check requis vert| main["main protégée<br/>(ruleset)"]
    main -->|push sur main| hub["Docker Hub<br/>madjid45/passcheck:SHA"]
    hub -->|kubectl apply -f k8s/| k8s["Kubernetes local<br/>Docker Desktop"]
    dev -.->|docker compose| mon["Prometheus + Grafana<br/>monitoring/"]
```

1. **Shift left** : chaque push déclenche la même séquence, et la PR ne peut être fusionnée
   que si le job est vert (ruleset `protege-main` : PR obligatoire, check requis, pas de
   force push).
2. **Défense en profondeur** : secrets (Gitleaks), code (SonarCloud), dépendances et image
   (Trivy, Dependabot) sont contrôlés par des outils différents.
3. **Traçabilité** : l'image publiée porte le SHA du commit, et c'est ce SHA que le manifest
   Kubernetes déploie.
4. **Observabilité** : métriques techniques et métier dans Prometheus, dashboard Grafana
   versionné.

## Ce que PassCheck corrige par rapport à democyber

| Limite dans democyber | Ce que fait PassCheck | Preuve |
|---|---|---|
| Couverture de tests nulle (0 %) | 26 tests JUnit 5 (service, contrôleur, Actuator). JaCoCo fait échouer le build sous 80 % de lignes couvertes. | SonarCloud : 96,8 % des lignes, 100 % des branches |
| Quality Gate non bloquant (job vert malgré un gate rouge) | `sonar.qualitygate.wait=true` : le job échoue si le gate échoue. Le ruleset `protege-main` exige ce job vert avant toute fusion. | Push direct sur `main` refusé, PR fusionnable seulement après le check |
| Actions GitHub référencées par tag | Toutes les actions sont épinglées par SHA complet et suivies par Dependabot (délai de 7 jours). Gitleaks et Trivy sont installés en binaires dont l'empreinte SHA-256 est vérifiée. | [`ci.yml`](.github/workflows/ci.yml), [`dependabot.yml`](.github/dependabot.yml) |
| Conteneur exécuté en `root` | Utilisateur `app` d'UID fixe 10001, JAR en lecture seule. Dans Kubernetes : `runAsNonRoot`, système de fichiers en lecture seule, aucune capacité Linux, namespace en Pod Security `restricted`. | Test CI `whoami` = `app`, `id` dans le pod = `uid=10001` |
| Actuator en `include=*` | Liste blanche `health,info,prometheus`. Un test fait échouer le build si `env`, `beans`, `heapdump`… redeviennent accessibles. | [`ActuatorExpositionTest`](src/test/java/fr/majo/passcheck/ActuatorExpositionTest.java), `/actuator/env` → 404 |
| Grafana en `admin/admin` | Mot de passe dans `monitoring/.env` (non versionné, modèle `.env.example`), sans valeur par défaut : sans lui, la stack refuse de démarrer. Inscription et accès anonyme désactivés. | `admin/admin` et accès anonyme → 401 |
| Images Prometheus et Grafana en `latest` | `prom/prometheus:v3.16.0` et `grafana/grafana:13.3.2`, épinglées par version **et** empreinte, suivies par Dependabot. | [`docker-compose.yml`](monitoring/docker-compose.yml) |
| Dashboard importé (panneaux `N/A`, pas de percentiles) | Dashboard maison provisionné par fichier : requêtes/s, latence p95, vérifications par niveau (métrique métier `passcheck_checks_total`), heap JVM. | Capture Grafana ci-dessous |

En plus de ces corrections :

- Les résultats Trivy sont envoyés dans l'onglet **Security → Code scanning** de GitHub (SARIF).
- La branche `demo-fuite` montre qu'un secret supprimé dans un second commit reste
  détecté par Gitleaks : il est toujours dans l'historique.
- La stack de supervision n'écoute que sur `127.0.0.1` et ses conteneurs n'ont aucune
  capacité Linux (`cap_drop: ALL`, `no-new-privileges`).

## Captures

| Pipeline GitHub Actions | SonarCloud |
|---|---|
| ![Run GitHub Actions vert](docs/captures/ci-run.jpg) | ![Projet SonarCloud : Quality Gate passé, couverture 97,6 %](docs/captures/sonarcloud.png) |

![Dashboard Grafana PassCheck](docs/captures/grafana.png)

```text
> kubectl -n passcheck get pods
NAME                        READY   STATUS    RESTARTS   AGE
passcheck-bdfc84cf5-4mv7k   1/1     Running   0          32s
passcheck-bdfc84cf5-lk5qg   1/1     Running   0          22s

> kubectl -n passcheck rollout history deployment/passcheck
REVISION  CHANGE-CAUSE
2         v2 : image 6665e8e (sans Actuator)      <- mise à jour ratée, jamais prête
3         v1 : image 89e9de2 (CI)                 <- kubectl rollout undo
4         v3 : image 63b3e4f (UID 10001)          <- mise à jour progressive réussie

> kubectl -n passcheck exec passcheck-bdfc84cf5-4mv7k -- id
uid=10001(app) gid=10001(app) groups=10001(app)
```

## Commandes essentielles

Tout se lance depuis la racine du projet, dans PowerShell (terminal intégré de VS Code).

### En local

```powershell
.\mvnw.cmd clean verify                          # tests + rapport de couverture (target\site\jacoco)
java -jar target\passcheck-0.0.1-SNAPSHOT.jar    # API sur http://localhost:8080
```

### Avec Docker

```powershell
docker build -t passcheck:local .
docker run --rm -p 8080:8080 passcheck:local
```

### Supervision (Prometheus + Grafana)

```powershell
Copy-Item monitoring\.env.example monitoring\.env   # puis choisir un vrai mot de passe dans monitoring\.env
docker compose -f monitoring/docker-compose.yml up -d --build
.\monitoring\generer-trafic.ps1 -Requetes 300       # anime les courbes
```

Grafana : http://localhost:3000 (utilisateur `admin`, mot de passe de `monitoring\.env`),
dossier *PassCheck*. Prometheus : http://localhost:9090/targets.

### Kubernetes (Docker Desktop)

```powershell
kubectl apply -f k8s/
kubectl -n passcheck rollout status deployment/passcheck
kubectl -n passcheck port-forward svc/passcheck 8081:80   # puis http://localhost:8081/actuator/health
```

Exercices d'exploitation :

```powershell
kubectl -n passcheck scale deployment/passcheck --replicas=3
kubectl -n passcheck rollout history deployment/passcheck
kubectl -n passcheck rollout undo deployment/passcheck
kubectl -n passcheck delete pod <nom-du-pod>              # le Deployment le recrée
```

## Organisation du dépôt

```text
.github/
  workflows/ci.yml        pipeline : Gitleaks, tests, SonarCloud, Docker, Trivy, publication
  dependabot.yml          mises à jour Maven, Docker, docker-compose, actions
src/main/java/...         service de notation, contrôleur REST, gestion des erreurs
src/test/java/...         tests du service, du contrôleur et de l'exposition Actuator
Dockerfile                build multi-étapes, utilisateur non-root (UID 10001)
monitoring/               docker-compose, Prometheus, Grafana provisionné, script de trafic
k8s/                      namespace (Pod Security restricted), Deployment, Service
.gitleaks.toml            règles Gitleaks (règles par défaut étendues)
```

## Limites et pistes

Ce qui reste à faire, en toute honnêteté :

- **Pas de TLS** sur la supervision : elle reste locale (ports liés à `127.0.0.1`), mais le
  trafic n'est pas chiffré.
- **Actuator sur le même port que l'API** : un port de gestion séparé
  (`management.server.port`) permettrait de ne jamais exposer `/actuator` publiquement.
- **Image désignée par un tag** : le tag SHA est traçable mais un tag Docker Hub reste
  modifiable. Déployer par empreinte (`@sha256:…`) et signer l'image (cosign) fermerait
  cette porte.
- **Build Docker sans cache en CI** : chaque build retélécharge Maven et les dépendances.
  Le run #14 a échoué une première fois sur un `429 Too Many Requests` de Maven Central.
  Un cache BuildKit (`cache-from: type=gha`) réduirait ce risque.
- **Pas d'alertes** : ajouter Alertmanager (taux d'erreurs 5xx, latence p95).
- **Manifests non scannés** : ajouter `trivy config k8s/` à la pipeline.
- Prolongements possibles : Loki pour les journaux, OpenTelemetry et Tempo pour le traçage,
  déploiement sur un hébergeur gratuit.

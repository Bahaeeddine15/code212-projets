# Code 212 Projets

Plateforme de suivi des versions soumises au Centre Code 212. Elle relie, pour chaque version, le commit Git,
le résultat du build Jenkins, le digest de l'image déployée et le Product Label.

**Origine du code.** L'archive de départ décrite dans l'énoncé du Projet 02 n'était pas disponible. Le modèle, la démonstration
V1/V2, le Dockerfile et le CSV d'exemple ont donc été reconstruits d'après l'énoncé, dans le style du kit « Réservations »
(Java 17, serveur HTTP du JDK, Maven).

## Workflow

`VERIFYING` → `TO_FIX` ou `VERIFIED` → `DEPLOYING` → `READY` ou `DEPLOY_FAILED`

Le Product Label n'est pas un état : c'est une décision attachée à une version `READY`, à son commit et à son digest.

## Contenu

| Dossier | Rôle | Chantier |
|---|---|---|
| `src/main/resources/db/migration` | Migrations Flyway | 01 |
| `src/test/java` | Tests unitaires (`*Test`), PostgreSQL et Pact fournisseur (`*IT`) | 01, 02 |
| `contrats/` | Contrat Pact généré par le test consommateur | 02 |
| `ci/` | Scripts appelés par Jenkins et par l'équipe | 03, 04, 05 |
| `mesures/` | Comparaison de versions, délai et fréquence | 05, 06 |
| `demo/casser.sh` | Défauts volontaires pour obtenir les cas rouges | 01, 02, V3 |
| `labo/` | Jenkins, registre, PostgreSQL, cluster kind et Argo CD | tous |

Les manifestes Kubernetes sont dans le dépôt séparé `code212-projets-config`.

## Lancer

Démonstration en mémoire (JDK 17+, Maven 3.9+, Docker démarré pour les tests) :

```sh
mvn -B clean verify
java -jar target/code212-projets.jar demo
java -jar target/code212-projets.jar 8081     # http://127.0.0.1:8081
```

Le parcours complet est dans [GUIDE.md](GUIDE.md).

## API

| Requête | Acteur | Corps JSON |
|---|---|---|
| `POST /soumissions` | Équipe | `projet`, `revision`, `commit`, `commitLe` |
| `POST /soumissions/{id}/resultat-build` | Jenkins | `commit`, `buildNumber`, `passed`, `digest` si succès |
| `POST /soumissions/{id}/approbation` | Encadrant | `digest`, `par` |
| `POST /soumissions/{id}/recette` | Recette | `digest`, `sain` |
| `POST /soumissions/{id}/label` | Validateur | `par` |
| `GET /`, `/soumissions`, `/evenements.csv`, `/health`, `/metrics`, `/version` | Tous | |

## Réel ou simulé

| Élément | Mode |
|---|---|
| PostgreSQL éphémère, Flyway, Pact, registre, SBOM, attestation signée | Réel |
| Kubernetes et Argo CD | Réel, sur un cluster kind local |
| Lecture du résultat de build par `GET /builds/{n}` | Simulée : fournisseur HTTP de test. En labo, Jenkins envoie le résultat par `POST` |
| Déploiement progressif (chantier 05) | Simulé : deux conteneurs locaux sous la même charge |
| Rôles de l'API | Déclaratifs : l'API du labo n'a pas d'authentification et n'écoute que sur 127.0.0.1 |

L'attestation est signée par une clé locale, sans journal public de transparence. Le SBOM couvre le JAR et ses dépendances
Maven d'exécution, pas le système ni le JRE de l'image.

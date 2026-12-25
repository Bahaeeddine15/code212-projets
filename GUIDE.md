# Guide : du labo vide aux captures du rapport

Commandes `docker` : dans **PowerShell**. Commandes `sh` et `git` : dans **Git Bash**, à la racine de `code212-projets`.
Notez à chaque étape le numéro de build et le SHA : chaque légende en a besoin (le stage *Checkout* les affiche).
Rangez les journaux et artefacts utiles dans `preuves/` : l'énoncé demande de les joindre au dépôt, sans mot de passe ni jeton.

## 0. Installer (une seule fois)

1. Docker Desktop : prévoir environ 8 Go de mémoire pour Docker. Libérer les ports 8080, 8090, 8443 et 5001.
2. Sur GitHub, créer trois dépôts **publics et vides** : `code212-projets`, `code212-projets-config` et `code212-reservations` (celui des TP Jenkins). Pousser chaque dossier dans le sien :
   ```sh
   git init -b main && git add -A && git commit -m "Version de départ"
   git remote add origin https://github.com/VOTRE_COMPTE/NOM_DU_DEPOT.git && git push -u origin main
   ```
3. Créer un jeton GitHub « fine-grained » limité à `code212-projets-config` et `code212-reservations`, permissions *Contents: Read and write*, *Commit statuses: Read and write*, *Pull requests: Read-only*.
4. Copier `labo/.env.example` en `labo/.env` et remplir les valeurs. Ce fichier est ignoré par Git.
5. Démarrer :
   ```powershell
   docker compose --env-file labo/.env -f labo/docker-compose.yml up -d --build
   docker exec code212-jenkins creer-cluster
   ```

   La seconde commande affiche le mot de passe d'Argo CD. Après un redémarrage du PC ou une recréation de Jenkins, la relancer.
6. Vérifier : Jenkins [http://localhost:8080](http://localhost:8080) (comptes `equipe` et `encadrant`), plateforme [http://localhost:8090](http://localhost:8090).
   Pour Argo CD ([https://localhost:8443](https://localhost:8443), compte `admin`), laisser tourner :
   ```powershell
   docker exec -it code212-jenkins kubectl -n argocd port-forward --address 0.0.0.0 svc/argocd-server 8443:443
   ```

   L'application y est « Degraded » jusqu'à la première promotion : son digest de départ est volontairement nul.

Les six TP Jenkins utilisent ce même Jenkins : voir `GUIDE_TP.md` dans `code212-reservations`.

## 1. Build de référence

Jenkins, job `code212-projets`, **Lancer un build**. Au tout premier lancement, les paramètres ne sont pas encore proposés : c'est normal.
Résultat attendu : vert, « hors soumission », arrêt après *Contrôle de l'image*.
Télécharger l'artefact `contrats/*.json`, le placer dans `contrats/`, puis `git add contrats && git commit -m "Contrat Pact" && git push`.

## 2. Chantier 02 : contrat rouge puis vert

```sh
sh demo/casser.sh contrat && git commit -m "Démo : champ commit retiré" && git push
```

Lancer un build. Attendu : *Tests et persistance* vert, *Contrat fournisseur* **rouge**, étapes suivantes ignorées.
**Capture 2a** : test Pact en échec nommant `commit`. **Capture 2b** : vue des étapes, *Image et provenance* non exécutée.

```sh
git revert --no-edit HEAD && git push
```

Relancer. **Capture 2c** : rapport Pact vert.

## 3. V1 : migration défectueuse (chantier 01, rouge)

```sh
sh demo/casser.sh migration && git commit -m "V1 : colonne commentaire" && git push
sh ci/soumettre.sh V1
```

**Capture** : V1 `VERIFYING` sur la plateforme. Lancer le build. Attendu : échec Flyway « relation "soumissions" does not exist ».
**Capture 1a** : rapport de test rouge et nom de la migration `V3__commentaire.sql`. **Capture** : V1 `TO_FIX`.

## 4. V2 : corrigée, déployée, labellisée (01 vert, 03, 04)

```sh
git revert --no-edit HEAD && git push
sh ci/soumettre.sh V2
```

Lancer le build. **Capture 1b** : rapport vert. Le build s'arrête sur *Approbation encadrant* : V2 est `VERIFIED`.
Se connecter en `encadrant`, comparer le digest affiché à celui de la plateforme, **Autoriser**.

- **Capture 3a** : digest publié et ligne `ACCEPTÉ`. **Capture 3b** : `provenance.json`. Garder `bom.json`.
- **Capture 4a** : Argo CD, révision Git et image de V2. Garder `promotion.diff` et `recette.json`.
- **Capture** : V2 `READY`.

Label : `sh ci/label.sh 1 Validateur` est refusé (V1), `sh ci/label.sh 2 Validateur` est accepté (V2). **Capture des deux.**
Les numéros sont les `id` visibles sur [http://localhost:8090/soumissions](http://localhost:8090/soumissions).

## 5. Chantier 03 : image différente refusée

```powershell
docker exec -w /var/jenkins_home/workspace/code212-projets code212-jenkins sh ci/image-intruse.sh DIGEST_DE_V2
```

Copier le digest affiché. **Build with Parameters**, le coller dans `DIGEST_A_PROMOUVOIR`.
Attendu : rouge à *Contrôle de l'image*. **Capture 3c** : `REFUSÉ : aucune attestation valide`.

## 6. V3 : déploiement en échec

```sh
sh demo/casser.sh sante && git commit -m "V3" && git push
sh ci/soumettre.sh V3
```

Lancer le build et autoriser. Les tests passent, mais `/health` répond 503. Compter environ deux minutes d'attente.
**Capture 4b** : Argo CD, nouvelle révision, pod de V3 non prêt et pod de V2 toujours actif. **Capture** : V3 `DEPLOY_FAILED`.

## 7. Chantier 04 : retour à V2

Dans un clone à jour de `code212-projets-config` :

```sh
git pull && git revert --no-edit HEAD && git push && git rev-parse HEAD
```

```powershell
docker exec -w /var/jenkins_home/workspace/code212-projets code212-jenkins sh ci/observer-recette.sh SHA_AFFICHE
```

**Capture 4c** : le digest lancé est celui de V2 et `sain` vaut `true`. Puis, dans `code212-projets`, annuler le défaut :
`git revert --no-edit HEAD && git push`.

## 8. Chantier 05 : version dégradée (simulation)

Job `code212-canari`. Le premier lancement échoue faute de paramètre ; le relancer avec `DIGEST` = digest de V2.
**Capture 5** : les deux tableaux, le seuil (p95 ≤ 250 ms, 30 s, 100 requêtes au moins) et les décisions
`PROMOUVOIR` puis `INTERROMPRE`. La légende doit dire « simulation ».

## 9. Chantier 06 : mesures

1. Trois builds avec `CACHE_MAVEN` décoché, trois avec `CACHE_MAVEN` coché, sur le même commit, sans autre charge sur le PC.
   Télécharger les six `mesure-N.csv` dans `mesures/`.
2. Enregistrer [http://localhost:8090/evenements.csv](http://localhost:8090/evenements.csv) dans `mesures/evenements.csv`.
3. Calculer (adapter les dates, en UTC) :
   ```sh
   python mesures/mesurer.py delais mesures/evenements-exemple.csv --debut 2026-12-15 --fin 2026-12-15
   python mesures/mesurer.py delais mesures/evenements.csv --debut 2026-12-22 --fin 2026-12-24
   python mesures/mesurer.py pipeline mesures/mesure-*.csv
   ```

**Capture 6** : les trois tableaux. L'exemple doit donner 13 minutes pour V2. Versionner les CSV utilisés.

## Répartition et questions probables

| Membre | Partie                      | À savoir expliquer                                                                                                                                                                         |
| ------ | --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| A      | États et chantier 01       | Pourquoi une base éphémère ? Les tests partent des vraies migrations, sur une base vide. Qui garantit que le label suit le digest ? Une clé étrangère composée (id, commit, digest). |
| B      | Chantier 02 et Jenkinsfile  | Pact vérifie la **forme** de la réponse ; `ResultatAutreCommitTest` vérifie le **sens** : une réponse bien formée peut concerner un autre commit.                        |
| C      | Chantiers 03 et 04          | Un tag peut être déplacé, un digest identifie un contenu. L'attestation prouve quel build l'a produit. Git décrit l'état voulu, Argo CD l'applique, `git revert` restaure.           |
| D      | Chantiers 05 et 06, rapport | Le p95 montre la lenteur qu'une moyenne peut masquer. V1 et V3 n'ont pas de délai de livraison : elles ne sont jamais arrivées en recette saine.                                          |

## En cas de problème

- **Une soumission reste bloquée** (approbation expirée, build interrompu) : faire un nouveau commit et soumettre une nouvelle révision. Un résultat enregistré ne se modifie pas.
- **Une panne du labo pendant un build soumis** compte comme un échec et donne `TO_FIX`. Valider d'abord l'étape 1.
- **Testcontainers ne joint pas la base** : vérifier que Docker Desktop utilise les conteneurs Linux.
- **Tout recommencer** (efface builds, base et images) : `docker exec code212-jenkins kind delete cluster --name code212`, puis `docker compose --env-file labo/.env -f labo/docker-compose.yml down -v`.

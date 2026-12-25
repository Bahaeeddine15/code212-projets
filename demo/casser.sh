#!/bin/sh
# Prépare un défaut volontaire, à committer puis à annuler avec « git revert --no-edit HEAD ».
# Usage, depuis Git Bash : sh demo/casser.sh contrat | migration | sante
set -eu
cd "$(dirname "$0")/.."
case "${1:-}" in
migration)
    # Faute réaliste : la table s'appelle « soumission », sans s.
    echo "ALTER TABLE soumissions ADD COLUMN commentaire TEXT;" > src/main/resources/db/migration/V3__commentaire.sql ;;
contrat)
    # Le fournisseur de test ne renvoie plus le champ commit.
    sed -i '/corps.put("commit", COMMIT);/d' src/test/java/ma/uca/code212/projets/FournisseurResultatBuild.java ;;
sante)
    # Les tests Java passent, mais l'image déployée répond 503 sur /health.
    sed -i 's/^USER 10001$/ENV SANTE_DEMO=ko\nUSER 10001/' Dockerfile ;;
*) echo "Usage : sh demo/casser.sh contrat|migration|sante" >&2; exit 2 ;;
esac
git add -A
git status --short

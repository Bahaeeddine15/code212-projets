#!/bin/sh
# Affiche « id révision » si le commit donné attend un résultat, rien sinon.
. "$(dirname "$0")/commun.sh"
curl -fsS "$PLATEFORME_URL/soumissions" | jq -r --arg p "$PROJET" --arg c "${1:?commit}" \
    '.[] | select(.projet == $p and .commit == $c and .statut == "VERIFYING") | "\(.id) \(.revision)"'

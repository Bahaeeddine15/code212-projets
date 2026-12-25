#!/bin/sh
# Transmet à la plateforme ce qui a été observé dans sorties/recette.json. Échoue si la version n'est pas READY.
. "$(dirname "$0")/commun.sh"
poster "/soumissions/${1:?id}/recette" "$(jq '{digest: .digestLance, sain: .sain}' sorties/recette.json)" > sorties/verdict.json
cat sorties/verdict.json
jq -e '.statut == "READY"' sorties/verdict.json > /dev/null || { echo "Recette refusée" >&2; exit 1; }

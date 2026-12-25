#!/bin/sh
# Validateur de démo, depuis Git Bash. Usage : sh ci/label.sh ID NOM
: "${PLATEFORME_URL:=http://localhost:8090}"
. "$(dirname "$0")/commun.sh"
poster "/soumissions/${1:?id de soumission}/label" "{\"par\":\"${2:?nom du validateur}\"}"

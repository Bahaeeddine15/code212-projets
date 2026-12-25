#!/bin/sh
# approuver.sh ID DIGEST APPROBATEUR
. "$(dirname "$0")/commun.sh"
poster "/soumissions/$1/approbation" "$(jq -n --arg d "$2" --arg p "$3" '{digest: $d, par: $p}')"

#!/bin/sh
# publier-resultat.sh ID COMMIT BUILD true DIGEST   ou   publier-resultat.sh ID COMMIT BUILD false
. "$(dirname "$0")/commun.sh"
poster "/soumissions/$1/resultat-build" "$(jq -n --arg c "$2" --argjson b "$3" --argjson p "$4" --arg d "${5:-}" \
    '{commit: $c, buildNumber: $b, passed: $p} + (if $d == "" then {} else {digest: $d} end)')"

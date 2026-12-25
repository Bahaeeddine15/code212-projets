#!/bin/sh
# Équipe : soumet le commit courant, depuis Git Bash. Usage : sh ci/soumettre.sh V1
: "${PLATEFORME_URL:=http://localhost:8090}"
. "$(dirname "$0")/commun.sh"
revision=${1:?révision attendue, par exemple V1}
commit=$(git rev-parse HEAD)
date_commit=$(TZ=UTC git show -s --date=format-local:%Y-%m-%dT%H:%M:%SZ --format=%cd HEAD)
poster /soumissions "{\"projet\":\"$PROJET\",\"revision\":\"$revision\",\"commit\":\"$commit\",\"commitLe\":\"$date_commit\"}"

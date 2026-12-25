#!/bin/sh
# Pousse une image différente, jamais attestée, et affiche son digest (refus du chantier 03).
. "$(dirname "$0")/commun.sh"
origine="$REGISTRE_PUBLIC/$IMAGE_NOM@${1:?digest de départ}"
docker pull -q "$origine" > /dev/null
export BUILDX_NO_DEFAULT_ATTESTATIONS=1
printf 'FROM %s\nLABEL intruse=oui\n' "$origine" | docker build -q -t "$REGISTRE_PUBLIC/$IMAGE_NOM:intruse" - > /dev/null
docker push "$REGISTRE_PUBLIC/$IMAGE_NOM:intruse" | grep -oE 'sha256:[0-9a-f]{64}' | tail -n 1

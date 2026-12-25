#!/bin/sh
# canari.sh DIGEST DELAI_MS : lance stable et candidate depuis la même image, les compare,
# arrête la candidate si elle est dégradée et vérifie que la stable répond toujours.
. "$(dirname "$0")/commun.sh"
image="$REGISTRE_PUBLIC/$IMAGE_NOM@${1:?digest}"; delai=${2:?délai en ms}
: "${RESEAU:=code212-labo}"
mkdir -p sorties
nettoyer() { docker rm -f canari-stable canari-candidate > /dev/null 2>&1 || true; }
nettoyer; trap nettoyer EXIT
docker run -d --network "$RESEAU" --name canari-stable "$image" > /dev/null
docker run -d --network "$RESEAU" --name canari-candidate -e DELAI_DEMO_MS="$delai" "$image" > /dev/null
for c in canari-stable canari-candidate; do
    i=0
    until curl -fsS "http://$c:8080/health" > /dev/null 2>&1; do
        i=$((i + 1)); [ "$i" -lt 30 ] || { echo "$c ne démarre pas" >&2; exit 1; }; sleep 1
    done
done
code=0
python3 mesures/comparer_versions.py --stable http://canari-stable:8080 --candidate http://canari-candidate:8080 \
    --sortie "sorties/canari-$delai.json" || code=$?
curl -fsS http://canari-candidate:8080/metrics > "sorties/canari-$delai.prom"
if [ "$code" -eq 3 ]; then
    docker stop canari-candidate > /dev/null
    echo "Candidate arrêtée. Stable, GET /health : $(curl -fsS http://canari-stable:8080/health)"
fi
exit "$code"

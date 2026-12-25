#!/bin/sh
# Construit et pousse l'image du commit, puis lit son digest DANS LE REGISTRE. Écrit sorties/digest.txt.
. "$(dirname "$0")/commun.sh"
commit=${1:?commit}; build=${2:?build}
tag="$(printf %.12s "$commit")-b$build"
export BUILDX_NO_DEFAULT_ATTESTATIONS=1   # l'attestation du TP est celle de ci/attester.sh
docker build --build-arg APP_COMMIT="$commit" --build-arg APP_BUILD="$build" \
    -t "$REGISTRE_PUBLIC/$IMAGE_NOM:$tag" .
docker push "$REGISTRE_PUBLIC/$IMAGE_NOM:$tag"
mkdir -p sorties
curl -fsSI "http://$REGISTRE_INTERNE/v2/$IMAGE_NOM/manifests/$tag" \
    -H 'Accept: application/vnd.oci.image.index.v1+json, application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.v2+json, application/vnd.docker.distribution.manifest.list.v2+json' \
    | tr -d '\r' | awk 'tolower($1) == "docker-content-digest:" {print $2}' > sorties/digest.txt
grep -Eq '^sha256:[0-9a-f]{64}$' sorties/digest.txt || { echo "Digest introuvable dans le registre" >&2; exit 1; }
echo "Image $REGISTRE_PUBLIC/$IMAGE_NOM:$tag"
echo "Digest publié : $(cat sorties/digest.txt)"

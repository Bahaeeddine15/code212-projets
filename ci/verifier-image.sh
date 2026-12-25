#!/bin/sh
# Refuse toute image sans attestation signée pour CE commit et CE build.
. "$(dirname "$0")/commun.sh"
commit=${1:?commit}; build=${2:?build}; digest=${3:?digest}
mkdir -p sorties
echo "Vérification de $digest"
if ! cosign verify-attestation --key "$COSIGN_DIR/cosign.pub" --insecure-ignore-tlog=true --allow-http-registry \
    --type "$TYPE_PROVENANCE" "$REGISTRE_INTERNE/$IMAGE_NOM@$digest" > sorties/attestation.jsonl; then
    echo "REFUSÉ : aucune attestation valide pour $digest" >&2
    exit 1
fi
if ! jq -e -s --arg c "$commit" --argjson b "$build" --arg d "$digest" \
    'any(.[]; .payload | @base64d | fromjson
        | .predicate.commit == $c and .predicate.buildNumber == $b and .predicate.imageDigest == $d
          and any(.subject[]; "sha256:" + .digest.sha256 == $d))' sorties/attestation.jsonl > /dev/null; then
    echo "REFUSÉ : l'attestation ne correspond pas au commit $commit et au build $build" >&2
    exit 1
fi
echo "ACCEPTÉ : $digest provient du commit $commit, build $build"

#!/bin/sh
# Signe une attestation liant commit, build, digest de l'image et empreinte du SBOM.
. "$(dirname "$0")/commun.sh"
commit=${1:?commit}; build=${2:?build}; digest=${3:?digest}; sbom=${4:?fichier SBOM}
mkdir -p sorties
jq -n --arg c "$commit" --argjson b "$build" --arg d "$digest" --arg j "${JOB_NAME:-local}" \
    --arg s "$(sha256sum "$sbom" | cut -d' ' -f1)" \
    --arg p "JAR et dépendances Maven d'exécution ; système et JRE de l'image exclus" \
    '{commit: $c, buildNumber: $b, imageDigest: $d, job: $j, sbomSha256: $s, sbomPerimetre: $p}' \
    > sorties/provenance.json
cosign attest --yes --key "$COSIGN_DIR/cosign.key" --tlog-upload=false --allow-http-registry \
    --type "$TYPE_PROVENANCE" --predicate sorties/provenance.json "$REGISTRE_INTERNE/$IMAGE_NOM@$digest"
cat sorties/provenance.json

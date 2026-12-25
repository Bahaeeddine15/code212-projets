#!/bin/sh
# observer-recette.sh [REVISION_CONFIG [DIGEST]]
# Avec une révision : attend qu'Argo CD l'applique, puis juge la version déclarée.
# Sans argument : décrit la recette actuelle. Écrit sorties/recette.json.
. "$(dirname "$0")/commun.sh"
: "${ATTENTE_SYNC:=180}" "${ATTENTE_ROLLOUT:=100}" "${PAUSE:=3}"
NS=recette; APP=code212-projets
mkdir -p sorties
attendu=${1:-}; digest=${2:-}
if [ -n "$attendu" ]; then
    kubectl -n argocd annotate application "$APP" argocd.argoproj.io/refresh=normal --overwrite > /dev/null
    ecoule=0
    until [ "$(kubectl -n argocd get application "$APP" -o jsonpath='{.status.sync.revision} {.status.sync.status}')" = "$attendu Synced" ]; do
        [ "$ecoule" -lt "$ATTENTE_SYNC" ] || { echo "Argo CD n'a pas synchronisé $attendu en ${ATTENTE_SYNC}s" >&2; exit 1; }
        sleep "$PAUSE"; ecoule=$((ecoule + PAUSE))
    done
    kubectl -n "$NS" rollout status "deployment/$APP" --timeout="${ATTENTE_ROLLOUT}s" || echo "Le déploiement n'aboutit pas"
fi
revision=$(kubectl -n argocd get application "$APP" -o jsonpath='{.status.sync.revision}')
[ -n "$digest" ] || digest=$(kubectl -n "$NS" get deployment "$APP" -o jsonpath='{.spec.template.spec.containers[0].image}' | sed 's/.*@//')
# imageID est renseigné par le nœud : c'est l'image réellement lancée, pas celle du manifeste.
pod=$(kubectl -n "$NS" get pods -l app="$APP" -o json | jq -c --arg d "$digest" \
    '[.items[] | select(.metadata.deletionTimestamp == null)
       | select((.status.containerStatuses[0].imageID // "") | endswith($d))] | last // {}')
nom=$(printf '%s' "$pod" | jq -r '.metadata.name // ""')
sain=false; lance=inconnu
if [ -n "$nom" ]; then
    lance=$(printf '%s' "$pod" | jq -r '.status.containerStatuses[0].imageID | sub("^.*@"; "")')
    sante=$(kubectl get --raw "/api/v1/namespaces/$NS/pods/$nom:8080/proxy/health" 2>&1 || true)
    [ "$sante" = "ok" ] && sain=true
    echo "Pod $nom, GET /health : $sante"
fi
jq -n --arg r "$revision" --arg d "$lance" --argjson s "$sain" --arg p "$nom" \
    '{revisionConfig: $r, digestLance: $d, sain: $s, pod: $p}' | tee sorties/recette.json

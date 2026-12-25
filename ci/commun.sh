# Réglages partagés par les scripts CI. Les valeurs du labo sont dans labo/docker-compose.yml.
set -eu
: "${REGISTRE_PUBLIC:=localhost:5001}"     # adresse vue par Docker et par le cluster
: "${REGISTRE_INTERNE:=registre:5000}"     # même registre, vu depuis le conteneur Jenkins
: "${IMAGE_NOM:=code212-projets}"
: "${PLATEFORME_URL:=http://plateforme:8080}"
: "${PROJET:=code212-projets}"
: "${COSIGN_DIR:=/var/jenkins_home/cosign}"
TYPE_PROVENANCE="https://code212.uca.ma/provenance/v1"

# poster CHEMIN JSON : affiche la réponse et échoue si la plateforme refuse.
poster() {
    reponse=$(curl -sS -w '\n%{http_code}' -H 'Content-Type: application/json' -d "$2" "$PLATEFORME_URL$1")
    code=$(printf '%s\n' "$reponse" | tail -n 1)
    printf '%s\n' "$reponse" | sed '$d'
    case "$code" in 2*) ;; *) echo "REFUS HTTP $code" >&2; return 1 ;; esac
}

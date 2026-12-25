#!/bin/sh
# gitops.sh preparer REVISION BUILD DIGEST : pousse une branche, sans toucher à main.
# gitops.sh integrer REVISION BUILD        : intègre cette branche dans main après approbation.
# CONFIG_REPO_URL, GIT_USER et GIT_TOKEN viennent de Jenkins.
. "$(dirname "$0")/commun.sh"
action=${1:?action}; branche="promotion/${2:?révision}-b${3:?build}"
mkdir -p sorties
aide="$(pwd)/sorties/askpass.sh"
cat > "$aide" <<'FIN'
#!/bin/sh
case "$1" in Username*) echo "$GIT_USER" ;; *) echo "$GIT_TOKEN" ;; esac
FIN
chmod 700 "$aide"
export GIT_ASKPASS="$aide" GIT_TERMINAL_PROMPT=0
rm -rf sorties/config
git clone -q "$CONFIG_REPO_URL" sorties/config
cd sorties/config
git config user.name "Jenkins Code 212"
git config user.email "jenkins@code212.local"
case "$action" in
preparer)
    digest=${4:?digest}
    git checkout -q -B "$branche" origin/main
    sed -i -E "s#^( *image: ).*#\1$REGISTRE_PUBLIC/$IMAGE_NOM@$digest#" recette/deployment.yaml
    grep -q "@$digest" recette/deployment.yaml
    git commit -q -am "Recette : $2, build $3, $digest"
    git push -q --force origin "$branche"
    git show --format="Branche $branche%nRévision %H" HEAD | tee ../promotion.diff
    ;;
integrer)
    git checkout -q main
    git merge -q --ff-only "origin/$branche"
    git push -q origin main
    git rev-parse HEAD | tee ../config-revision.txt
    ;;
*) echo "Action inconnue : $action" >&2; exit 2 ;;
esac

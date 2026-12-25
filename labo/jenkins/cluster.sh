#!/bin/sh
# docker exec code212-jenkins creer-cluster   (relançable sans risque)
# Crée le cluster kind, le relie au registre du labo, installe Argo CD et déclare l'application.
set -eu
ARGOCD=v3.6.7
kind get clusters 2>/dev/null | grep -qx code212 || kind create cluster --name code212 --wait 120s
for c in registre code212-jenkins; do
    docker network connect kind "$c" 2>/dev/null || true
done
# Depuis ce conteneur, l'API du cluster est joignable par le réseau « kind ».
mkdir -p "$HOME/.kube"
kind get kubeconfig --name code212 --internal > "$HOME/.kube/config"
# Pour le nœud, « localhost:5001 » désigne le registre du labo.
docker exec code212-control-plane mkdir -p /etc/containerd/certs.d/localhost:5001
echo '[host."http://registre:5000"]' | docker exec -i code212-control-plane cp /dev/stdin /etc/containerd/certs.d/localhost:5001/hosts.toml
for ns in argocd recette; do
    kubectl create namespace "$ns" --dry-run=client -o yaml | kubectl apply -f -
done
kubectl apply -n argocd --server-side --force-conflicts \
    -f "https://raw.githubusercontent.com/argoproj/argo-cd/$ARGOCD/manifests/install.yaml" > /dev/null
kubectl -n argocd rollout status deployment/argocd-repo-server --timeout=300s
kubectl -n argocd rollout status deployment/argocd-server --timeout=300s
kubectl -n argocd rollout status statefulset/argocd-application-controller --timeout=300s
cat <<EOF | kubectl apply -f -
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: code212-projets
  namespace: argocd
spec:
  project: default
  source:
    repoURL: $CONFIG_REPO_URL
    targetRevision: main
    path: recette
  destination:
    server: https://kubernetes.default.svc
    namespace: recette
  syncPolicy:
    automated: {prune: true, selfHeal: true}
EOF
# Clés de signature du labo, conservées hors du dépôt.
if [ ! -f /var/jenkins_home/cosign/cosign.key ]; then
    mkdir -p /var/jenkins_home/cosign
    (cd /var/jenkins_home/cosign && cosign generate-key-pair)
fi
echo "Mot de passe « admin » d'Argo CD :"
kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath='{.data.password}' | base64 -d
echo

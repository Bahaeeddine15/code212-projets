FROM docker:29-cli AS docker
FROM maven:3.9-eclipse-temurin-21 AS maven

FROM jenkins/jenkins:lts-jdk21
USER root
RUN apt-get update && apt-get install -y --no-install-recommends curl jq python3 && rm -rf /var/lib/apt/lists/*
COPY --from=docker /usr/local/bin/docker /usr/local/bin/docker
COPY --from=docker /usr/local/libexec/docker/cli-plugins/docker-buildx /usr/local/libexec/docker/cli-plugins/docker-buildx
COPY --from=maven /usr/share/maven /opt/maven
RUN ln -s /opt/maven/bin/mvn /usr/local/bin/mvn \
 && ARCH=$(dpkg --print-architecture) \
 && curl -fsSLo /usr/local/bin/kind "https://github.com/kubernetes-sigs/kind/releases/download/v0.33.0/kind-linux-$ARCH" \
 && curl -fsSLo /usr/local/bin/kubectl "https://dl.k8s.io/release/v1.37.4/bin/linux/$ARCH/kubectl" \
 && curl -fsSLo /usr/local/bin/cosign "https://github.com/sigstore/cosign/releases/download/v2.6.6/cosign-linux-$ARCH" \
 && chmod +x /usr/local/bin/kind /usr/local/bin/kubectl /usr/local/bin/cosign
COPY plugins.txt /usr/share/jenkins/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/plugins.txt
COPY casc.yaml /usr/share/jenkins/casc.yaml
COPY cluster.sh /usr/local/bin/creer-cluster
RUN chmod +x /usr/local/bin/creer-cluster

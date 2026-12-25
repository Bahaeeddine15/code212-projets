// Pipeline « Code 212 Projets » : du commit au digest déployé.
// Un commit soumis à la plateforme suit tout le parcours ; un autre s'arrête après le contrôle de l'image.
pipeline {
    agent any

    options {
        skipDefaultCheckout()
        disableConcurrentBuilds()
        timestamps()
    }

    parameters {
        string(name: 'DIGEST_A_PROMOUVOIR', defaultValue: '',
            description: 'Chantier 03 : digest d\'une autre image, pour provoquer un refus. Vide = image de ce build.')
        booleanParam(name: 'CACHE_MAVEN', defaultValue: true,
            description: 'Chantier 06 : décocher pour mesurer le pipeline sans cache Maven.')
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'rm -rf sorties .m2-froid && mkdir sorties'
                script {
                    env.DEBUT_S = sh(script: 'date +%s', returnStdout: true).trim()
                    env.COMMIT = sh(script: 'git rev-parse HEAD', returnStdout: true).trim()
                    def trouvee = sh(script: 'sh ci/chercher-soumission.sh "$COMMIT"', returnStdout: true).trim()
                    if (trouvee) {
                        env.SOUMISSION_ID = trouvee.tokenize(' ')[0]
                        env.REVISION = trouvee.tokenize(' ')[1]
                    }
                    env.MVN = params.CACHE_MAVEN ? 'mvn -B -ntp' : "mvn -B -ntp -Dmaven.repo.local=${env.WORKSPACE}/.m2-froid"
                    currentBuild.description = "${env.REVISION ?: 'hors soumission'} · ${env.COMMIT.take(12)}"
                }
                echo "Job ${env.JOB_NAME}, build ${env.BUILD_NUMBER}, commit ${env.COMMIT}, soumission ${env.REVISION ?: 'aucune'}"
            }
        }

        stage('Tests et persistance') {
            // Chantier 01 : tests unitaires, consommateur Pact, migrations et dépôt sur PostgreSQL éphémère.
            steps {
                sh '$MVN clean verify -DexcludedGroups=contrat'
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/TEST-*.xml, target/failsafe-reports/TEST-*.xml',
                        allowEmptyResults: true
                }
            }
        }

        stage('Contrat fournisseur') {
            // Chantier 02 : rejoue contrats/*.json contre le fournisseur HTTP de test.
            steps {
                sh 'rm -rf target/failsafe-reports'
                sh '$MVN failsafe:integration-test failsafe:verify -Dgroups=contrat'
            }
            post {
                always {
                    junit testResults: 'target/failsafe-reports/TEST-*.xml', allowEmptyResults: true
                    archiveArtifacts artifacts: 'contrats/*.json', allowEmptyArchive: true
                }
            }
        }

        stage('Image et provenance') {
            // Chantier 03 : image du JAR testé, digest lu dans le registre, SBOM et attestation signée.
            steps {
                sh 'sh ci/publier-image.sh "$COMMIT" "$BUILD_NUMBER"'
                script { env.DIGEST = readFile('sorties/digest.txt').trim() }
                withCredentials([string(credentialsId: 'cosign-password', variable: 'COSIGN_PASSWORD')]) {
                    sh 'sh ci/attester.sh "$COMMIT" "$BUILD_NUMBER" "$DIGEST" target/bom.json'
                }
                archiveArtifacts artifacts: 'target/bom.json, target/code212-projets.jar, sorties/digest.txt, sorties/provenance.json',
                    fingerprint: true
            }
        }

        stage('Contrôle de l\'image') {
            steps {
                script { env.CANDIDAT = params.DIGEST_A_PROMOUVOIR.trim() ?: env.DIGEST }
                sh 'sh ci/verifier-image.sh "$COMMIT" "$BUILD_NUMBER" "$CANDIDAT"'
                // Chantier 06 : durée de la partie automatique, sans l'attente humaine.
                sh '''
                    printf 'build,commit,cache_maven,duree_s\n%s,%s,%s,%s\n' \
                        "$BUILD_NUMBER" "$COMMIT" "$CACHE_MAVEN" "$(( $(date +%s) - DEBUT_S ))" > "sorties/mesure-$BUILD_NUMBER.csv"
                '''
                archiveArtifacts artifacts: 'sorties/mesure-*.csv, sorties/attestation.jsonl'
            }
        }

        stage('Publier VERIFIED') {
            when { expression { env.SOUMISSION_ID } }
            steps {
                sh 'sh ci/publier-resultat.sh "$SOUMISSION_ID" "$COMMIT" "$BUILD_NUMBER" true "$CANDIDAT"'
                script { env.RESULTAT_PUBLIE = 'oui' }
            }
        }

        stage('Préparer la promotion') {
            // Chantier 04 : la modification Git existe sur une branche ; main ne bouge pas encore.
            when { expression { env.SOUMISSION_ID } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'github-config', usernameVariable: 'GIT_USER', passwordVariable: 'GIT_TOKEN')]) {
                    sh 'sh ci/gitops.sh preparer "$REVISION" "$BUILD_NUMBER" "$CANDIDAT"'
                }
            }
        }

        stage('Approbation encadrant') {
            when { expression { env.SOUMISSION_ID } }
            steps {
                timeout(time: 30, unit: 'MINUTES') {
                    script {
                        env.APPROBATEUR = input(message: "Autoriser ${env.REVISION} ? Image attestée ${env.CANDIDAT}",
                            ok: 'Autoriser', submitterParameter: 'APPROBATEUR')
                    }
                }
                sh 'sh ci/approuver.sh "$SOUMISSION_ID" "$CANDIDAT" "$APPROBATEUR"'
            }
        }

        stage('Recette GitOps') {
            when { expression { env.SOUMISSION_ID } }
            steps {
                sh 'sh ci/verifier-image.sh "$COMMIT" "$BUILD_NUMBER" "$CANDIDAT"'
                withCredentials([usernamePassword(credentialsId: 'github-config', usernameVariable: 'GIT_USER', passwordVariable: 'GIT_TOKEN')]) {
                    sh 'sh ci/gitops.sh integrer "$REVISION" "$BUILD_NUMBER"'
                }
                sh 'sh ci/observer-recette.sh "$(cat sorties/config-revision.txt)" "$CANDIDAT"'
                sh 'sh ci/publier-recette.sh "$SOUMISSION_ID"'
            }
            post {
                always {
                    archiveArtifacts artifacts: 'sorties/recette.json, sorties/promotion.diff', allowEmptyArchive: true
                }
            }
        }
    }

    post {
        failure {
            script {
                if (env.SOUMISSION_ID && !env.RESULTAT_PUBLIE) {
                    sh 'sh ci/publier-resultat.sh "$SOUMISSION_ID" "$COMMIT" "$BUILD_NUMBER" false'
                }
            }
        }
        cleanup {
            sh 'rm -rf .m2-froid'
        }
    }
}

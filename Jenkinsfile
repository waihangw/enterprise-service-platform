// Needs an agent with Java 21, Maven, Node 22, Docker and kubectl.
// Images are pushed and deployed only from main, and only when REGISTRY is set.
// Jenkins credentials: "registry-login" (username/password) and "kubeconfig" (secret file).
// The esp-secrets Secret must already exist in the cluster; see README.
pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
    }

    parameters {
        string(name: 'REGISTRY', defaultValue: '', description: 'Image registry and namespace, such as ghcr.io/your-name')
    }

    stages {
        stage('Test') {
            parallel {
                stage('Backend') {
                    steps {
                        dir('backend') { sh 'mvn -B clean verify' }
                    }
                    post {
                        always { junit 'backend/target/surefire-reports/*.xml' }
                    }
                }
                stage('Frontend') {
                    steps {
                        dir('frontend') {
                            sh 'npm ci'
                            sh 'npm test -- --watch=false'
                            sh 'npm run build'
                        }
                    }
                }
            }
        }

        stage('Build images') {
            steps {
                sh 'docker build -t esp-api:local backend'
                sh 'docker build -t esp-web:local frontend'
            }
        }

        stage('Push images') {
            when {
                branch 'main'
                expression { params.REGISTRY?.trim() }
            }
            steps {
                withCredentials([usernamePassword(credentialsId: 'registry-login',
                        usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_PASSWORD')]) {
                    sh '''
                        echo "$REGISTRY_PASSWORD" | docker login "${REGISTRY%%/*}" -u "$REGISTRY_USER" --password-stdin
                        for name in esp-api esp-web; do
                            docker tag "$name:local" "$REGISTRY/$name:$GIT_COMMIT"
                            docker push "$REGISTRY/$name:$GIT_COMMIT"
                        done
                    '''
                }
            }
        }

        stage('Deploy') {
            when {
                branch 'main'
                expression { params.REGISTRY?.trim() }
            }
            steps {
                withCredentials([file(credentialsId: 'kubeconfig', variable: 'KUBECONFIG')]) {
                    sh '''
                        kubectl kustomize k8s/base \
                            | sed "s#image: esp-\\(api\\|web\\):local#image: $REGISTRY/esp-\\1:$GIT_COMMIT#" \
                            | kubectl apply -f -
                        if ! kubectl -n esp rollout status deployment/api --timeout=5m ||
                           ! kubectl -n esp rollout status deployment/web --timeout=2m; then
                            kubectl -n esp rollout undo deployment/api || true
                            kubectl -n esp rollout undo deployment/web || true
                            exit 1
                        fi
                    '''
                }
            }
        }
    }

    post {
        always { sh 'docker logout "${REGISTRY%%/*}" || true' }
    }
}

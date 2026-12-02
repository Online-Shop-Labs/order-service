
pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(
            numToKeepStr: '20',
            artifactNumToKeepStr: '10'
        ))
    }

    environment {
        AWS_REGION = 'ap-south-2'
        AWS_ACCOUNT_ID = '687159378885'
        AWS_REGISTRY = '687159378885.dkr.ecr.ap-south-2.amazonaws.com'
        ECR_REPOSITORY = 'cartnova/order-service'
        IMAGE_URI = '687159378885.dkr.ecr.ap-south-2.amazonaws.com/cartnova/order-service'

        SONAR_PROJECT_KEY = 'cartnova-order-service'
        K8S_API_SERVER = 'https://127.0.0.1:6443'
        K8S_NAMESPACE = 'dev'
        K8S_CA_FILE = '/etc/jenkins/kubernetes/server-ca.crt'
        K8S_CONFIG = "${WORKSPACE}/.kubeconfig"
    }

    stages {

        stage('Checkout') {
            steps {
                echo 'Checking out CartNova Order Service source code.'
                checkout scm
            }
        }

        stage('Unit Tests and Maven Build') {
            steps {
                echo 'Running Java 17 Maven tests.'
                sh '''
                    set -eu

                    # Reuse Maven dependencies across pipeline runs.
                    mkdir -p "$HOME/.m2/repository"

                    # Migrate dependencies cached by the previous build.
                    if [ -d "$WORKSPACE/.m2/repository" ]; then
                        cp -a "$WORKSPACE/.m2/repository/." \
                          "$HOME/.m2/repository/"
                    fi

                    docker run --rm \
                      --user "$(id -u):$(id -g)" \
                      -e MAVEN_CONFIG=/tmp/.m2 \
                      -v "$WORKSPACE:/workspace" \
                      -v "$HOME/.m2:/tmp/.m2" \
                      -w /workspace \
                      maven:3.9-eclipse-temurin-17 \
                      mvn -B clean verify

                    echo "Maven build and unit tests completed successfully."
                '''
            }
            post {
                always {
                    junit allowEmptyResults: true,
                          testResults: 'target/surefire-reports/*.xml'
                }
            }
        }

        stage('SonarQube Analysis') {
            steps {
                script {
                    def scannerHome = tool 'CartNova-SonarScanner'

                    withSonarQubeEnv('CartNova-SonarQube') {
                        sh """
                            set -e

                            "${scannerHome}/bin/sonar-scanner" \
                              -Dsonar.projectKey=${SONAR_PROJECT_KEY} \
                              -Dsonar.projectName="CartNova Order Service"
                        """
                    }
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    script {
                        def qualityGate = waitForQualityGate()

                        if (qualityGate.status != 'OK') {
                            error "SonarQube Quality Gate failed: ${qualityGate.status}"
                        }

                        echo 'SonarQube Quality Gate passed.'
                    }
                }
            }
        }

        stage('Trivy Filesystem Scan') {
            steps {
                sh '''
                    set -e

                    echo "Scanning Order Service source files."
                    echo "Using offline Maven dependency resolution and cached dependencies."

                    trivy fs \
                      --offline-scan \
                      --scanners vuln,secret,misconfig \
                      --severity HIGH,CRITICAL \
                      --format table \
                      .
                '''
            }
        }

        stage('Docker Build') {
            steps {
                sh '''
                    set -eu

                    echo "Building Order Service Docker image."

                    docker build --pull \
                      -t "$IMAGE_URI:$BUILD_NUMBER" \
                      .

                    docker image inspect "$IMAGE_URI:$BUILD_NUMBER" >/dev/null

                    echo "Docker image built successfully."
                '''
            }
        }

        stage('Trivy Image Scan') {
            steps {
                sh '''
                    set -e

                    echo "Scanning Order Service Docker image."

                    trivy image \
                      --offline-scan \
                      --scanners vuln,secret,misconfig \
                      --severity HIGH,CRITICAL \
                      --format table \
                      "$IMAGE_URI:$BUILD_NUMBER"
                '''
            }
        }

        stage('AWS ECR Login and Push') {
            steps {
                withCredentials([
                    usernamePassword(
                        credentialsId: 'cartnova-aws-credentials',
                        usernameVariable: 'AWS_ACCESS_KEY_ID',
                        passwordVariable: 'AWS_SECRET_ACCESS_KEY'
                    )
                ]) {
                    sh '''
                        set -eu

                        export AWS_DEFAULT_REGION="$AWS_REGION"

                        echo "Verifying AWS identity."
                        aws sts get-caller-identity

                        echo "Logging in to Amazon ECR."

                        aws ecr get-login-password \
                          --region "$AWS_REGION" \
                          | docker login \
                              --username AWS \
                              --password-stdin "$AWS_REGISTRY"

                        echo "Pushing Order Service image."
                        docker push "$IMAGE_URI:$BUILD_NUMBER"

                        echo "Order Service image pushed successfully."
                    '''
                }
            }
        }

        stage('Prepare Kubernetes Access') {
            steps {
                withCredentials([
                    string(
                        credentialsId: 'cartnova-k3s-deployer-token',
                        variable: 'K8S_TOKEN'
                    )
                ]) {
                    sh '''
                        set -eu

                        test -f "$K8S_CA_FILE"

                        rm -f "$K8S_CONFIG"
                        touch "$K8S_CONFIG"
                        chmod 600 "$K8S_CONFIG"

                        export KUBECONFIG="$K8S_CONFIG"

                        kubectl config set-cluster cartnova-k3s \
                          --server="$K8S_API_SERVER" \
                          --certificate-authority="$K8S_CA_FILE" \
                          --embed-certs=true

                        kubectl config set-credentials jenkins-deployer \
                          --token="$K8S_TOKEN"

                        kubectl config set-context cartnova-dev \
                          --cluster=cartnova-k3s \
                          --user=jenkins-deployer \
                          --namespace="$K8S_NAMESPACE"

                        kubectl config use-context cartnova-dev

                        kubectl get pods -n "$K8S_NAMESPACE"

                        echo "Kubernetes authentication successful."
                    '''
                }
            }
        }

        stage('Prepare ECR Image Pull Secret') {
            steps {
                withCredentials([
                    usernamePassword(
                        credentialsId: 'cartnova-aws-credentials',
                        usernameVariable: 'AWS_ACCESS_KEY_ID',
                        passwordVariable: 'AWS_SECRET_ACCESS_KEY'
                    )
                ]) {
                    sh '''
                        set -eu

                        export AWS_DEFAULT_REGION="$AWS_REGION"
                        export KUBECONFIG="$K8S_CONFIG"

                        ECR_PASSWORD="$(aws ecr get-login-password \
                          --region "$AWS_REGION")"

                        kubectl create secret docker-registry cartnova-ecr-secret \
                          --docker-server="$AWS_REGISTRY" \
                          --docker-username=AWS \
                          --docker-password="$ECR_PASSWORD" \
                          --namespace="$K8S_NAMESPACE" \
                          --dry-run=client \
                          -o yaml | kubectl apply -f -

                        unset ECR_PASSWORD

                        echo "ECR image pull secret is ready."
                    '''
                }
            }
        }

        stage('Deploy to Kubernetes Dev') {
            steps {
                sh '''
                    set -eu

                    export KUBECONFIG="$K8S_CONFIG"

                    HELM_REPO_DIR="$WORKSPACE/helm-charts"

                    rm -rf "$HELM_REPO_DIR"

                    git clone --depth 1 \
                      https://github.com/Online-Shop-Labs/helm-charts.git \
                      "$HELM_REPO_DIR"

                    ORDER_CHART="$HELM_REPO_DIR/order-service"

                    if [ ! -f "$ORDER_CHART/Chart.yaml" ]; then
                        echo "ERROR: Order Service Helm chart is not available."
                        exit 1
                    fi

                    helm lint "$ORDER_CHART"

                    helm upgrade --install order-service \
                      "$ORDER_CHART" \
                      --namespace "$K8S_NAMESPACE" \
                      --create-namespace \
                      --set image.repository="$IMAGE_URI" \
                      --set image.tag="$BUILD_NUMBER" \
                      --wait \
                      --timeout 5m

                    echo "Order Service Helm deployment completed."
                '''
            }
        }

        stage('Verify Kubernetes Deployment') {
            steps {
                sh '''
                    set -eu

                    export KUBECONFIG="$K8S_CONFIG"

                    echo "Checking Order Service deployment."

                    kubectl rollout status deployment/order-service \
                      -n "$K8S_NAMESPACE" \
                      --timeout=180s

                    kubectl get deployment order-service \
                      -n "$K8S_NAMESPACE"

                    kubectl get pods \
                      -n "$K8S_NAMESPACE" \
                      -l app.kubernetes.io/instance=order-service

                    kubectl get service order-service \
                      -n "$K8S_NAMESPACE"

                    echo "Order Service deployment verification completed."
                '''
            }
        }
    }

    post {
        success {
            echo """
            ==================================================
            CARTNOVA ORDER SERVICE CI/CD PIPELINE SUCCESS
            ==================================================
            Build Number: ${BUILD_NUMBER}
            Image: ${IMAGE_URI}:${BUILD_NUMBER}
            Namespace: ${K8S_NAMESPACE}
            ==================================================
            """
        }

        failure {
            echo 'CartNova Order Service CI/CD pipeline failed. Check the stage logs.'
        }

        always {
            sh '''
                rm -f "$K8S_CONFIG"
            '''
        }
    }
}

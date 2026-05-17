pipeline {
    agent {
        kubernetes {
            cloud 'skala'
            yaml """
apiVersion: v1
kind: Pod
metadata:
  labels:
    jenkins: springboot-kaniko-build
spec:
  restartPolicy: Never
  serviceAccountName: jenkins
  imagePullSecrets:
    - name: amdp-registry-secret
  volumes:
    - name: ws
      emptyDir: {}
    - name: kaniko-secret
      secret:
        secretName: amdp-registry-secret
        items:
        - key: .dockerconfigjson
          path: config.json
  containers:
    - name: jnlp
      image: jenkins/inbound-agent:latest
      resources:
        requests:
          cpu: "30m"
          memory: "256Mi"
        limits:
          cpu: "200m"
          memory: "512Mi"
      volumeMounts:
        - name: ws
          mountPath: /home/jenkins/agent

    - name: git
      image: bitnami/git:latest
      resources:
        requests:
          cpu: "20m"
          memory: "64Mi"
        limits:
          cpu: "100m"
          memory: "128Mi"
      command: ["sh","-c"]
      args: ["cat"]
      tty: true
      volumeMounts:
        - name: ws
          mountPath: /home/jenkins/agent

    - name: kaniko
      image: gcr.io/kaniko-project/executor:debug
      resources:
        requests:
          cpu: "50m"
          memory: "512Mi"
        limits:
          cpu: "500m"
          memory: "2Gi"
      command: ["/busybox/sh","-c"]
      args: ["cat"]
      tty: true
      env:
        - name: DOCKER_CONFIG
          value: /kaniko/.docker
      volumeMounts:
        - name: ws
          mountPath: /home/jenkins/agent
        - name: kaniko-secret
          mountPath: /kaniko/.docker
          readOnly: true

    - name: kubectl
      image: bitnami/kubectl:latest
      resources:
        requests:
          cpu: "20m"
          memory: "64Mi"
        limits:
          cpu: "100m"
          memory: "128Mi"
      command: ["sh","-c"]
      args: ["cat"]
      tty: true
      volumeMounts:
        - name: ws
          mountPath: /home/jenkins/agent
"""
        }
    }

    environment {
        // Git Configuration
        GIT_URL    = 'https://github.com/skala2-grit/Grit-backend.git'
        GIT_BRANCH = 'main'
        GIT_ID     = 'skala-github-id'  // TODO: Update this credential in Jenkins with valid GitHub PAT

        // Image Registry Configuration
        IMAGE_REGISTRY_URL     = 'amdp-registry.skala-ai.com'
        IMAGE_REGISTRY_PROJECT = 'skala25a'
        IMAGE_NAME             = 'sk083-springboot'
        IMAGE_TAG              = '1.0.0'

        // Build Context (empty string = build from repository root)
        BUILD_CONTEXT = ''

        // Kubernetes Configuration
        K8S_NAMESPACE = 'skala-practice'
        APP_NAME      = 'sk083-springboot'
    }

    options {
        disableConcurrentBuilds()
        timestamps()
    }

    stages {
        stage('Clone Repository') {
            steps {
                container('git') {
                    dir("${env.WORKSPACE}") {
                        script {
                            echo "Cloning repository from ${GIT_URL}..."
                            git branch: "${GIT_BRANCH}",
                                url: "${GIT_URL}",
                                credentialsId: "${GIT_ID}"
                        }
                    }
                }
            }
        }

        stage('Compute Image Meta') {
            steps {
                container('git') {
                    script {
                        // Generate unique hash for this build
                        def hashcode = sh(
                            script: "date +%s%N | sha256sum | cut -c1-12",
                            returnStdout: true
                        ).trim()

                        env.FINAL_IMAGE_TAG = "${IMAGE_TAG}-${hashcode}"
                        env.IMAGE_REGISTRY   = "${env.IMAGE_REGISTRY_URL}/${env.IMAGE_REGISTRY_PROJECT}"
                        env.REG_HOST         = env.IMAGE_REGISTRY_URL
                        env.SPRINGBOOT_IMAGE_REF = "${env.IMAGE_REGISTRY}/${IMAGE_NAME}:${env.FINAL_IMAGE_TAG}"
                        env.SPRINGBOOT_IMAGE_LATEST = "${env.IMAGE_REGISTRY}/${IMAGE_NAME}:latest"

                        echo "=========================================="
                        echo "Build Information"
                        echo "=========================================="
                        echo "Registry Host: ${env.REG_HOST}"
                        echo "Image Tag: ${env.FINAL_IMAGE_TAG}"
                        echo "Image Reference: ${env.SPRINGBOOT_IMAGE_REF}"
                        echo "Latest Tag: ${env.SPRINGBOOT_IMAGE_LATEST}"
                        echo "=========================================="
                    }
                }
            }
        }

        stage('Build Docker Image') {
            steps {
                container('kaniko') {
                    dir("${env.WORKSPACE}") {
                        script {
                            echo "Building Spring Boot Docker image with Kaniko..."
                            sh """
                                set -eux
                                /kaniko/executor \
                                    --dockerfile=Dockerfile \
                                    --context=\${PWD} \
                                    --snapshot-mode=redo \
                                    --destination=\${SPRINGBOOT_IMAGE_REF} \
                                    --destination=\${SPRINGBOOT_IMAGE_LATEST} \
                                    --cache=true \
                                    --cache-ttl=24h \
                                    --force
                            """
                            echo "Docker image built successfully!"
                        }
                    }
                }
            }
        }

        stage('Update K8s Manifests & Push to Git') {
            steps {
                // Commit and push changes
                withCredentials([usernamePassword(
                    credentialsId: "${env.GIT_ID}",
                    usernameVariable: 'GIT_PUSH_USER',
                    passwordVariable: 'GIT_PUSH_PASSWORD'
                )]) {
                    container('git') {
                        dir("${env.WORKSPACE}") {
                            script {
                                echo "=========================================="
                                echo "Updating K8s Manifests (GitOps)"
                                echo "=========================================="

                                env.GIT_REPO_PATH = env.GIT_URL.replaceFirst(/^https?:\/\//, '')
                                sh """
                                    set -eux

                                    # Configure git
                                    git config --global --add safe.directory '*'
                                    git config --global user.name "skala-gitops"
                                    git config --global user.email "skala@skala-ai.com"

                                    # CRITICAL: Fetch and checkout FIRST, BEFORE modifying files
                                    echo "=========================================="
                                    echo "Step 1: Fetching latest code from Git"
                                    echo "=========================================="
                                    git fetch origin || true
                                    git checkout ${GIT_BRANCH} || git checkout -B ${GIT_BRANCH} origin/${GIT_BRANCH}
                                    git pull origin ${GIT_BRANCH} || true

                                    # NOW it's safe to modify files
                                    echo ""
                                    echo "=========================================="
                                    echo "Step 2: Updating deployment.yaml"
                                    echo "=========================================="
                                    echo "BEFORE update:"
                                    grep 'image:' ./k8s/deployment.yaml || true

                                    # Update deployment manifest with new image tag
                                    sed -i "s|image: ${IMAGE_REGISTRY}/${IMAGE_NAME}:.*|image: ${IMAGE_REGISTRY}/${IMAGE_NAME}:${FINAL_IMAGE_TAG}|g" ./k8s/deployment.yaml

                                    echo ""
                                    echo "AFTER update:"
                                    grep 'image:' ./k8s/deployment.yaml || true

                                    # Git add and commit
                                    echo ""
                                    echo "=========================================="
                                    echo "Step 3: Staging changes"
                                    echo "=========================================="
                                    git add ./k8s/deployment.yaml

                                    echo "Git status:"
                                    git status --short

                                    echo ""
                                    echo "Staged changes:"
                                    git diff --cached ./k8s/deployment.yaml || echo "No differences found"

                                    # Commit and push
                                    echo ""
                                    echo "=========================================="
                                    echo "Step 4: Committing and pushing"
                                    echo "=========================================="
                                    if ! git diff --cached --quiet; then
                                        git commit -m "[AUTO] Update Springboot deployment with image ${FINAL_IMAGE_TAG}"
                                        git remote set-url origin https://\$GIT_PUSH_USER:\$GIT_PUSH_PASSWORD@${GIT_REPO_PATH}
                                        git push origin ${GIT_BRANCH}

                                        echo ""
                                        echo "✅ SUCCESS: Changes pushed to Git!"
                                        echo "New image: ${IMAGE_REGISTRY}/${IMAGE_NAME}:${FINAL_IMAGE_TAG}"
                                    else
                                        echo ""
                                        echo "⚠️  WARNING: No changes detected"
                                        echo "This might mean the image tag is already up to date"
                                    fi
                                """
                            }
                        }
                    }
                }
            }
        }

    }

    post {
        success {
            script {
                echo "=========================================="
                echo "Pipeline Completed Successfully!"
                echo "=========================================="
                echo "Image Tag: ${env.FINAL_IMAGE_TAG}"
                echo "Application URL: https://grit.skala25a.project.skala-ai.com/springboot"
                echo "Swagger UI: https://grit.skala25a.project.skala-ai.com/springboot/swagger-ui/index.html"
                echo "=========================================="
            }
        }
        failure {
            script {
                echo "=========================================="
                echo "Pipeline Failed!"
                echo "=========================================="
                echo "Check the logs above for error details."
                echo "=========================================="
            }
        }
        always {
            script {
                echo "Pipeline execution completed."
            }
        }
    }
}

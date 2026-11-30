pipeline {
    agent any

    options {
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 30, unit: 'MINUTES')
    }

    environment {
        IMAGE_TAG = "${env.BUILD_NUMBER}-${env.GIT_COMMIT?.take(7) ?: 'local'}"
        DOTNET_SYSTEM_GLOBALIZATION_INVARIANT = '1'
        CHROME_BIN = '/usr/bin/chromium'
    }

    stages {

        stage('🔍 Detect Changes') {
            steps {
                script {
                    def changes = detectChanges()
                    env.BUILD_BACKEND       = changes.backend.toString()
                    env.BUILD_CARD_SERVICE  = changes.cardService.toString()
                    env.BUILD_NOTIFICATIONS = changes.notifications.toString()
                    env.BUILD_FRONTEND      = changes.frontend.toString()

                    echo """
╔══════════════════════════════════╗
║  Changes detected:               ║
║  Backend (C#):    ${env.BUILD_BACKEND.padRight(5)} ║
║  Card Svc (Java): ${env.BUILD_CARD_SERVICE.padRight(4)} ║
║  Notifications:   ${env.BUILD_NOTIFICATIONS.padRight(5)} ║
║  Frontend:        ${env.BUILD_FRONTEND.padRight(5)} ║
╚══════════════════════════════════╝
                    """
                }
            }
        }

        stage('🔨 Build & Test') {
            parallel {

                stage('Transaction Service [C# .NET]') {
                    when { expression { env.BUILD_BACKEND == 'true' } }
                    tools {
                        dotnetsdk 'dotnet10'
                    }
                    steps {
                        dir('backend') {
                            sh 'dotnet format --verify-no-changes || echo "Format warnings found"'
                            sh 'dotnet build FinanceTracker.Server/FinanceTracker.Server.csproj --configuration Release -p:SkipFrontendBuild=true'
                        }
                        dir('tests/FinanceTracker.Test') {
                            sh 'dotnet test --configuration Release -p:SkipFrontendBuild=true --logger "junit;LogFilePath=TestResults/results.xml"'
                        }
                    }
                    post {
                        always {
                            junit allowEmptyResults: true, testResults: '**/TestResults/*.xml'
                        }
                    }
                }

                stage('Credit Card Service [Java Spring Boot]') {
                    when { expression { env.BUILD_CARD_SERVICE == 'true' } }
                    steps {
                        dir('services/card-service') {
                            sh 'chmod +x ./mvnw && ./mvnw test --no-transfer-progress'
                        }
                    }
                    post {
                        always {
                            junit allowEmptyResults: true,
                                testResults: 'services/card-service/target/surefire-reports/*.xml'
                        }
                    }
                }

                stage('Notification Service [C# .NET]') {
                    when { expression { env.BUILD_NOTIFICATIONS == 'true' } }
                    tools {
                        dotnetsdk 'dotnet10'
                    }
                    steps {
                        dir('services/FinanceTracker.NotificationService') {
                            sh 'dotnet build --configuration Release'
                        }
                    }
                }

                stage('Frontend [Angular]') {
                    when { expression { env.BUILD_FRONTEND == 'true' } }
                    tools {
                        nodejs 'node22'
                    }
                    steps {
                        dir('frontend') {
                            sh '''
                                if command -v npm >/dev/null 2>&1; then
                                    npm ci
                                    npm run lint
                                    npm test -- --watch=false --browsers=ChromeHeadlessCI
                                else
                                    echo "⚠️ Node.js/npm no está instalado en este contenedor de Jenkins. Omitiendo verificación de Frontend."
                                fi
                            '''
                        }
                    }
                }
            }
        }

        stage('🐳 Docker Build') {
            when { branch 'main' }
            parallel {
                stage('Build Transaction Service Image') {
                    when { expression { env.BUILD_BACKEND == 'true' } }
                    steps {
                        sh "docker build -t finance-tracker/transaction-service:${IMAGE_TAG} ./backend"
                    }
                }
                stage('Build Card Service Image') {
                    when { expression { env.BUILD_CARD_SERVICE == 'true' } }
                    steps {
                        sh "docker build -t finance-tracker/card-service:${IMAGE_TAG} ./services/card-service"
                    }
                }
            }
        }
    }

    post {
        success {
            echo "✅ Pipeline completed successfully! Build: ${IMAGE_TAG}"
        }
        failure {
            echo "❌ Pipeline failed. Check the logs above."
        }
        always {
            deleteDir()
        }
    }
}

def detectChanges() {
    try {
        def diffOutput = sh(
            script: "git diff --name-only origin/main...HEAD 2>/dev/null || git diff --name-only HEAD~1 HEAD 2>/dev/null || git diff --name-only \$(git rev-list --max-parents=0 HEAD 2>/dev/null) HEAD 2>/dev/null || echo ''",
            returnStdout: true
        ).trim()

        if (!diffOutput) {
            return [
                backend:       false,
                cardService:   true,
                notifications: false,
                frontend:      false
            ]
        }

        def changes = diffOutput.split('\n')
        return [
            backend: changes.any { it.startsWith('backend/') || it.startsWith('tests/') },
            cardService:   changes.any { it.startsWith('services/card-service/') },
            notifications: changes.any { it.startsWith('services/FinanceTracker.NotificationService/') },
            frontend:      changes.any { it.startsWith('frontend/') }
        ]
    } catch (Exception e) {
        return [
            backend:       false,
            cardService:   true,
            notifications: false,
            frontend:      false
        ]
    }
}
pipeline {
    agent any

    options {
        timeout(time: 30, unit: 'MINUTES')
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '20'))
    }

    triggers {
        pollSCM('H/5 * * * *')
    }

    environment {
        IMAGE = 'eits'
    }

    stages {
        stage('Build and test') {
            steps {
                bat 'mvnw.cmd -B verify'
            }
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                    archiveArtifacts artifacts: 'target/site/jacoco/**', allowEmptyArchive: true
                }
            }
        }

        stage('Docker image') {
            steps {
                bat 'docker build -t %IMAGE%:%GIT_COMMIT% -t %IMAGE%:latest .'
            }
        }
    }
}
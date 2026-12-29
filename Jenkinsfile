// --- Jenkins CI pipeline (Lab 1.5) ------------------------------------------
//
// Runs JUnit 5 tests inside the prebuilt `matrix-app:1.0` Docker image in
// offline Maven mode and publishes Surefire XML reports to Jenkins.
//
// Related files
//   - docker/Dockerfile builds the `matrix-app:1.0` image with cached deps.
//   - pom.xml configures maven-surefire-plugin and JUnit 5.

pipeline {
    agent any

    stages {
        stage('Run Unit Tests in Docker') {
            steps {
                sh '''
                    rm -rf surefire-reports && mkdir -p surefire-reports
                    docker run --rm -v "$WORKSPACE/surefire-reports:/reports" matrix-app:1.0 \
                        sh -c 'mvn -B -o test; STATUS=$?; cp -r target/surefire-reports/*.xml /reports/ 2>/dev/null || true; exit $STATUS'
                '''
            }
        }
    }

    post {
        always {
            junit 'surefire-reports/*.xml'
        }
    }
}

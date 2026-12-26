# A Jenkins with just enough plugins to validate the Jenkinsfile in CI.
FROM jenkins/jenkins:lts-jdk21
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false"
RUN jenkins-plugin-cli --plugins workflow-aggregator pipeline-model-definition junit credentials-binding

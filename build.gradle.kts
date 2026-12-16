plugins {
    id("org.springframework.boot") version "3.3.2"
    id("io.spring.dependency-management") version "1.1.6"
    java
    id("com.google.cloud.tools.jib") version "3.4.0"
}

group = "com.example"
version = "1.0.0-SNAPSHOT"
java.sourceCompatibility = JavaVersion.VERSION_21

repositories {
    mavenCentral()
    maven { url = uri("https://repo.spring.io/milestone") }
    maven { url = uri("https://repo.spring.io/snapshot") }
}

dependencyManagement {
    imports {
        mavenBom("org.springframework.cloud:spring-cloud-dependencies:2023.0.3")
    }
}

dependencies {
    // Spring Boot Starters
    implementation("org.springframework.boot:spring-boot-starter-webflux")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-aop")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-websocket")

    // Spring Cloud
    implementation("org.springframework.cloud:spring-cloud-starter-config")
    implementation("org.springframework.cloud:spring-cloud-starter-kubernetes-fabric8")
    // Sleuth is replaced by Micrometer Tracing in Spring Boot 3

    // Observability
    implementation("io.micrometer:micrometer-registry-prometheus")
    implementation("io.micrometer:micrometer-tracing-bridge-brave")
    implementation("io.zipkin.reporter2:zipkin-reporter-brave")

    // JSON & Serialization
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")

    // LLM / AI Integration (using stable versions)
    implementation("org.springframework.ai:spring-ai-openai-spring-boot-starter:1.0.0-M4")

    // Kafka (for event streaming)
    implementation("org.springframework.kafka:spring-kafka")

    // Resilience
    implementation("io.github.resilience4j:resilience4j-spring-boot3:2.2.0")
    // resilience4j-micrometer has version conflicts with Spring Boot 3.3, using Spring Boot managed version

    // JWT
    implementation("io.jsonwebtoken:jjwt-api:0.12.5")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.12.5")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.12.5")

    // Database (optional, for persistence)
    runtimeOnly("org.postgresql:postgresql")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("com.zaxxer:HikariCP")

    // Testing
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.mockito:mockito-junit-jupiter")
    testImplementation("org.testcontainers:junit-jupiter:1.20.1")
    testImplementation("org.testcontainers:postgresql:1.20.1")
    testImplementation("org.testcontainers:kafka:1.20.1")
    testImplementation("io.rest-assured:rest-assured:5.5.0")
    testImplementation("io.projectreactor:reactor-test")
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed", "standardOut", "standardError")
    }
}

// tasks.named<org.springframework.boot.gradle.tasks.buildimage.BuildImage>("bootBuildImage") {
//     builder = "paketobuildpacks/builder:tiny"
//     environment["BP_JVM_VERSION"] = "21"
// }
//
// tasks.named<com.google.cloud.tools.jib.gradle.BuildImage>("jib") {
//     from = com.google.cloud.tools.jib.api.ImageReference.of("eclipse-temurin:21-jre-alpine")
//     to = com.google.cloud.tools.jib.api.ImageReference.of("ghcr.io/guptamohit004/mcp-server-boilerplate")
//     tags = listOf(version.toString(), "latest")
//     container {
//         ports = setOf(8080)
//         environment = mapOf("SPRING_PROFILES_ACTIVE" to "production")
//         jvmFlags = listOf("-XX:MaxRAMPercentage=75", "-XX:+UseContainerSupport")
//     }
// }


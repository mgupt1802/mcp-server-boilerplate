pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven { url = uri("https://repo.spring.io/milestone") }
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.namespace == "org.springframework.boot") {
                useModule("org.springframework.boot:spring-boot-gradle-plugin:3.3.2")
            }
        }
    }
}

rootProject.name = "mcp-server-boilerplate"
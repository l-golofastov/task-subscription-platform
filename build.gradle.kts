import io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.3.21" apply false
    kotlin("plugin.spring") version "2.3.21" apply false
    kotlin("plugin.jpa") version "2.3.21" apply false
    id("org.springframework.boot") version "4.0.6" apply false
    id("io.spring.dependency-management") version "1.1.7" apply false
}

group = "com.example.platform"
version = "0.1.0"

val springBootVersion = "4.0.6"
val kotlinVersion = "2.3.21"
val springdocVersion = "3.0.3"
val testcontainersVersion = "1.21.4"

subprojects {
    group = rootProject.group
    version = rootProject.version

    apply(plugin = "org.jetbrains.kotlin.jvm")
    apply(plugin = "org.jetbrains.kotlin.plugin.spring")
    apply(plugin = "io.spring.dependency-management")

    extensions.configure<DependencyManagementExtension> {
        imports {
            mavenBom("org.springframework.boot:spring-boot-dependencies:$springBootVersion")
            mavenBom("org.testcontainers:testcontainers-bom:$testcontainersVersion")
        }
    }

    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") {
                useTarget("${requested.group}:${requested.name}:$kotlinVersion")
                because("Kotlin Gradle Plugin, compiler and runtime artifacts must stay aligned")
            }
        }
    }

    extensions.configure<KotlinJvmProjectExtension> {
        jvmToolchain(25)
    }

    tasks.withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
            freeCompilerArgs.addAll("-Xjsr305=strict")
        }
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }

    dependencies {
        add("kotlinBuildToolsApiClasspath", "org.jetbrains.kotlin:kotlin-build-statistics:$kotlinVersion")
        add("implementation", "com.fasterxml.jackson.module:jackson-module-kotlin")
        add("implementation", "org.jetbrains.kotlin:kotlin-reflect:$kotlinVersion")
        add("testImplementation", "org.assertj:assertj-core")
        add("testImplementation", "org.junit.jupiter:junit-jupiter")
        add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
    }
}

project(":common") {
    apply(plugin = "java-library")

    dependencies {
        add("api", "org.springframework.boot:spring-boot-starter-webmvc")
        add("api", "org.springframework.boot:spring-boot-starter-validation")
        add("api", "org.springframework.data:spring-data-commons")
    }
}

configure(listOf(project(":file-task-service"), project(":subscription-service"))) {
    apply(plugin = "org.springframework.boot")
    apply(plugin = "org.jetbrains.kotlin.plugin.jpa")

    dependencies {
        add("implementation", project(":common"))
        add("implementation", "org.springframework.boot:spring-boot-starter-actuator")
        add("implementation", "org.springframework.boot:spring-boot-starter-data-jpa")
        add("implementation", "org.springframework.boot:spring-boot-starter-liquibase")
        add("implementation", "org.springframework.boot:spring-boot-starter-validation")
        add("implementation", "org.springframework.boot:spring-boot-starter-webmvc")
        add("implementation", "org.jetbrains.kotlinx:kotlinx-coroutines-core")
        add("implementation", "org.jetbrains.kotlinx:kotlinx-coroutines-jdk8")
        add("implementation", "org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
        add("runtimeOnly", "org.postgresql:postgresql")
        add("testImplementation", "org.springframework.boot:spring-boot-starter-test")
        add("testImplementation", "org.testcontainers:junit-jupiter")
        add("testImplementation", "org.testcontainers:postgresql")
    }
}

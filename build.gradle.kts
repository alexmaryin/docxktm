plugins {
    kotlin("jvm") version "2.4.0"
    id("com.vanniktech.maven.publish") version "0.34.0"
}

repositories {
    mavenCentral()
}

group = "io.github.alexmaryin"
version = "1.3.6"

dependencies {
    api("org.docx4j:docx4j-JAXB-ReferenceImpl:17.3.8")
    implementation("org.mvel:mvel2:2.6.0.Final")
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")

    testImplementation(kotlin("test"))
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()
    coordinates(group.toString(), "docxktm", version.toString())
    pom {
        name = "DocxKtm"
        description = "Create, open edit docx files, populate templates with intuitive DSL"
        inceptionYear = "2025"
        url = "https://github.com/alexmaryin/docxktm"
        licenses {
            license {
                name = "Apache 2.0"
                url = "http://www.apache.org/licenses/LICENSE-2.0"
            }
        }
        developers {
            developer {
                id = "alexmaryin"
                name = "Alex Maryin"
                email = "java.ul@gmail.com"
            }
        }
        scm {
            url = "https://github.com/alexmaryin/docxktm"
        }
        properties.put("kotlin.minimum.version", "2.4.0")
    }
}

tasks.test {
    useJUnitPlatform()
    filter {
        isFailOnNoMatchingTests = false
        excludeTestsMatching("*TemplatesPerformanceTests")
    }
}

tasks.register<JavaExec>("demo") {
    group = "documentation"
    description = "Generates demo/all-features-demo.docx showcasing all DocxKtm features."
    dependsOn(tasks.testClasses)
    mainClass.set("io.github.alexmaryin.docxktm.demo.AllFeaturesDemoKt")
    classpath = sourceSets.test.get().runtimeClasspath
}

tasks.register<Test>("performanceTest") {
    group = "verification"
    description = "Runs the opt-in template performance benchmark."
    useJUnitPlatform()
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    include("**/TemplatesPerformanceTests.class")
}

kotlin {
    jvmToolchain(17)
}
java {
    withSourcesJar()
}
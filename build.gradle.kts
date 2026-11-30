import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinJvm
import com.vanniktech.maven.publish.SourcesJar

plugins {
	kotlin("jvm") version "2.3.0"
	id("dev.detekt") version "2.0.0-alpha.2"
	id("org.jetbrains.dokka") version "2.1.0"
	id("org.jetbrains.dokka-javadoc") version "2.1.0"
	id("org.jetbrains.kotlinx.kover") version "0.9.4"
	id("com.vanniktech.maven.publish") version "0.37.0"
}

group = "org.khorum.oss.spektr"
// -Psnapshot=true publishes VERSION-SNAPSHOT to the Central Portal snapshot repository.
val isSnapshot = providers.gradleProperty("snapshot").orNull == "true"
version = file("VERSION").readText().trim() + if (isSnapshot) "-SNAPSHOT" else ""

repositories {
	mavenCentral()
}

val loggingVersion = "4.0.0-beta-2"

dependencies {
	implementation("io.github.microutils:kotlin-logging:$loggingVersion")

	testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

mavenPublishing {
	// Builds the -sources.jar and the Dokka -javadoc.jar that Maven Central requires.
	configure(
		KotlinJvm(
			javadocJar = JavadocJar.Dokka("dokkaGeneratePublicationJavadoc"),
			sourcesJar = SourcesJar.Sources(),
		)
	)

	coordinates("org.khorum.oss.spektr", "spektr-dsl", version.toString())

	// Central Portal upload. Needs the mavenCentralUsername / mavenCentralPassword Gradle
	// properties (a Portal user token). `publishToMavenCentral` uploads and leaves the
	// deployment in the Portal for review; `publishAndReleaseToMavenCentral` also releases it.
	publishToMavenCentral()

	// Central requires signatures. Sign only when a key is supplied (CI passes it as
	// ORG_GRADLE_PROJECT_signingInMemoryKey), so publishToMavenLocal works without one.
	if (!providers.gradleProperty("signingInMemoryKey").orNull.isNullOrBlank()) {
		signAllPublications()
	}

	pom {
		name.set("Spektr DSL")
		description.set("A DSL library for creating Spektr APIs.")
		url.set("https://github.com/khorum-tech/spektr-dsl")

		licenses {
			license {
				name.set("MIT License")
				url.set("https://opensource.org/license/mit")
			}
		}

		developers {
			developer {
				id.set("khorum-tech")
				name.set("Khorum")
				organization.set("Khorum")
				organizationUrl.set("https://github.com/khorum-tech")
			}
		}

		scm {
			url.set("https://github.com/khorum-tech/spektr-dsl")
			connection.set("scm:git:https://github.com/khorum-tech/spektr-dsl.git")
			developerConnection.set("scm:git:ssh://git@github.com/khorum-tech/spektr-dsl.git")
		}
	}
}

tasks.test {
	useJUnitPlatform()
}

detekt {
	buildUponDefaultConfig = true
	allRules = false
	config.setFrom(files("$rootDir/detekt.yml"))
	source.setFrom("src/main/kotlin")
	parallel = true
}

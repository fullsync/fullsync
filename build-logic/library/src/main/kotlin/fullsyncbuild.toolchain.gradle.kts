plugins {
	`jvm-toolchains`
}

val applicationJava = JavaLanguageVersion.of(versionCatalogs.named("libs").findVersion("java").get().requiredVersion)

plugins.withType<JavaBasePlugin>().configureEach {
	extensions.configure<JavaPluginExtension> {
		toolchain {
			languageVersion = applicationJava
		}
	}
}

tasks.withType<JavaCompile>().configureEach {
	options.release = applicationJava.asInt()
}

// projects without the java plugin would run JavaExec on the JVM running Gradle
tasks.withType<JavaExec>().configureEach {
	javaLauncher = javaToolchains.launcherFor {
		languageVersion = applicationJava
	}
}

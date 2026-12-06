// Makes every build of this repository, including build-logic, resolve from the offline repository only:
//   ./gradlew --offline --init-script gradle/offline.init.gradle.kts build
// The repository is created by ./gradlew updateOfflineRepository

val rootGradle = generateSequence(gradle) { it.parent }.last()
val offlineRepositoryKey = "offlineRepository"

fun RepositoryHandler.redirectToOfflineRepository() {
	configureEach {
		if (this is MavenArtifactRepository) {
			setUrl(rootGradle.extra[offlineRepositoryKey]!!)
		}
	}
}

fun RepositoryHandler.useOfflineRepository() {
	maven {
		name = offlineRepositoryKey
	}
	redirectToOfflineRepository()
}

beforeSettings {
	if (gradle == rootGradle) {
		val offlineRepositoryRoot = providers.gradleProperty("offlineRepositoryRoot").get()
		rootGradle.extra[offlineRepositoryKey] = rootDir.resolve(offlineRepositoryRoot).toURI()
	}
	pluginManagement.repositories.useOfflineRepository()
	dependencyResolutionManagement.repositories.useOfflineRepository()
}

allprojects {
	buildscript.repositories.redirectToOfflineRepository()
	repositories.redirectToOfflineRepository()
}

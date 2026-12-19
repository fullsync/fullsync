pluginManagement {
	includeBuild("build-logic")
	// TODO: move this to the build-logic project?
	repositories {
		mavenCentral()
		gradlePluginPortal()
	}
}

dependencyResolutionManagement {
	repositories {
		mavenCentral()
	}
}

plugins {
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "FullSync"
include("fullsync-assets")
include("fullsync-build-utils")
include("fullsync-core")
include("fullsync-ui")
include("fullsync-utils")
include("fullsync-launcher")
include("fullsync-logger")

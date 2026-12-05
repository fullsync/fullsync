pluginManagement {
	includeBuild("build-logic")
	// TODO: move this to the build-logic project?
	repositories {
		maven {
			url = uri("offline-repository")
		}
		mavenCentral()
		gradlePluginPortal()
	}
}

dependencyResolutionManagement {
	repositories {
		maven {
			url = uri("offline-repository")
		}
		mavenCentral()
		// The Windows launcher and the JDK its Java runtime is linked from are plain downloads without metadata.
		exclusiveContent {
			forRepository {
				ivy {
					name = "roast releases"
					url = uri("https://github.com/fourlastor-alexandria/roast/releases/download")
					patternLayout {
						artifact("v[revision]/[module].[ext]")
					}
					metadataSources {
						artifact()
					}
				}
			}
			filter {
				includeGroup("fourlastor-alexandria.roast")
			}
		}
		exclusiveContent {
			forRepository {
				ivy {
					name = "Temurin releases"
					url = uri("https://api.adoptium.net/v3/binary/version")
					patternLayout {
						artifact("jdk-[revision]/[module]/[classifier]/jdk/hotspot/normal/eclipse")
					}
					metadataSources {
						artifact()
					}
				}
			}
			filter {
				includeGroup("net.adoptium.temurin")
			}
		}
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
include("fullsync-logger")

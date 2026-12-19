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
		// SWTBot is only published as an Eclipse p2 site, which Gradle can not resolve natively.
		// The bundle qualifier (build timestamp) is passed as the classifier.
		ivy {
			name = "swtbot"
			url = uri("https://download.eclipse.org/technology/swtbot/releases")
			patternLayout {
				artifact("[revision]/plugins/[module]_[revision].[classifier].[ext]")
			}
			metadataSources {
				artifact()
			}
			content {
				includeGroup("org.eclipse.swtbot")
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
include("fullsync-launcher")
include("fullsync-logger")

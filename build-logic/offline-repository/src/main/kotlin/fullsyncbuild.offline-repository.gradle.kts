import net.sourceforge.fullsync.build.UpdateOfflineRepository

tasks.register<UpdateOfflineRepository>("updateOfflineRepository") {
	description = "Download everything the build needs into a Maven repository for building without network access"
	buildTasks.convention(listOf("build", "assembleDist", "jacocoRootReport"))
	gradleInstallation.fileValue(gradle.gradleHomeDir)
	sourceDirectory = layout.settingsDirectory
	workDirectory = layout.buildDirectory.dir(name)
	repository = layout.settingsDirectory.dir(providers.gradleProperty("offlineRepositoryRoot"))
}

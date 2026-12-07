package net.sourceforge.fullsync.build

import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RelativePath
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.process.ExecOperations

/**
 * Runs the build with an empty Gradle user home and turns everything it downloaded into a Maven repository.
 *
 * Taking the files from the dependency cache covers what no single project knows about: the plugins of the
 * settings scripts, the dependencies of build-logic and whatever plugins resolve while their tasks run.
 */
@UntrackedTask(because = "the result depends on the content of the remote repositories")
abstract class UpdateOfflineRepository @Inject constructor(
	private val execOperations: ExecOperations,
	private val fileSystemOperations: FileSystemOperations,
) : DefaultTask() {
	/** the tasks an offline build has to be able to run */
	@get:Input
	abstract val buildTasks: ListProperty<String>

	@get:Internal
	abstract val gradleInstallation: DirectoryProperty

	@get:Internal
	abstract val sourceDirectory: DirectoryProperty

	@get:Internal
	abstract val workDirectory: DirectoryProperty

	@get:OutputDirectory
	abstract val repository: DirectoryProperty

	@TaskAction
	fun update() {
		val gradleUserHome = workDirectory.dir("gradle-user-home")
		fileSystemOperations.delete { delete(workDirectory) }
		val launcher = if (System.getProperty("os.name").startsWith("Windows")) "bin/gradle.bat" else "bin/gradle"
		execOperations.exec {
			workingDir = sourceDirectory.get().asFile
			executable = gradleInstallation.file(launcher).get().asFile.path
			args("--gradle-user-home", gradleUserHome.get().asFile.path)
			args("--project-cache-dir", workDirectory.dir("project-cache").get().asFile.path)
			args("--no-daemon", "--rerun-tasks")
			args(buildTasks.get())
		}
		fileSystemOperations.sync {
			// caches/modules-2/files-2.1/<group>/<module>/<version>/<hash>/<file>
			from(gradleUserHome.map { it.dir("caches") }) {
				include("modules-*/files-*/*/*/*/*/*")
			}
			into(repository)
			eachFile {
				val (group, module, version, _, file) = relativePath.segments.drop(2)
				relativePath = RelativePath(true, *group.split('.').toTypedArray(), module, version, file)
			}
			includeEmptyDirs = false
		}
	}
}

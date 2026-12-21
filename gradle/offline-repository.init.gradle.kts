import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Base64
import java.util.HexFormat
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.locks.ReentrantLock
import java.util.function.Function
import kotlin.concurrent.withLock

abstract class RecordingProxy : BuildService<RecordingProxy.Parameters>, AutoCloseable {
	interface Parameters : BuildServiceParameters {
		val repository: DirectoryProperty
	}

	// other local processes must not be able to make the proxy fetch and store files
	private val secret = UUID.randomUUID().toString()
	private val checksumAlgorithms = mapOf("md5" to "MD5", "sha1" to "SHA-1", "sha256" to "SHA-256", "sha512" to "SHA-512")
	private val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
	private val executor = Executors.newVirtualThreadPerTaskExecutor()
	private val locks = ConcurrentHashMap<Path, ReentrantLock>()
	private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)

	init {
		server.createContext("/$secret/") { exchange ->
			exchange.use {
				try {
					handle(it)
				}
				catch (e: Exception) {
					it.sendResponseHeaders(500, -1)
				}
			}
		}
		server.executor = executor
		server.start()
	}

	fun mirror(upstream: URI): URI {
		val encodedUpstream = Base64.getUrlEncoder().withoutPadding().encodeToString(upstream.toString().trimEnd('/').toByteArray())
		return URI("http://${server.address.hostString}:${server.address.port}/$secret/$encodedUpstream/")
	}

	private fun handle(exchange: HttpExchange) {
		val (encodedUpstream, requestedPath) = exchange.requestURI.rawPath.removePrefix("/$secret/").split('/', limit = 2)
		val upstream = String(Base64.getUrlDecoder().decode(encodedUpstream))
		val checksumAlgorithm = checksumAlgorithms[requestedPath.substringAfterLast('.')]
		// Gradle only asks for the checksum of a file it has in its cache, the repository needs the file itself
		val path = if (checksumAlgorithm != null) requestedPath.substringBeforeLast('.') else requestedPath
		val root = parameters.repository.get().asFile.toPath()
		val file = root.resolve(path).normalize()
		require(file.startsWith(root))
		val status = locks.computeIfAbsent(file) { ReentrantLock() }.withLock { download(URI("$upstream/$path"), file) }
		if (status != 200) {
			exchange.sendResponseHeaders(status, -1)
			return
		}
		val checksum = checksumAlgorithm?.let {
			HexFormat.of().formatHex(MessageDigest.getInstance(it).digest(Files.readAllBytes(file))).toByteArray()
		}
		val length = checksum?.size?.toLong() ?: Files.size(file)
		if (exchange.requestMethod == "HEAD") {
			exchange.responseHeaders.add("Content-Length", length.toString())
			exchange.sendResponseHeaders(200, -1)
			return
		}
		exchange.sendResponseHeaders(200, length)
		exchange.responseBody.use { body ->
			if (checksum != null) body.write(checksum) else Files.copy(file, body)
		}
	}

	private fun download(source: URI, file: Path): Int {
		// the list of available versions changes over time, everything else in a Maven repository does not
		if (Files.isRegularFile(file) && file.fileName.toString() != "maven-metadata.xml") {
			return 200
		}
		val download = Files.createTempFile("offline-repository", null)
		try {
			val response = client.send(HttpRequest.newBuilder(source).build(), HttpResponse.BodyHandlers.ofFile(download))
			if (response.statusCode() == 200) {
				Files.createDirectories(file.parent)
				Files.move(download, file, StandardCopyOption.REPLACE_EXISTING)
			}
			return response.statusCode()
		}
		finally {
			Files.deleteIfExists(download)
		}
	}

	override fun close() {
		server.stop(0)
		executor.close()
		client.close()
	}
}

val rootGradle = generateSequence(gradle) { it.parent }.last()
val redirectKey = "offlineRepositoryRedirect"

fun RepositoryHandler.redirect() {
	configureEach {
		if (this is MavenArtifactRepository) {
			@Suppress("UNCHECKED_CAST")
			url = (rootGradle.extra[redirectKey] as Function<URI, URI>).apply(url)
			isAllowInsecureProtocol = url.scheme == "http"
		}
	}
}

beforeSettings {
	if (gradle == rootGradle) {
		val repository = layout.rootDirectory.dir(providers.gradleProperty("offlineRepositoryRoot"))
		rootGradle.extra[redirectKey] = if (startParameter.isOffline) {
			Function<URI, URI> { repository.get().asFile.toURI() }
		}
		else {
			val proxy = gradle.sharedServices.registerIfAbsent("offlineRepositoryRecorder", RecordingProxy::class) {
				parameters.repository = repository
			}.get()
			Function<URI, URI> { if (it.scheme == "file") it else proxy.mirror(it) }
		}
	}
	// a build without plugin repositories uses the plugin portal directly, which cannot be redirected
	pluginManagement.repositories.gradlePluginPortal()
	pluginManagement.repositories.redirect()
	dependencyResolutionManagement.repositories.redirect()
}

allprojects {
	buildscript.repositories.redirect()
	repositories.redirect()
}

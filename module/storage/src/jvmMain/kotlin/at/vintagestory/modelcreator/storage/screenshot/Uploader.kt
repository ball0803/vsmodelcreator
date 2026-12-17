package at.vintagestory.modelcreator.storage.screenshot

import okio.FileSystem
import okio.Path
import java.net.HttpURLConnection
import java.net.URL

// The Java Uploader hard-coded its Imgur Client-ID in source; the value is supplied by the caller
// from settings here, so no credential lives in source.

/**
 * Uploads a screenshot to Imgur and returns its public image link.
 *
 * @property String clientId The Imgur Client-ID used to authorize the upload.
 * @property FileSystem fileSystem The file system holding the image file.
 */
class Uploader(
	private val clientId: String,
	private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
	/**
	 * Uploads an image file to Imgur.
	 *
	 * @param Path file The image file to upload.
	 * @return String? The uploaded image link, or null when the upload failed.
	 */
	fun upload(file: Path): String? =
		try {
			val imageBytes = fileSystem.read(file) { readByteArray() }
			val connection = URL(UPLOAD_URL).openConnection() as HttpURLConnection

			try {
				connection.doOutput = true
				connection.setRequestProperty("Authorization", "Client-ID $clientId")
				connection.outputStream.use { output -> output.write(imageBytes) }

				if (connection.responseCode != HttpURLConnection.HTTP_OK) {
					null
				} else {
					connection.inputStream.use { input ->
						val responseBody = input.bufferedReader().use { reader -> reader.readText() }
						imageLinkFromResponse(responseBody)
					}
				}
			} finally {
				connection.disconnect()
			}
		} catch (exception: Exception) {
			null
		}

	private companion object {
		const val UPLOAD_URL = "https://api.imgur.com/3/image"
	}
}

/**
 * Extracts the public Imgur link from an upload response body.
 *
 * @param String responseBody The JSON response body.
 * @return String? The image link, or null when the body has no data object with an id.
 */
internal fun imageLinkFromResponse(responseBody: String): String? {
	val dataIndex = responseBody.indexOf("\"data\"")

	if (dataIndex < 0) {
		return null
	}

	val dataBody = responseBody.substring(dataIndex)
	val idMatch = Regex("\"id\"\\s*:\\s*\"([^\"]+)\"").find(dataBody) ?: return null

	return "http://imgur.com/${idMatch.groupValues[1]}"
}
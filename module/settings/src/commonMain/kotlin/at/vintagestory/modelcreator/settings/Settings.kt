package at.vintagestory.modelcreator.settings

import at.vintagestory.modelcreator.storage.AppStorage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The application preferences that the Java implementation stored in the `java.util.prefs` node
 * named `ModelCreator`.
 *
 * Every property keeps the Java preference key as its serialized JSON name and the Java default as
 * its initial value.  The names are the on-disk contract: a settings file written by one build is
 * read by the next, and an absent key falls back to its default here.  The Imgur client id is the
 * one key the Java preferences did not have, replacing the credential Java hard-coded in source.
 *
 * @property Boolean showGrid The viewport grid; default true.
 * @property Boolean uvRotateRename The Java `saratyMode` toggle stored under `uvRotateRename`; default true.
 * @property Boolean roundUVMode Round rather than floor the UV extent; default true.
 * @property Boolean saveDisabledFaces Write disabled faces into the document; default true.
 * @property Boolean uvShowNames Show names in the UV sidebar; default true.
 * @property Boolean darkMode Select the dark palette; default false.
 * @property Float noTexScale The fallback scale for a texture with no entry; default 2.
 * @property Boolean autoreloadTexture Reload a texture when its file changes; default true.
 * @property Boolean repositionWhenReparented Move an element when it is re-parented; default true.
 * @property Int elementTreeHeight The height of the element tree panel; default 240.
 * @property String texturePath The base directory for document texture sub-paths; default ".".
 * @property String shapePath The base directory for backdrop shape files; default ".".
 * @property String filePath The last saved or opened document location; default ".".
 * @property String? colorPath The element color configuration file, or null when unset.
 * @property Boolean showShade The shading toggle, write-only in Java; default true.
 * @property Boolean unlockAngles The angle unlock toggle, write-only in Java; default false.
 * @property Float texScale The scale written beside `noTexScale`, write-only in Java; default 2.
 * @property Int rightBarWidth The right sidebar width; default 215.
 * @property String? imgurClientId The Imgur client id for screenshot uploads, or null when unset.
 * @property String? workspaceLayout The persisted workspace area layout JSON, or null when unset.
 */
@Serializable
data class Settings(
	@SerialName("showGrid")
	val showGrid: Boolean = true,
	@SerialName("uvRotateRename")
	val uvRotateRename: Boolean = true,
	@SerialName("roundUVMode")
	val roundUVMode: Boolean = true,
	@SerialName("saveDisabledFaces")
	val saveDisabledFaces: Boolean = true,
	@SerialName("uvShowNames")
	val uvShowNames: Boolean = true,
	@SerialName("darkMode")
	val darkMode: Boolean = false,
	@SerialName("noTexScale")
	val noTexScale: Float = 2f,
	@SerialName("autoreloadTexture")
	val autoreloadTexture: Boolean = true,
	@SerialName("repositionWhenReparented")
	val repositionWhenReparented: Boolean = true,
	@SerialName("elementTreeHeight")
	val elementTreeHeight: Int = 240,
	@SerialName("texturePath")
	val texturePath: String = ".",
	@SerialName("shapePath")
	val shapePath: String = ".",
	@SerialName("filePath")
	val filePath: String = ".",
	@SerialName("colorPath")
	val colorPath: String? = null,
	// Java wrote `showShade` from the View menu but never read it back at startup.
	@SerialName("showShade")
	val showShade: Boolean = true,
	// Java wrote `unlockAngles` from the project's AllAngles toggle without reading it back.
	@SerialName("unlockAngles")
	val unlockAngles: Boolean = false,
	// Java wrote `texScale` from TextureSizeDialog while startup reads `noTexScale`.
	@SerialName("texScale")
	val texScale: Float = 2f,
	@SerialName("rightBarWidth")
	val rightBarWidth: Int = 215,
	// Java hard-coded the Imgur client id in Uploader.java; it is a preference here so no
	// credential ships in source and an unset value keeps screenshot uploads disabled.
	@SerialName("imgurClientId")
	val imgurClientId: String? = null,
	// The workspace area-tree layout is opaque JSON text owned by the UI workspace package.
	@SerialName("workspaceLayout")
	val workspaceLayout: String? = null,
) {
	companion object {
		/**
		 * Loads the merged-JSON settings engine over the bundled defaults and the user file.
		 *
		 * @param AppStorage storage Where the user settings file lives and IO.
		 * @param String defaultSettingsJson The bundled `defaultSettings.json` contents.
		 * @param String fileName The user settings file name under the config directory.
		 * @return SettingsDocument The loaded merged settings document.
		 */
		fun load(storage: AppStorage, defaultSettingsJson: String, fileName: String = "settings.json"): SettingsDocument =
			SettingsDocument.load(storage, defaultSettingsJson, fileName)
	}
}
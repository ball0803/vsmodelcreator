package at.vintagestory.modelcreator.ui.workspace

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * The closed inventory of editor space types an area can host.  Any area can be switched to any of
 * these through its header menu, so the set is independent of the classic three-column arrangement.
 *
 * Each entry carries a stable string [key] used for serialization.  Layouts serialize by key rather
 * than by ordinal or enum name, so reordering or renaming an entry never corrupts a saved layout.
 *
 * @property String key The stable serialization token.
 */
@Serializable(with = SpaceKindSerializer::class)
enum class SpaceKind(val key: String) {
	/** The 3D model viewport. */
	Viewport("viewport"),

	/** The element tree panel. */
	ElementTree("elementtree"),

	/** The cube tab of the element inspector, backed by the element panel. */
	ElementInspector("element"),

	/** The face tab of the element inspector, backed by the face panel. */
	FaceInspector("face"),

	/** The animation and keyframe timeline panel. */
	Keyframes("keyframes"),

	/** The selected element's keyframe channel panel. */
	KeyframeChannels("keyframechannels"),

	/** The attachment point list and marker editor. */
	AttachmentPoints("attachmentpoints"),

	/** The UV editor sidebar. */
	UvEditor("uv"),

	/** The texture list and chooser content. */
	Textures("textures"),
	;

	companion object {
		/**
		 * Resolves a serialized [key] back to its [SpaceKind], or null when unknown.
		 *
		 * @param String key The stored key token.
		 * @return SpaceKind? The matching kind, or null.
		 */
		fun fromKey(key: String): SpaceKind? = entries.firstOrNull { kind -> kind.key == key }
	}
}

/**
 * The editor spaces something belongs to: a command, a sidebar panel, or a rule that holds over a
 * subset of surfaces.  Held once so every consumer that means "the work surfaces" reads the same set.
 */
sealed interface SpaceScope {
	/**
	 * Reports whether something with this scope belongs to a surface of [kind].
	 *
	 * @param SpaceKind? kind The space in question, or null when there is none.
	 * @return Boolean True when [kind] is in the scope.
	 */
	fun appliesIn(kind: SpaceKind?): Boolean

	/** Belongs to every space, and to no space at all. */
	data object Everywhere : SpaceScope {
		/**
		 * Always applies.
		 *
		 * @param SpaceKind? kind The space in question, or null when there is none.
		 * @return Boolean Always true.
		 */
		override fun appliesIn(kind: SpaceKind?): Boolean = true
	}

	/**
	 * Belongs to the listed spaces alone.
	 *
	 * @property Set<SpaceKind> kinds The spaces in the scope; never empty.
	 */
	data class Only(val kinds: Set<SpaceKind>) : SpaceScope {
		init {
			require(kinds.isNotEmpty()) { "A scope over no space could never be shown; use Everywhere or name a space" }
		}

		/**
		 * Applies when [kind] is one of [kinds].
		 *
		 * @param SpaceKind? kind The space in question, or null when there is none.
		 * @return Boolean True when [kind] is listed.
		 */
		override fun appliesIn(kind: SpaceKind?): Boolean = kind != null && kind in kinds
	}

	companion object {
		/** The 3D viewport alone. */
		val Viewport: SpaceScope = Only(setOf(SpaceKind.Viewport))

		/** The UV editor alone. */
		val UvEditor: SpaceScope = Only(setOf(SpaceKind.UvEditor))

		/** The two work surfaces, the 3D viewport and the UV editor. */
		val WorkSurfaces: SpaceScope = Only(setOf(SpaceKind.Viewport, SpaceKind.UvEditor))

		/** Every panel space, meaning every kind except the viewport and UV editor. */
		val Panels: SpaceScope = Only(SpaceKind.entries.toSet() - setOf(SpaceKind.Viewport, SpaceKind.UvEditor))

		/**
		 * Builds a scope over exactly the named kinds.
		 *
		 * @param SpaceKind[] kinds The spaces in the scope; at least one.
		 * @return SpaceScope The scope over those spaces.
		 */
		fun of(vararg kinds: SpaceKind): SpaceScope = Only(kinds.toSet())
	}
}

/**
 * Serializes [SpaceKind] as its stable [SpaceKind.key] string.  An unknown key decodes to the
 * neutral [SpaceKind.ElementTree] fallback rather than failing the whole layout, so a layout written
 * by a newer build that has a space this build lacks still opens without starting an unavailable
 * surface.
 */
object SpaceKindSerializer : KSerializer<SpaceKind> {
	override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("at.vintagestory.modelcreator.ui.workspace.SpaceKind", PrimitiveKind.STRING)

	/**
	 * Writes the kind's stable key.
	 *
	 * @param Encoder encoder The output encoder.
	 * @param SpaceKind value The kind to write.
	 */
	override fun serialize(encoder: Encoder, value: SpaceKind) {
		encoder.encodeString(value.key)
	}

	/**
	 * Reads a key and resolves it, falling back to [SpaceKind.ElementTree] for an unknown key.
	 *
	 * @param Decoder decoder The input decoder.
	 * @return SpaceKind The resolved kind.
	 */
	override fun deserialize(decoder: Decoder): SpaceKind = SpaceKind.fromKey(decoder.decodeString()) ?: SpaceKind.ElementTree
}
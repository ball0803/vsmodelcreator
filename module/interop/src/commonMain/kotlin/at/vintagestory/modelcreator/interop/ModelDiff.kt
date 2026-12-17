package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.document.VsmcDocument
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.TextureEntry

/**
 * One field whose value differs between two models.
 *
 * @property String field The field name.
 * @property String before The value before the change.
 * @property String after The value after the change.
 */
data class DiffFieldChange(
	val field: String,
	val before: String,
	val after: String,
)

/**
 * One structural difference between two element trees.
 */
sealed interface ElementChange {
	/** The path of the element, formed by joining the names from the root down. */
	val path: String

	/**
	 * An element present only in the second model.
	 *
	 * @property String path The element path.
	 * @property Element element The added element.
	 */
	data class Added(
		override val path: String,
		val element: Element,
	) : ElementChange

	/**
	 * An element present only in the first model.
	 *
	 * @property String path The element path.
	 * @property Element element The removed element.
	 */
	data class Removed(
		override val path: String,
		val element: Element,
	) : ElementChange

	/**
	 * An element present in both models with different fields.
	 *
	 * @property String path The element path.
	 * @property List<DiffFieldChange> changes The changed fields.
	 */
	data class Changed(
		override val path: String,
		val changes: List<DiffFieldChange>,
	) : ElementChange
}

/**
 * One structural difference between two animation lists.
 */
sealed interface AnimationChange {
	/** The animation name. */
	val name: String

	/**
	 * An animation present only in the second model.
	 *
	 * @property String name The animation name.
	 * @property Animation animation The added animation.
	 */
	data class Added(
		override val name: String,
		val animation: Animation,
	) : AnimationChange

	/**
	 * An animation present only in the first model.
	 *
	 * @property String name The animation name.
	 * @property Animation animation The removed animation.
	 */
	data class Removed(
		override val name: String,
		val animation: Animation,
	) : AnimationChange

	/**
	 * An animation present in both models with different fields.
	 *
	 * @property String name The animation name.
	 * @property List<DiffFieldChange> changes The changed fields.
	 */
	data class Changed(
		override val name: String,
		val changes: List<DiffFieldChange>,
	) : AnimationChange
}

/**
 * One difference between two texture entry tables.
 */
sealed interface TextureChange {
	/** The texture code. */
	val code: TextureCode

	/**
	 * A texture entry present only in the second model.
	 *
	 * @property TextureCode code The texture code.
	 * @property TextureEntry entry The added entry.
	 */
	data class Added(
		override val code: TextureCode,
		val entry: TextureEntry,
	) : TextureChange

	/**
	 * A texture entry present only in the first model.
	 *
	 * @property TextureCode code The texture code.
	 * @property TextureEntry entry The removed entry.
	 */
	data class Removed(
		override val code: TextureCode,
		val entry: TextureEntry,
	) : TextureChange

	/**
	 * A texture entry present in both models with different fields.
	 *
	 * @property TextureCode code The texture code.
	 * @property List<DiffFieldChange> changes The changed fields.
	 */
	data class Changed(
		override val code: TextureCode,
		val changes: List<DiffFieldChange>,
	) : TextureChange
}

/**
 * One difference between two texture size tables.
 */
sealed interface TextureSizeChange {
	/** The texture code. */
	val code: TextureCode

	/**
	 * A texture size present only in the second model.
	 *
	 * @property TextureCode code The texture code.
	 * @property TextureSize size The added size.
	 */
	data class Added(
		override val code: TextureCode,
		val size: TextureSize,
	) : TextureSizeChange

	/**
	 * A texture size present only in the first model.
	 *
	 * @property TextureCode code The texture code.
	 * @property TextureSize size The removed size.
	 */
	data class Removed(
		override val code: TextureCode,
		val size: TextureSize,
	) : TextureSizeChange

	/**
	 * A texture size present in both models with different dimensions.
	 *
	 * @property TextureCode code The texture code.
	 * @property List<DiffFieldChange> changes The changed fields.
	 */
	data class Changed(
		override val code: TextureCode,
		val changes: List<DiffFieldChange>,
	) : TextureSizeChange
}

/**
 * The deterministic structural difference between two runtime models.
 *
 * @property List<ElementChange> elementChanges The element tree differences in traversal order.
 * @property List<AnimationChange> animationChanges The animation differences.
 * @property List<TextureChange> textureChanges The texture entry differences.
 * @property List<TextureSizeChange> textureSizeChanges The texture size differences.
 * @property List<DiffFieldChange> settingChanges The document-level setting differences.
 */
data class ModelDiffResult(
	val elementChanges: List<ElementChange> = emptyList(),
	val animationChanges: List<AnimationChange> = emptyList(),
	val textureChanges: List<TextureChange> = emptyList(),
	val textureSizeChanges: List<TextureSizeChange> = emptyList(),
	val settingChanges: List<DiffFieldChange> = emptyList(),
) {
	/**
	 * Reports whether the two models are structurally equal.
	 *
	 * @return Boolean True when no change was recorded.
	 */
	fun hasChanges(): Boolean =
		elementChanges.isNotEmpty() ||
			animationChanges.isNotEmpty() ||
			textureChanges.isNotEmpty() ||
			textureSizeChanges.isNotEmpty() ||
			settingChanges.isNotEmpty()
}

/**
 * Compares two runtime models or two documents into a deterministic structural diff.
 */
object ModelDiff {
	/**
	 * Compares two runtime models.
	 *
	 * Elements and animations match siblings by name with an occurrence suffix for duplicate names,
	 * so the result is independent of map iteration order.
	 *
	 * @param RuntimeModel before The model before the change.
	 * @param RuntimeModel after The model after the change.
	 * @return ModelDiffResult The recorded differences.
	 */
	fun compare(before: RuntimeModel, after: RuntimeModel): ModelDiffResult {
		val elementChanges = ArrayList<ElementChange>()

		diffSiblingElements(before.elements, after.elements, null, elementChanges)

		return ModelDiffResult(
			elementChanges = elementChanges,
			animationChanges = diffAnimations(before.animations, after.animations),
			textureChanges = diffTextures(before, after),
			textureSizeChanges = diffTextureSizes(before, after),
			settingChanges = diffSettings(before, after),
		)
	}

	/**
	 * Converts two documents to runtime models and compares them.
	 *
	 * @param VsmcDocument before The document before the change.
	 * @param VsmcDocument after The document after the change.
	 * @return ModelDiffResult The recorded differences.
	 */
	fun compare(before: VsmcDocument, after: VsmcDocument): ModelDiffResult =
		compare(DocumentToModel.convert(before), DocumentToModel.convert(after))

	/**
	 * Compares two element lists, including nested children.
	 *
	 * @param List<Element> before The earlier elements.
	 * @param List<Element> after The later elements.
	 * @return List<ElementChange> The element changes in deterministic traversal order.
	 */
	fun compareElements(before: List<Element>, after: List<Element>): List<ElementChange> {
		val changes = ArrayList<ElementChange>()

		diffSiblingElements(before, after, null, changes)

		return changes
	}

	/**
	 * Compares two sibling element lists and recurses into matching children.
	 *
	 * @param List<Element> before The earlier siblings.
	 * @param List<Element> after The later siblings.
	 * @param String? parentPath The parent path, or null at the roots.
	 * @param MutableList<ElementChange> output The sink receiving changes.
	 */
	private fun diffSiblingElements(
		before: List<Element>,
		after: List<Element>,
		parentPath: String?,
		output: MutableList<ElementChange>,
	) {
		val beforeKeyed = keyedElements(before)
		val afterKeyed = keyedElements(after)
		val afterByKey = LinkedHashMap<String, Element>()

		for ((key, element) in afterKeyed) {
			afterByKey[key] = element
		}

		val beforeKeys = LinkedHashSet<String>()

		for ((key, beforeElement) in beforeKeyed) {
			beforeKeys += key
			val path = childPath(parentPath, key)
			val afterElement = afterByKey[key]

			if (afterElement == null) {
				output += ElementChange.Removed(path, beforeElement)

				continue
			}

			val changes = elementFieldChanges(beforeElement, afterElement)

			if (changes.isNotEmpty()) {
				output += ElementChange.Changed(path, changes)
			}

			diffSiblingElements(beforeElement.children, afterElement.children, path, output)
		}

		for ((key, afterElement) in afterKeyed) {
			if (key !in beforeKeys) {
				output += ElementChange.Added(childPath(parentPath, key), afterElement)
			}
		}
	}

	/**
	 * Pairs sibling elements with name-plus-occurrence keys.
	 *
	 * @param List<Element> elements The siblings.
	 * @return List<Pair<String, Element>> The keyed siblings in order.
	 */
	private fun keyedElements(elements: List<Element>): List<Pair<String, Element>> {
		val counts = LinkedHashMap<String, Int>()

		return elements.map { element ->
			val name = element.name.value
			val occurrence = (counts[name] ?: 0) + 1

			counts[name] = occurrence
			val key =
				if (occurrence == 1) {
					name
				} else {
					"$name[$occurrence]"
				}

			key to element
		}
	}

	/**
	 * Joins a parent path and a child key into a slash-separated path.
	 *
	 * @param String? parentPath The parent path, or null at the root.
	 * @param String key The child key.
	 * @return String The joined path.
	 */
	private fun childPath(parentPath: String?, key: String): String =
		if (parentPath == null) {
			key
		} else {
			"$parentPath/$key"
		}

	/**
	 * Reports every differing element field except the nested children list.
	 *
	 * @param Element before The earlier element.
	 * @param Element after The later element.
	 * @return List<DiffFieldChange> The differing fields.
	 */
	private fun elementFieldChanges(before: Element, after: Element): List<DiffFieldChange> {
		val changes = ArrayList<DiffFieldChange>()
		val record = { field: String, beforeValue: Any?, afterValue: Any? ->
			if (beforeValue != afterValue) {
				changes += DiffFieldChange(field, beforeValue.toString(), afterValue.toString())
			}
		}

		record("name", before.name, after.name)
		record("stepParentId", before.stepParentId, after.stepParentId)
		record("from", before.from, after.from)
		record("to", before.to, after.to)
		record("originX", before.originX, after.originX)
		record("originY", before.originY, after.originY)
		record("originZ", before.originZ, after.originZ)
		record("rotationX", before.rotationX, after.rotationX)
		record("rotationY", before.rotationY, after.rotationY)
		record("rotationZ", before.rotationZ, after.rotationZ)
		record("rescale", before.rescale, after.rescale)
		record("renderInEditor", before.renderInEditor, after.renderInEditor)
		record("faces", before.faces, after.faces)
		record("texUStart", before.texUStart, after.texUStart)
		record("texVStart", before.texVStart, after.texVStart)
		record("autoUnwrap", before.autoUnwrap, after.autoUnwrap)
		record("shade", before.shade, after.shade)
		record("gradientShade", before.gradientShade, after.gradientShade)
		record("climateColorMap", before.climateColorMap, after.climateColorMap)
		record("seasonColorMap", before.seasonColorMap, after.seasonColorMap)
		record("renderPass", before.renderPass, after.renderPass)
		record("unwrapMode", before.unwrapMode, after.unwrapMode)
		record("unwrapRotation", before.unwrapRotation, after.unwrapRotation)
		record("zOffset", before.zOffset, after.zOffset)
		record("windMode", before.windMode, after.windMode)
		record("windData", before.windData, after.windData)
		record("disableRandomDrawOffset", before.disableRandomDrawOffset, after.disableRandomDrawOffset)
		record("attachmentPoints", before.attachmentPoints, after.attachmentPoints)

		return changes
	}

	/**
	 * Compares two animation lists by name with duplicate occurrence suffixes.
	 *
	 * @param List<Animation> before The earlier animations.
	 * @param List<Animation> after The later animations.
	 * @return List<AnimationChange> The animation differences.
	 */
	private fun diffAnimations(before: List<Animation>, after: List<Animation>): List<AnimationChange> {
		val beforeKeyed = keyedAnimations(before)
		val afterKeyed = keyedAnimations(after)
		val afterByKey = LinkedHashMap<String, Animation>()

		for ((key, animation) in afterKeyed) {
			afterByKey[key] = animation
		}

		val changes = ArrayList<AnimationChange>()
		val beforeKeys = LinkedHashSet<String>()

		for ((key, beforeAnimation) in beforeKeyed) {
			beforeKeys += key
			val afterAnimation = afterByKey[key]

			if (afterAnimation == null) {
				changes += AnimationChange.Removed(beforeAnimation.name.value, beforeAnimation)

				continue
			}

			val fieldChanges = animationFieldChanges(beforeAnimation, afterAnimation)

			if (fieldChanges.isNotEmpty()) {
				changes += AnimationChange.Changed(beforeAnimation.name.value, fieldChanges)
			}
		}

		for ((key, afterAnimation) in afterKeyed) {
			if (key !in beforeKeys) {
				changes += AnimationChange.Added(afterAnimation.name.value, afterAnimation)
			}
		}

		return changes
	}

	/**
	 * Pairs sibling animations with name-plus-occurrence keys.
	 *
	 * @param List<Animation> animations The animations.
	 * @return List<Pair<String, Animation>> The keyed animations in order.
	 */
	private fun keyedAnimations(animations: List<Animation>): List<Pair<String, Animation>> {
		val counts = LinkedHashMap<String, Int>()

		return animations.map { animation ->
			val name = animation.name.value
			val occurrence = (counts[name] ?: 0) + 1

			counts[name] = occurrence
			val key =
				if (occurrence == 1) {
					name
				} else {
					"$name[$occurrence]"
				}

			key to animation
		}
	}

	/**
	 * Reports every differing animation field.
	 *
	 * @param Animation before The earlier animation.
	 * @param Animation after The later animation.
	 * @return List<DiffFieldChange> The differing fields.
	 */
	private fun animationFieldChanges(before: Animation, after: Animation): List<DiffFieldChange> {
		val changes = ArrayList<DiffFieldChange>()
		val record = { field: String, beforeValue: Any?, afterValue: Any? ->
			if (beforeValue != afterValue) {
				changes += DiffFieldChange(field, beforeValue.toString(), afterValue.toString())
			}
		}

		record("name", before.name, after.name)
		record("code", before.code, after.code)
		record("quantityFrames", before.quantityFrames, after.quantityFrames)
		record("keyframes", before.keyframes, after.keyframes)
		record("version", before.version, after.version)
		record("onActivityStopped", before.onActivityStopped, after.onActivityStopped)
		record("onAnimationEnd", before.onAnimationEnd, after.onAnimationEnd)

		return changes
	}

	/**
	 * Compares two texture entry tables in code order.
	 *
	 * @param RuntimeModel before The earlier model.
	 * @param RuntimeModel after The later model.
	 * @return List<TextureChange> The texture entry differences.
	 */
	private fun diffTextures(before: RuntimeModel, after: RuntimeModel): List<TextureChange> {
		val codes = (before.textures.keys + after.textures.keys).distinct().sortedBy { code -> code.value }
		val changes = ArrayList<TextureChange>()

		for (code in codes) {
			val beforeEntry = before.textures[code]
			val afterEntry = after.textures[code]

			if (beforeEntry == null && afterEntry != null) {
				changes += TextureChange.Added(code, afterEntry)
			} else if (beforeEntry != null && afterEntry == null) {
				changes += TextureChange.Removed(code, beforeEntry)
			} else if (beforeEntry != null && afterEntry != null) {
				val fieldChanges = textureEntryFieldChanges(beforeEntry, afterEntry)

				if (fieldChanges.isNotEmpty()) {
					changes += TextureChange.Changed(code, fieldChanges)
				}
			}
		}

		return changes
	}

	/**
	 * Reports every differing texture entry field.
	 *
	 * @param TextureEntry before The earlier entry.
	 * @param TextureEntry after The later entry.
	 * @return List<DiffFieldChange> The differing fields.
	 */
	private fun textureEntryFieldChanges(before: TextureEntry, after: TextureEntry): List<DiffFieldChange> {
		val changes = ArrayList<DiffFieldChange>()
		val record = { field: String, beforeValue: Any?, afterValue: Any? ->
			if (beforeValue != afterValue) {
				changes += DiffFieldChange(field, beforeValue.toString(), afterValue.toString())
			}
		}

		record("filePath", before.filePath, after.filePath)
		record("projectType", before.projectType, after.projectType)
		record("width", before.width, after.width)
		record("height", before.height, after.height)

		return changes
	}

	/**
	 * Compares two texture size tables in code order.
	 *
	 * @param RuntimeModel before The earlier model.
	 * @param RuntimeModel after The later model.
	 * @return List<TextureSizeChange> The texture size differences.
	 */
	private fun diffTextureSizes(before: RuntimeModel, after: RuntimeModel): List<TextureSizeChange> {
		val codes = (before.textureSizes.keys + after.textureSizes.keys).distinct().sortedBy { code -> code.value }
		val changes = ArrayList<TextureSizeChange>()

		for (code in codes) {
			val beforeSize = before.textureSizes[code]
			val afterSize = after.textureSizes[code]

			if (beforeSize == null && afterSize != null) {
				changes += TextureSizeChange.Added(code, afterSize)
			} else if (beforeSize != null && afterSize == null) {
				changes += TextureSizeChange.Removed(code, beforeSize)
			} else if (beforeSize != null && afterSize != null && beforeSize != afterSize) {
				val fieldChanges = ArrayList<DiffFieldChange>()

				if (beforeSize.width != afterSize.width) {
					fieldChanges += DiffFieldChange("width", beforeSize.width.toString(), afterSize.width.toString())
				}

				if (beforeSize.height != afterSize.height) {
					fieldChanges += DiffFieldChange("height", beforeSize.height.toString(), afterSize.height.toString())
				}

				changes += TextureSizeChange.Changed(code, fieldChanges)
			}
		}

		return changes
	}

	/**
	 * Compares document-level settings and editor fields.
	 *
	 * @param RuntimeModel before The earlier model.
	 * @param RuntimeModel after The later model.
	 * @return List<DiffFieldChange> The differing settings.
	 */
	private fun diffSettings(before: RuntimeModel, after: RuntimeModel): List<DiffFieldChange> {
		val changes = ArrayList<DiffFieldChange>()
		val record = { field: String, beforeValue: Any?, afterValue: Any? ->
			if (beforeValue != afterValue) {
				changes += DiffFieldChange(field, beforeValue.toString(), afterValue.toString())
			}
		}

		record("textureWidth", before.textureWidth, after.textureWidth)
		record("textureHeight", before.textureHeight, after.textureHeight)
		record("ambientOcclusion", before.ambientOcclusion, after.ambientOcclusion)
		record("editor.backDropShape", before.editor.backDropShape, after.editor.backDropShape)
		record("editor.collapsedPaths", before.editor.collapsedPaths, after.editor.collapsedPaths)
		record("editor.allAngles", before.editor.allAngles, after.editor.allAngles)
		record("editor.entityTextureMode", before.editor.entityTextureMode, after.editor.entityTextureMode)
		record("editor.mountBackDropShape", before.editor.mountBackDropShape, after.editor.mountBackDropShape)
		record("editor.groups", before.editor.groups, after.editor.groups)

		return changes
	}
}
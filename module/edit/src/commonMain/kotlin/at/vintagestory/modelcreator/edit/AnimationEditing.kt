package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.Element

/**
 * The computed frame timeline of an animation and the authored key frame numbers.
 *
 * @property List<AnimationFrame> allFrames One interpolated frame per frame in the animation length.
 * @property List<Int> frameNumbers The authored key frame numbers, in key frame order.
 */
data class AnimationFrames(
	val allFrames: List<AnimationFrame>,
	val frameNumbers: List<Int>,
)

/**
 * The result of ensuring a key frame exists at a frame number.
 *
 * @property Animation animation The animation with the key frame present.
 * @property AnimationFrame frame The key frame at the requested number.
 */
data class KeyFrameResult(
	val animation: Animation,
	val frame: AnimationFrame,
)

/**
 * The result of ensuring one element entry exists in a key frame.
 *
 * @property Animation animation The animation with the entry present.
 * @property AnimFrameElement element The entry for the requested element.
 */
data class KeyFrameElementResult(
	val animation: Animation,
	val element: AnimFrameElement,
)

/**
 * Lists the authored key frame numbers in key frame order.
 *
 * @return List<Int> The key frame numbers.
 */
fun Animation.frameNumbers(): List<Int> = keyframes.map { keyFrame -> keyFrame.frameNumber }

/**
 * Expands the animation into one complete computed frame per frame number, interpolating all channels.
 *
 * @param List<Element> rootElements The model roots to build the frame trees from.
 * @param Map<ElementId, List<Element>> stepChildrenByParent The step children indexed by parent id.
 * @return AnimationFrames The computed frames and authored key frame numbers.
 */
fun Animation.calculateAllFrames(
	rootElements: List<Element>,
	stepChildrenByParent: Map<ElementId, List<Element>> = rootElements.stepChildrenByParent(),
): AnimationFrames {
	val computedEntries = ArrayList<MutableList<AnimFrameElement>>()

	if (quantityFrames > 0) {
		for (frameNumber in 0 until quantityFrames) {
			val frameEntries = ArrayList<AnimFrameElement>()
			val visited = HashSet<ElementId>()

			for (rootElement in rootElements) {
				appendComputedFrameEntries(rootElement, frameNumber, stepChildrenByParent, visited, frameEntries)
			}

			computedEntries.add(frameEntries)
		}
	}

	val normalizedFrames = normalizedKeyFrames(keyframes)

	if (quantityFrames > 0) {
		for (keyFrameIndex in normalizedFrames.indices) {
			val keyFrame = normalizedFrames[keyFrameIndex]
			val processed = HashSet<ElementId>()

			for (entry in keyFrame.elements) {
				if (!processed.add(entry.animatedElementId)) {
					continue
				}

				interpolateKeyFrameEntry(normalizedFrames, quantityFrames, computedEntries, keyFrameIndex, entry)
			}
		}
	}

	val computedFrames =
		computedEntries.mapIndexed { frameIndex, entries ->
			AnimationFrame(
				frameNumber = frameIndex,
				elements = entries.toList(),
				isKeyFrame = false,
			)
		}

	return AnimationFrames(allFrames = computedFrames, frameNumbers = frameNumbers())
}

/**
 * Expands the animation and returns only the computed frames.
 *
 * @param List<Element> rootElements The model roots to build the frame trees from.
 * @param Map<ElementId, List<Element>> stepChildrenByParent The step children indexed by parent id.
 * @return List<AnimationFrame> The computed frames.
 */
fun Animation.allFrames(
	rootElements: List<Element>,
	stepChildrenByParent: Map<ElementId, List<Element>> = rootElements.stepChildrenByParent(),
): List<AnimationFrame> = calculateAllFrames(rootElements, stepChildrenByParent).allFrames

/**
 * Ensures a key frame exists at the supplied frame number, inserting it in sorted order.
 *
 * @param Int frameNumber The frame number to ensure.
 * @return KeyFrameResult The updated animation and the key frame at that number.
 */
fun Animation.ensureKeyFrame(frameNumber: Int): KeyFrameResult {
	val existing = keyFrameAt(frameNumber)

	if (existing != null) {
		return KeyFrameResult(this, existing)
	}

	val newFrame = AnimationFrame(frameNumber = frameNumber, elements = emptyList(), isKeyFrame = true)
	val updatedAnimation = insertKeyFrame(newFrame)

	return KeyFrameResult(updatedAnimation, newFrame)
}

/**
 * Inserts a key frame in frame-number order, preserving the existing order for equal numbers.
 *
 * @param AnimationFrame sourceFrame The key frame to insert.
 * @return Animation The animation with the key frame inserted.
 */
fun Animation.insertKeyFrame(sourceFrame: AnimationFrame): Animation {
	val updatedKeyFrames = ArrayList<AnimationFrame>(keyframes.size + 1)
	var inserted = false

	for (keyFrame in keyframes) {
		if (!inserted && sourceFrame.frameNumber < keyFrame.frameNumber) {
			updatedKeyFrames.add(sourceFrame)
			inserted = true
		}

		updatedKeyFrames.add(keyFrame)
	}

	if (!inserted) {
		updatedKeyFrames.add(sourceFrame)
	}

	return copy(keyframes = updatedKeyFrames)
}

/**
 * Removes the key frame at the supplied frame number.
 *
 * @param Int frameNumber The frame number whose key frame is removed.
 * @return Animation The animation without that key frame.
 */
fun Animation.removeKeyFrame(frameNumber: Int): Animation =
	copy(keyframes = keyframes.filterNot { keyFrame -> keyFrame.frameNumber == frameNumber })

/**
 * Ensures a key frame and an entry for the element exist at the supplied frame number.
 *
 * @param ElementId elementId The animated element id.
 * @param Int frameNumber The frame number to edit.
 * @return KeyFrameElementResult The updated animation and the element entry.
 */
fun Animation.getOrCreateKeyFrameElement(elementId: ElementId, frameNumber: Int): KeyFrameElementResult {
	val ensured = ensureKeyFrame(frameNumber)
	val existing = ensured.frame.keyFrameElementFor(elementId)

	if (existing != null) {
		return KeyFrameElementResult(ensured.animation, existing)
	}

	val newEntry =
		AnimFrameElement(
			animatedElementId = elementId,
			frameNumber = frameNumber,
			isKeyFrame = true,
		)
	val updatedFrame = ensured.frame.copy(elements = ensured.frame.elements + newEntry)
	val updatedAnimation =
		ensured.animation.copy(
			keyframes =
				ensured.animation.keyframes.map { keyFrame ->
					if (keyFrame.frameNumber == frameNumber) updatedFrame else keyFrame
				},
		)

	return KeyFrameElementResult(updatedAnimation, newEntry)
}

/**
 * Ensures a key frame exists for an element, seeding a missing frame from the currently computed frame.
 *
 * @param ElementId elementId The animated element id.
 * @param Int frameNumber The frame number to edit.
 * @param List<AnimationFrame> computedFrames The computed frames to clone when no key frame exists.
 * @param Int currentFrame The playhead frame cloned into the new key frame.
 * @return KeyFrameElementResult The updated animation and the element entry.
 */
fun Animation.getOrCreateLerpedKeyFrameElement(
	elementId: ElementId,
	frameNumber: Int,
	computedFrames: List<AnimationFrame>,
	currentFrame: Int,
): KeyFrameElementResult {
	if (keyFrameAt(frameNumber) != null) {
		return getOrCreateKeyFrameElement(elementId, frameNumber)
	}

	val sourceFrame = computedFrames.getOrNull(currentFrame) ?: AnimationFrame(frameNumber = frameNumber)
	val clonedFrame =
		sourceFrame.copy(
			frameNumber = frameNumber,
			isKeyFrame = true,
			elements =
				sourceFrame.elements.map { entry ->
					entry.copy(frameNumber = frameNumber, isKeyFrame = true)
				},
		)
	val insertedAnimation = insertKeyFrame(clonedFrame)
	val insertedFrame = insertedAnimation.keyFrameAt(frameNumber) ?: clonedFrame
	val existing = insertedFrame.keyFrameElementFor(elementId)

	if (existing != null) {
		return KeyFrameElementResult(insertedAnimation, existing)
	}

	val newEntry =
		AnimFrameElement(
			animatedElementId = elementId,
			frameNumber = frameNumber,
			isKeyFrame = true,
		)
	val updatedFrame = insertedFrame.copy(elements = insertedFrame.elements + newEntry)
	val updatedAnimation =
		insertedAnimation.copy(
			keyframes =
				insertedAnimation.keyframes.map { keyFrame ->
					if (keyFrame.frameNumber == frameNumber) updatedFrame else keyFrame
				},
		)

	return KeyFrameElementResult(updatedAnimation, newEntry)
}

/**
 * Normalizes each key frame element's frame number and resolves its id against the model when roots are given.
 *
 * @param List<Element> rootElements The model roots to resolve against, or empty to keep every entry.
 * @return Animation The animation with resolved key frame entries.
 */
fun Animation.resolveRelations(rootElements: List<Element> = emptyList()): Animation {
	val knownIds =
		if (rootElements.isEmpty()) {
			null
		} else {
			rootElements.flattenElements().map { element -> element.name }.toSet()
		}
	val resolvedKeyFrames =
		keyframes.map { keyFrame ->
			val keptEntries =
				if (knownIds == null) {
					keyFrame.elements
				} else {
					keyFrame.elements.filter { entry -> entry.animatedElementId in knownIds }
				}
			val resolvedEntries =
				keptEntries.map { entry ->
					val childIds =
						if (knownIds == null) {
							entry.childElementIds
						} else {
							entry.childElementIds.filter { childId -> childId in knownIds }
						}
					val stepChildIds =
						if (knownIds == null) {
							entry.stepChildElementIds
						} else {
							entry.stepChildElementIds.filter { childId -> childId in knownIds }
						}

					entry.copy(
						frameNumber = keyFrame.frameNumber,
						childElementIds = childIds,
						stepChildElementIds = stepChildIds,
					)
				}

			keyFrame.copy(elements = resolvedEntries)
		}

	return copy(keyframes = resolvedKeyFrames)
}

/**
 * Interpolates one key frame entry's set channels into a mutable frame timeline.
 *
 * @param Int keyFrameIndex The key frame index in the animation.
 * @param AnimFrameElement entry The key frame entry to interpolate from.
 * @param List<AnimationFrame> allFrames The current computed frame timeline.
 * @return List<AnimationFrame> The timeline with this entry's channels applied.
 */
fun Animation.lerpKeyFrameElement(
	keyFrameIndex: Int,
	entry: AnimFrameElement,
	allFrames: List<AnimationFrame>,
): List<AnimationFrame> {
	val normalizedFrames = normalizedKeyFrames(keyframes)
	val normalizedEntry =
		normalizedFrames.getOrNull(keyFrameIndex)?.elements?.firstOrNull { candidate ->
			candidate.animatedElementId == entry.animatedElementId
		} ?: entry
	val frameEntries = allFrames.map { frame -> frame.elements.toMutableList() }

	interpolateKeyFrameEntry(normalizedFrames, quantityFrames, frameEntries, keyFrameIndex, normalizedEntry)

	return allFrames.mapIndexed { frameIndex, frame ->
		frame.copy(elements = frameEntries[frameIndex])
	}
}

/**
 * Copies this entry's flags and transform values onto another entry without replacing its identity or links.
 *
 * @param AnimFrameElement source The entry whose values are copied.
 * @return AnimFrameElement This entry with the source's values.
 */
fun AnimFrameElement.copyValuesFrom(source: AnimFrameElement): AnimFrameElement =
	copy(
		positionSet = source.positionSet,
		rotationSet = source.rotationSet,
		stretchSet = source.stretchSet,
		rotShortestDistanceX = source.rotShortestDistanceX,
		rotShortestDistanceY = source.rotShortestDistanceY,
		rotShortestDistanceZ = source.rotShortestDistanceZ,
		offsetX = source.offsetX,
		offsetY = source.offsetY,
		offsetZ = source.offsetZ,
		stretchX = source.stretchX,
		stretchY = source.stretchY,
		stretchZ = source.stretchZ,
		rotationX = source.rotationX,
		rotationY = source.rotationY,
		rotationZ = source.rotationZ,
		originX = source.originX,
		originY = source.originY,
		originZ = source.originZ,
	)

/**
 * Removes entries for the removed elements from every key frame, dropping empty key frames.
 *
 * @param Set<ElementId> elementIds The removed element ids, including descendants.
 * @return Animation The animation without entries for those elements.
 */
fun Animation.removeKeyFrameElements(elementIds: Set<ElementId>): Animation {
	val updatedKeyFrames =
		keyframes.mapNotNull { keyFrame ->
			val remaining =
				keyFrame.elements
					.filterNot { entry -> entry.animatedElementId in elementIds }
					.map { entry ->
						entry.copy(
							childElementIds = entry.childElementIds.filterNot { childId -> childId in elementIds },
							stepChildElementIds =
								entry.stepChildElementIds.filterNot { childId -> childId in elementIds },
						)
					}

			if (remaining.isEmpty()) {
				null
			} else {
				keyFrame.copy(elements = remaining)
			}
		}

	return copy(keyframes = updatedKeyFrames)
}

/**
 * Adds this animation's key frame element entries into the matching target animation where absent.
 *
 * @param Animation target The backdrop animation with the same name.
 * @return Animation The target animation with the missing entries added.
 */
fun Animation.loadKeyFramesIntoProject(target: Animation): Animation {
	if (target.name != name) {
		return target
	}

	var updated = target

	for (sourceFrame in keyframes) {
		val ensured = updated.ensureKeyFrame(sourceFrame.frameNumber)
		val targetFrame = ensured.frame
		val missingEntries =
			sourceFrame.elements.filter { entry ->
				targetFrame.keyFrameElementFor(entry.animatedElementId) == null
			}

		if (missingEntries.isEmpty()) {
			updated = ensured.animation

			continue
		}

		val updatedFrame = targetFrame.copy(elements = targetFrame.elements + missingEntries)
		updated =
			ensured.animation.copy(
				keyframes =
					ensured.animation.keyframes.map { keyFrame ->
						if (keyFrame.frameNumber == updatedFrame.frameNumber) updatedFrame else keyFrame
					},
			)
	}

	return updated
}

/**
 * Copies this animation's authored key frame values into the matching target animation's existing frames.
 *
 * @param Animation target The backdrop animation with the same name.
 * @return Animation The target animation with values copied onto its existing key frames.
 */
fun Animation.copyKeyFrameElementsToBackdrop(target: Animation): Animation {
	if (target.name != name) {
		return target
	}

	var updated = target

	for (sourceFrame in keyframes) {
		if (updated.keyFrameAt(sourceFrame.frameNumber) == null) {
			break
		}

		for (sourceEntry in sourceFrame.elements) {
			val ensured = updated.getOrCreateKeyFrameElement(sourceEntry.animatedElementId, sourceFrame.frameNumber)
			val copiedEntry = ensured.element.copyValuesFrom(sourceEntry)
			updated =
				ensured.animation.copy(
					keyframes =
						ensured.animation.keyframes.map { keyFrame ->
							if (keyFrame.frameNumber != sourceFrame.frameNumber) {
								keyFrame
							} else {
								keyFrame.copy(
									elements =
										keyFrame.elements.map { entry ->
											if (entry.animatedElementId == copiedEntry.animatedElementId) copiedEntry else entry
										},
								)
							}
						},
				)
		}
	}

	return updated
}

/**
 * Builds the empty entry list for one computed frame by walking roots, children, and step children.
 *
 * @param Element element The element to append.
 * @param Int frameNumber The computed frame number.
 * @param Map<ElementId, List<Element>> stepChildrenByParent The step children indexed by parent id.
 * @param MutableSet<ElementId> visited The element ids already appended.
 * @param MutableList<AnimFrameElement> destination The entry list being built.
 */
private fun appendComputedFrameEntries(
	element: Element,
	frameNumber: Int,
	stepChildrenByParent: Map<ElementId, List<Element>>,
	visited: MutableSet<ElementId>,
	destination: MutableList<AnimFrameElement>,
) {
	if (!visited.add(element.name)) {
		return
	}

	val stepChildren = stepChildrenByParent[element.name].orEmpty()
	val childIds = element.children.map { child -> child.name }
	val stepChildIds = stepChildren.map { child -> child.name }

	destination.add(
		AnimFrameElement(
			animatedElementId = element.name,
			childElementIds = childIds,
			stepChildElementIds = stepChildIds,
			frameNumber = frameNumber,
			isKeyFrame = false,
		),
	)

	for (child in element.children) {
		appendComputedFrameEntries(child, frameNumber, stepChildrenByParent, visited, destination)
	}

	for (stepChild in stepChildren) {
		appendComputedFrameEntries(stepChild, frameNumber, stepChildrenByParent, visited, destination)
	}
}

/**
 * Copies key frame entries with their frame number synced to their owning key frame.
 *
 * @param List<AnimationFrame> frames The authored key frames.
 * @return List<AnimationFrame> The frames with normalized entry frame numbers.
 */
private fun normalizedKeyFrames(frames: List<AnimationFrame>): List<AnimationFrame> =
	frames.map { keyFrame ->
		keyFrame.copy(
			elements =
				keyFrame.elements.map { entry ->
					entry.copy(frameNumber = keyFrame.frameNumber)
				},
		)
	}

/**
 * Interpolates every channel set on an entry across the frame span to the next key frame.
 *
 * @param List<AnimationFrame> keyFrames The normalized authored key frames.
 * @param Int quantityFrames The animation length in frames.
 * @param List<MutableList<AnimFrameElement>> computedEntries The mutable computed frame entries.
 * @param Int keyFrameIndex The key frame index in the animation.
 * @param AnimFrameElement entry The entry to interpolate from.
 */
private fun interpolateKeyFrameEntry(
	keyFrames: List<AnimationFrame>,
	quantityFrames: Int,
	computedEntries: List<MutableList<AnimFrameElement>>,
	keyFrameIndex: Int,
	entry: AnimFrameElement,
) {
	if (quantityFrames <= 0) {
		return
	}

	for (flagIndex in 0..2) {
		if (!entry.isChannelSet(flagIndex)) {
			continue
		}

		val nextCandidate =
			nextKeyFrameElementForFlag(
				keyFrames,
				keyFrameIndex,
				entry.animatedElementId,
				flagIndex,
			)
		val nextEntry: AnimFrameElement
		val startFrame: Int
		val frameCount: Int

		if (nextCandidate == null || nextCandidate == entry) {
			nextEntry = entry
			startFrame = 0
			frameCount = quantityFrames
		} else {
			nextEntry = nextCandidate
			startFrame = entry.frameNumber
			frameCount =
				if (nextEntry.frameNumber < entry.frameNumber) {
					nextEntry.frameNumber + (quantityFrames - entry.frameNumber)
				} else {
					nextEntry.frameNumber - entry.frameNumber
				}
		}

		if (frameCount <= 0) {
			continue
		}

		for (relativeFrame in 0 until frameCount) {
			val actualFrame = positiveModulo(startFrame + relativeFrame, quantityFrames)

			if (actualFrame !in computedEntries.indices) {
				continue
			}

			val frameEntries = computedEntries[actualFrame]
			val entryIndex =
				frameEntries.indexOfFirst { candidate ->
					candidate.animatedElementId == entry.animatedElementId
				}

			if (entryIndex < 0) {
				continue
			}

			val current = frameEntries[entryIndex]
			val progress =
				if (nextEntry == entry) {
					0.0
				} else {
					val span = nextEntry.frameNumber - entry.frameNumber
					val wrappedSpan =
						if (span < 0) {
							nextEntry.frameNumber + (quantityFrames - entry.frameNumber)
						} else {
							span
						}

					if (wrappedSpan == 0) 0.0 else relativeFrame.toDouble() / wrappedSpan
				}
			val updated =
				when (flagIndex) {
					0 -> {
						current.copy(
							offsetX = lerpValue(progress, entry.offsetX, nextEntry.offsetX),
							offsetY = lerpValue(progress, entry.offsetY, nextEntry.offsetY),
							offsetZ = lerpValue(progress, entry.offsetZ, nextEntry.offsetZ),
							positionSet = true,
						)
					}

					1 -> {
						current.copy(
							rotationX = lerpValue(progress, entry.rotationX, nextEntry.rotationX),
							rotationY = lerpValue(progress, entry.rotationY, nextEntry.rotationY),
							rotationZ = lerpValue(progress, entry.rotationZ, nextEntry.rotationZ),
							rotationSet = true,
						)
					}

					else -> {
						current.copy(
							stretchX = lerpValue(progress, entry.stretchX, nextEntry.stretchX),
							stretchY = lerpValue(progress, entry.stretchY, nextEntry.stretchY),
							stretchZ = lerpValue(progress, entry.stretchZ, nextEntry.stretchZ),
							stretchSet = true,
						)
					}
				}

			frameEntries[entryIndex] = updated
		}
	}
}

/**
 * Finds the next key frame entry that sets the requested channel, wrapping around the timeline.
 *
 * @param List<AnimationFrame> keyFrames The normalized authored key frames.
 * @param Int keyFrameIndex The starting key frame index.
 * @param ElementId animatedElementId The animated element id.
 * @param Int flagIndex The channel index: zero position, one rotation, two stretch.
 * @return AnimFrameElement? The next entry that sets the channel, or null when none does.
 */
private fun nextKeyFrameElementForFlag(
	keyFrames: List<AnimationFrame>,
	keyFrameIndex: Int,
	animatedElementId: ElementId,
	flagIndex: Int,
): AnimFrameElement? {
	if (keyFrames.isEmpty()) {
		return null
	}

	var lookAheadIndex = keyFrameIndex + 1
	var remainingTries = keyFrames.size

	while (remainingTries > 0) {
		val nextKeyFrame = keyFrames[positiveModulo(lookAheadIndex, keyFrames.size)]
		val nextEntry = nextKeyFrame.keyFrameElementFor(animatedElementId)

		if (nextEntry != null && nextEntry.isChannelSet(flagIndex)) {
			return nextEntry
		}

		lookAheadIndex++
		remainingTries--
	}

	return null
}

/**
 * Reports whether the entry authors the channel at the supplied index.
 *
 * @param Int flagIndex The channel index: zero position, one rotation, two stretch.
 * @return Boolean True when that channel is authored.
 */
private fun AnimFrameElement.isChannelSet(flagIndex: Int): Boolean =
	when (flagIndex) {
		0 -> positionSet
		1 -> rotationSet
		else -> stretchSet
	}

/**
 * Linearly interpolates between two values.
 *
 * @param Double progress The fraction from zero to one.
 * @param Double from The value at zero.
 * @param Double to The value at one.
 * @return Double The interpolated value.
 */
private fun lerpValue(progress: Double, from: Double, to: Double): Double = from + progress * (to - from)

/**
 * Computes a non-negative modulo, matching the Java Animation.mod helper.
 *
 * @param Int value The dividend.
 * @param Int modulus The positive divisor.
 * @return Int The remainder in the range zero until modulus.
 */
private fun positiveModulo(value: Int, modulus: Int): Int {
	val result = value % modulus

	return if (result < 0) result + modulus else result
}
package at.vintagestory.modelcreator.ui.attachmentpoints

import at.vintagestory.modelcreator.edit.EditorSession
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.math.round

/**
 * Finds the index of an attachment point on one element by its code.
 *
 * @param Element element The element holding the attachment points.
 * @param AttachmentPointId code The attachment point code to find.
 * @return Int The index of the point, or -1 when the element does not hold it.
 */
internal fun findAttachmentPointIndex(element: Element, code: AttachmentPointId): Int =
	element.attachmentPoints.indexOfFirst { point -> point.code == code }

/**
 * Reports whether any element in the forest uses an attachment point code.
 *
 * @param List<Element> rootElements The element forest to inspect.
 * @param AttachmentPointId code The code to check.
 * @param AttachmentPoint? exceptPoint The point allowed to keep the code, or null for none.
 * @return Boolean True when another attachment point carries the code.
 */
internal fun isAttachmentPointCodeUsed(
	rootElements: List<Element>,
	code: AttachmentPointId,
	exceptPoint: AttachmentPoint? = null,
): Boolean {
	for (element in rootElements) {
		for (point in element.attachmentPoints) {
			if (point.code == code && point !== exceptPoint) {
				return true
			}
		}

		if (isAttachmentPointCodeUsed(element.children, code, exceptPoint)) {
			return true
		}
	}

	return false
}

/**
 * Generates the next unused attachment point code, matching the Java Point1, Point2 naming.
 *
 * @param List<Element> rootElements The element forest to inspect.
 * @return AttachmentPointId The first unused PointN code.
 */
internal fun nextAttachmentPointCode(rootElements: List<Element>): AttachmentPointId {
	var number = 1

	while (true) {
		val candidate = AttachmentPointId("Point$number")

		if (!isAttachmentPointCodeUsed(rootElements, candidate)) {
			return candidate
		}

		number++
	}
}

/**
 * Appends a new attachment point at the origin with zero rotation.
 *
 * @param Element element The element receiving the point.
 * @param AttachmentPointId code The unique code for the new point.
 * @return Element The element with the new point.
 */
internal fun addAttachmentPoint(element: Element, code: AttachmentPointId): Element =
	// document: element field attachmentPoints
	element.copy(attachmentPoints = element.attachmentPoints + AttachmentPoint(code = code))

/**
 * Removes one attachment point by its list index.
 *
 * @param Element element The element holding the point.
 * @param Int index The list index to remove.
 * @return Element The element without the point, or unchanged when the index is out of range.
 */
internal fun removeAttachmentPointAt(element: Element, index: Int): Element {
	if (index !in element.attachmentPoints.indices) {
		return element
	}

	// document: element field attachmentPoints
	val remainingPoints = element.attachmentPoints.filterIndexed { pointIndex, _ -> pointIndex != index }

	return element.copy(attachmentPoints = remainingPoints)
}

/**
 * Replaces the code of one attachment point by its list index.
 *
 * @param Element element The element holding the point.
 * @param Int index The list index to rename.
 * @param AttachmentPointId code The replacement code.
 * @return Element The element with the renamed point, or unchanged when the index is out of range.
 */
internal fun renameAttachmentPointAt(element: Element, index: Int, code: AttachmentPointId): Element {
	if (index !in element.attachmentPoints.indices) {
		return element
	}

	// document: element field attachmentPoints
	val updatedPoints =
		element.attachmentPoints.mapIndexed { pointIndex, point ->
			if (pointIndex == index) {
				point.copy(code = code)
			} else {
				point
			}
		}

	return element.copy(attachmentPoints = updatedPoints)
}

/**
 * Replaces one attachment point by its list index with a transformed copy.
 *
 * @param Element element The element holding the point.
 * @param Int index The list index to replace.
 * @param Function transform Produces the replacement point from the current one.
 * @return Element The element with the transformed point.
 */
internal fun updateAttachmentPointAt(
	element: Element,
	index: Int,
	transform: (AttachmentPoint) -> AttachmentPoint,
): Element {
	if (index !in element.attachmentPoints.indices) {
		return element
	}

	// document: element field attachmentPoints
	val updatedPoints =
		element.attachmentPoints.mapIndexed { pointIndex, point ->
			if (pointIndex == index) {
				transform(point)
			} else {
				point
			}
		}

	return element.copy(attachmentPoints = updatedPoints)
}

/**
 * Applies an edit to the attachment point with one code on one element through the session.
 *
 * @param EditorSession session The editing session to update.
 * @param ElementId elementName The element holding the attachment point.
 * @param AttachmentPointId pointCode The attachment point code to edit.
 * @param Function transform Produces the replacement point from the current one.
 * @return Boolean True when the session document changed.
 */
internal fun updateAttachmentPointInSession(
	session: EditorSession,
	elementName: ElementId,
	pointCode: AttachmentPointId,
	transform: (AttachmentPoint) -> AttachmentPoint,
): Boolean =
	session.updateElement(elementName) { element ->
		val pointIndex = findAttachmentPointIndex(element, pointCode)

		if (pointIndex < 0) {
			element
		} else {
			updateAttachmentPointAt(element, pointIndex, transform)
		}
	}

/**
 * Parses a numeric attachment point field, returning null for blank or malformed text.
 *
 * @param String text The field text to parse.
 * @return Double? The parsed number, or null when the text is not a number.
 */
internal fun parseAttachmentNumber(text: String): Double? = text.trim().toDoubleOrNull()

/**
 * Formats a number for an attachment point field without a trailing decimal zero.
 *
 * @param Double value The value to format.
 * @return String The compact numeric field text.
 */
internal fun formatAttachmentNumber(value: Double): String {
	if (!value.isFinite()) {
		return "0"
	}

	val rounded = round(value * 10000.0) / 10000.0
	val normalized = if (rounded == 0.0) 0.0 else rounded

	if (normalized == normalized.toLong().toDouble()) {
		return normalized.toLong().toString()
	}

	return normalized.toString().trimEnd('0').trimEnd('.')
}
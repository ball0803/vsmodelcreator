package at.vintagestory.modelcreator.edit

import at.vintagestory.modelcreator.runtime.facing.BlockFacing
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.AttachmentPointId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AttachmentPoint
import at.vintagestory.modelcreator.runtime.model.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Verifies the pure selection transforms, the target taxonomy, fitting, and the flat selection bridge.
 */
class SelectionOpsTest {
	private val body = SelectionTarget.Element(ElementId("Body"))
	private val arm = SelectionTarget.Element(ElementId("Arm"))
	private val bodyNorth = SelectionTarget.Face(ElementId("Body"), BlockFacing.NORTH)
	private val head = SelectionTarget.AttachmentPoint(AttachmentPointId("Head"))
	private val walk = SelectionTarget.Animation(AnimationId("Walk"))

	/**
	 * Builds the document the selection tests address.
	 *
	 * @return EditorDocument The test document.
	 */
	private fun document(): EditorDocument =
		EditorDocument(
			rootElements =
				listOf(
					Element(
						name = ElementId("Body"),
						attachmentPoints = listOf(AttachmentPoint(code = AttachmentPointId("Head"))),
						children = listOf(Element(name = ElementId("Arm"))),
					),
				),
			animations = listOf(Animation(name = AnimationId("Walk"))),
		)

	/**
	 * Verifies that an empty selection has no active target.
	 */
	@Test
	fun emptySelectionHasNoActive() {
		val selection = Selection()

		assertTrue(selection.isEmpty)
		assertEquals(0, selection.size)
		assertNull(selection.active)
	}

	/**
	 * Verifies that replace drops any prior selection and makes the new target the sole active member.
	 */
	@Test
	fun replaceSelectsOnlyTheTarget() {
		val first = SelectionOps.replace(body)
		val second = SelectionOps.replace(arm)

		assertEquals(setOf(arm), second.targets)
		assertEquals(arm, second.active)
		assertFalse(body in second)
		assertEquals(setOf(body), first.targets)
	}

	/**
	 * Verifies that toggle adds an absent target and removes a present one.
	 */
	@Test
	fun toggleAddsThenRemoves() {
		val added = SelectionOps.toggle(Selection(), body)

		assertEquals(setOf(body), added.targets)
		assertEquals(body, added.active)
		val removed = SelectionOps.toggle(added, body)

		assertTrue(removed.isEmpty)
		assertNull(removed.active)
	}

	/**
	 * Verifies that removing the active target falls the active back to a remaining member.
	 */
	@Test
	fun toggleRemovingActiveFallsBackToRemaining() {
		val twoSelected = SelectionOps.add(SelectionOps.replace(body), arm)

		assertEquals(arm, twoSelected.active)
		val afterRemove = SelectionOps.toggle(twoSelected, arm)

		assertEquals(setOf(body), afterRemove.targets)
		assertEquals(body, afterRemove.active)
	}

	/**
	 * Verifies that add extends the selection and promotes the added target to active.
	 */
	@Test
	fun addExtendsAndActivates() {
		val selection =
			SelectionOps.add(SelectionOps.add(SelectionOps.replace(body), arm), head)

		assertEquals(setOf(body, arm, head), selection.targets)
		assertEquals(head, selection.active)
		assertEquals(3, selection.size)
	}

	/**
	 * Verifies that adding a present target keeps the set and re-promotes it to active.
	 */
	@Test
	fun addExistingPromotesToActive() {
		val start = SelectionOps.add(SelectionOps.replace(body), arm)
		val reAdded = SelectionOps.add(start, body)

		assertEquals(setOf(body, arm), reAdded.targets)
		assertEquals(body, reAdded.active)
	}

	/**
	 * Verifies that clear returns an empty selection.
	 */
	@Test
	fun clearEmptiesSelection() {
		assertTrue(SelectionOps.clear().isEmpty)
	}

	/**
	 * Verifies that the contains operator reflects membership.
	 */
	@Test
	fun containsReflectsMembership() {
		val selection = SelectionOps.add(SelectionOps.replace(body), arm)

		assertTrue(body in selection)
		assertTrue(arm in selection)
		assertFalse(head in selection)
	}

	/**
	 * Verifies that selectAll gathers elements, enabled faces, attachment points, and animations.
	 */
	@Test
	fun selectAllGathersEverySelectableTargetAndExcludesDisabledFaces() {
		val disabledDocument =
			document().let { current ->
				val root = current.rootElements.first()
				val disabledNorth = root.faces.getValue(BlockFacing.NORTH).copy(enabled = false)
				val updatedRoot =
					root.copy(
						faces = root.faces + (BlockFacing.NORTH to disabledNorth),
						children =
							root.children.map { child ->
								child.copy(
									faces =
										child.faces +
											(
												BlockFacing.DOWN to
													child.faces.getValue(BlockFacing.DOWN).copy(enabled = false)
											),
								)
							},
					)

				current.copy(rootElements = listOf(updatedRoot))
			}
		val all = SelectionOps.selectAll(Selection(), disabledDocument)

		assertEquals(14, all.size)
		assertTrue(body in all)
		assertTrue(arm in all)
		assertTrue(head in all)
		assertTrue(walk in all)
		assertFalse(bodyNorth in all)
		assertTrue(all.active != null && all.active in all.targets)
	}

	/**
	 * Verifies that selectAll keeps the current active target when it stays selected.
	 */
	@Test
	fun selectAllKeepsExistingActive() {
		val all = SelectionOps.selectAll(SelectionOps.replace(body), document())

		assertEquals(body, all.active)
	}

	/**
	 * Verifies that invert complements the selectable domain and drops the now-deselected active target.
	 */
	@Test
	fun invertComplementsSelectableDomainAndDropsActive() {
		val inverted = SelectionOps.invert(SelectionOps.replace(body), document())

		assertEquals(15, inverted.size)
		assertFalse(body in inverted)
		assertTrue(arm in inverted)
		assertNull(inverted.active)
	}

	/**
	 * Verifies that by-kind select all and invert only touch targets of the requested kind.
	 */
	@Test
	fun selectAllOfKindAndInvertKindRespectKindBoundaries() {
		val faces = SelectionOps.selectAllOfKind(Selection(), document(), SelectableKind.Face)

		assertEquals(12, faces.size)
		assertTrue(faces.targets.all { target -> target is SelectionTarget.Face })
		val started = Selection(linkedSetOf(body, bodyNorth), bodyNorth)
		val inverted = SelectionOps.invertKind(started, document(), SelectableKind.Face)

		assertTrue(body in inverted)
		assertFalse(bodyNorth in inverted)
		assertEquals(12, inverted.size)
		assertNull(inverted.active)
	}

	/**
	 * Verifies that selectHierarchy expands an element target to its descendant elements.
	 */
	@Test
	fun selectHierarchyExpandsElementSubtrees() {
		val started = Selection(linkedSetOf(body, walk), walk)
		val expanded = SelectionOps.selectHierarchy(started, document())

		assertTrue(body in expanded)
		assertTrue(arm in expanded)
		assertTrue(walk in expanded)
		assertEquals(walk, expanded.active)
		assertTrue(SelectionOps.selectHierarchy(Selection(), document()).isEmpty)
	}

	/**
	 * Verifies that hasTarget finds every kind the document holds and rejects missing ids.
	 */
	@Test
	fun hasTargetFindsEveryKindAndRejectsMissingIds() {
		val current = document()

		assertTrue(current.hasTarget(body))
		assertTrue(current.hasTarget(arm))
		assertTrue(current.hasTarget(bodyNorth))
		assertTrue(current.hasTarget(head))
		assertTrue(current.hasTarget(walk))
		assertFalse(current.hasTarget(SelectionTarget.Element(ElementId("Ghost"))))
		assertFalse(current.hasTarget(SelectionTarget.Face(ElementId("Ghost"), BlockFacing.NORTH)))
		assertFalse(current.hasTarget(SelectionTarget.AttachmentPoint(AttachmentPointId("Ghost"))))
		assertFalse(current.hasTarget(SelectionTarget.Animation(AnimationId("Ghost"))))
	}

	/**
	 * Verifies that fittedTo drops stale targets and keeps the active target valid.
	 */
	@Test
	fun fittedToDropsStaleTargetsAndKeepsActiveValid() {
		val stale = SelectionTarget.Element(ElementId("Ghost"))
		val selection = Selection(linkedSetOf(body, stale), stale)
		val fitted = selection.fittedTo(document())

		assertEquals(setOf(body), fitted.targets)
		assertEquals(body, fitted.active)
		assertEquals(fitted, fitted.fittedTo(document()))
	}

	/**
	 * Verifies that the flat EditorSelection converts to typed targets and back.
	 */
	@Test
	fun selectionConvertsToAndFromEditorSelection() {
		val flat =
			EditorSelection(
				selectedElementId = ElementId("Body"),
				selectedFace = BlockFacing.EAST,
				selectedAnimationId = AnimationId("Walk"),
				currentFrame = 4,
				selectedAttachmentPointId = AttachmentPointId("Head"),
				playAnimation = true,
			)
		val typed = flat.toSelection()

		assertEquals(SelectionTarget.Face(ElementId("Body"), BlockFacing.EAST), typed.active)
		assertTrue(SelectionTarget.Element(ElementId("Body")) in typed)
		assertTrue(SelectionTarget.Face(ElementId("Body"), BlockFacing.EAST) in typed)
		assertTrue(SelectionTarget.AttachmentPoint(AttachmentPointId("Head")) in typed)
		assertTrue(SelectionTarget.Animation(AnimationId("Walk")) in typed)

		val roundTripped = typed.toEditorSelection(flat)

		assertEquals(ElementId("Body"), roundTripped.selectedElementId)
		assertEquals(BlockFacing.EAST, roundTripped.selectedFace)
		assertEquals(AnimationId("Walk"), roundTripped.selectedAnimationId)
		assertEquals(AttachmentPointId("Head"), roundTripped.selectedAttachmentPointId)
		assertEquals(4, roundTripped.currentFrame)
		assertTrue(roundTripped.playAnimation)
	}

	/**
	 * Verifies that subtreeTargets returns an element and its descendants in tree order.
	 */
	@Test
	fun subtreeTargetsListsAnElementAndItsDescendants() {
		val targets = document().subtreeTargets(body)

		assertEquals(listOf(body, arm), targets)
		assertEquals(listOf(head), document().subtreeTargets(head))
	}

	/**
	 * Verifies that SessionViewState fitting drops stale selection ids and rotated face cache entries.
	 */
	@Test
	fun sessionViewStateFittingDropsStaleIds() {
		val saved =
			SessionViewState(
				selection =
					EditorSelection(
						selectedElementId = ElementId("Ghost"),
						selectedFace = BlockFacing.NORTH,
						selectedAttachmentPointId = AttachmentPointId("Head"),
						selectedAnimationId = AnimationId("Walk"),
					),
				view =
					EditorViewState(
						rotatedFacesByElement =
							mapOf(
								ElementId("Body") to listOf(BlockFacing.NORTH),
								ElementId("Ghost") to listOf(BlockFacing.SOUTH),
							),
					),
			)
		val fitted = saved.fittedTo(document())

		assertNull(fitted.selection.selectedElementId)
		assertNull(fitted.selection.selectedFace)
		assertEquals(AttachmentPointId("Head"), fitted.selection.selectedAttachmentPointId)
		assertEquals(AnimationId("Walk"), fitted.selection.selectedAnimationId)
		assertEquals(setOf(ElementId("Body")), fitted.view.rotatedFacesByElement.keys)
	}

	/**
	 * Verifies that face targets remain valid when the owning element exists.
	 */
	@Test
	fun faceTargetsCheckTheOwningElement() {
		val current = document()
		val validFace = SelectionTarget.Face(ElementId("Body"), BlockFacing.WEST)
		val missingElementFace = SelectionTarget.Face(ElementId("Ghost"), BlockFacing.WEST)

		assertTrue(current.hasTarget(validFace))
		assertFalse(current.hasTarget(missingElementFace))
	}

	/**
	 * Verifies that disabled faces are still addressable by hasTarget even though selectAll skips them.
	 */
	@Test
	fun disabledFaceStillExistsForHasTarget() {
		val root = document().rootElements.first()
		val disabledNorth = root.faces.getValue(BlockFacing.NORTH).copy(enabled = false)
		val current =
			document().copy(
				rootElements =
					listOf(
						root.copy(faces = root.faces + (BlockFacing.NORTH to disabledNorth)),
					),
			)

		assertTrue(current.hasTarget(bodyNorth))
		assertFalse(bodyNorth in SelectionOps.selectAll(Selection(), current).targets)
	}

	/**
	 * Verifies that Face is a first-class selection kind.
	 */
	@Test
	fun faceKindSelectsOnlyFaces() {
		val faces = SelectionOps.selectAllOfKind(Selection(), document(), SelectableKind.Face)

		assertEquals(12, faces.size)
		assertTrue(faces.targets.all { target -> target is SelectionTarget.Face })
		assertTrue(bodyNorth in faces)
	}
}
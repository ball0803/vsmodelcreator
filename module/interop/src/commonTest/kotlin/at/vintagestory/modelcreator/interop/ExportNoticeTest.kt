package at.vintagestory.modelcreator.interop

import at.vintagestory.modelcreator.format.document.DocumentEditor
import at.vintagestory.modelcreator.runtime.id.AnimationId
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import at.vintagestory.modelcreator.runtime.model.AnimFrameElement
import at.vintagestory.modelcreator.runtime.model.Animation
import at.vintagestory.modelcreator.runtime.model.AnimationFrame
import at.vintagestory.modelcreator.runtime.model.Element
import at.vintagestory.modelcreator.runtime.model.TextureEntry
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExportNoticeTest {
	/**
	 * Prints a reason as its case name and field names so log lines never show an identity hash.
	 */
	@Test
	fun exportNoticeReasonsPrintStableText() {
		assertEquals("TextureHasNoFilePath", ExportNoticeReason.TextureHasNoFilePath.toString())
		assertEquals("MissingTextureSize", ExportNoticeReason.MissingTextureSize.toString())

		val unresolved = ExportNoticeReason.UnresolvedStepParent("GhostParent")
		val unsupported = ExportNoticeReason.UnsupportedValue("rescale")

		assertTrue(unresolved.toString().contains("GhostParent"), unresolved.toString())
		assertTrue(unresolved.toString().contains("UnresolvedStepParent"), unresolved.toString())
		assertTrue(unsupported.toString().contains("rescale"), unsupported.toString())
	}

	/**
	 * Describes a notice with its category, optional subject, and reason.
	 */
	@Test
	fun describeExportNoticeNamesCategorySubjectAndReason() {
		val onElement =
			ExportNotice.UnsupportedChange(
				ExportEntityCategory.Element,
				"Cube",
				ExportNoticeReason.UnresolvedStepParent("MissingParent"),
			)
		val onDocument =
			ExportNotice.UnsupportedChange(
				ExportEntityCategory.Document,
				null,
				ExportNoticeReason.UnsupportedValue("ambientocclusion"),
			)
		val incomplete = ExportNotice.IncompleteTexture("skin", ExportNoticeReason.MissingTextureSize)

		assertTrue(describeExportNotice(onElement).startsWith("[Element] Cube: "), describeExportNotice(onElement))
		assertEquals("[Document] UnsupportedValue(fieldName=ambientocclusion)", describeExportNotice(onDocument))
		assertEquals("[Texture] skin: MissingTextureSize", describeExportNotice(incomplete))
	}

	/**
	 * Collects notices for every detectable export issue in the runtime model.
	 */
	@Test
	fun exportCollectsNoticesForDetectableIssues() {
		val model =
			RuntimeModel(
				elements =
					listOf(
						Element(
							name = ElementId("Body"),
							stepParentId = ElementId("GhostParent"),
							rescale = true,
							windMode = 1,
							windData = 2,
						),
					),
				animations =
					listOf(
						Animation(
							name = AnimationId("Walk"),
							keyframes =
								listOf(
									AnimationFrame(
										frameNumber = 0,
										elements =
											listOf(
												AnimFrameElement(animatedElementId = ElementId("Body")),
												AnimFrameElement(animatedElementId = ElementId("MissingBone")),
											),
									),
								),
						),
					),
				textures =
					mapOf(
						TextureCode("blank") to TextureEntry(code = TextureCode("blank"), filePath = ""),
					),
				texturePaths = mapOf(TextureCode("skin") to "entity/skin"),
				missingTextures = mapOf(TextureCode("ghost") to "entity/ghost"),
				textureSizes = mapOf(TextureCode("skin") to TextureSize(16, 16)),
				editor = DocumentEditor(mountBackDropShape = "mount/backdrop"),
				ambientOcclusion = false,
			)
		val result = exportModelWithNotices("model.json", model)
		val notices = result.notices

		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Document,
					null,
					ExportNoticeReason.UnsupportedValue("mountBackDropShape"),
				),
			),
		)
		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Document,
					null,
					ExportNoticeReason.UnsupportedValue("ambientocclusion"),
				),
			),
		)
		assertTrue(notices.contains(ExportNotice.IncompleteTexture("blank", ExportNoticeReason.TextureHasNoFilePath)))
		assertTrue(notices.contains(ExportNotice.IncompleteTexture("ghost", ExportNoticeReason.TextureHasNoFilePath)))
		assertTrue(notices.contains(ExportNotice.IncompleteTexture("blank", ExportNoticeReason.MissingTextureSize)))
		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Element,
					"Body",
					ExportNoticeReason.UnsupportedValue("rescale"),
				),
			),
		)
		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Element,
					"Body",
					ExportNoticeReason.UnsupportedValue("windMode"),
				),
			),
		)
		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Element,
					"Body",
					ExportNoticeReason.UnsupportedValue("windData"),
				),
			),
		)
		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Element,
					"Body",
					ExportNoticeReason.UnresolvedStepParent("GhostParent"),
				),
			),
		)
		assertTrue(
			notices.contains(
				ExportNotice.UnsupportedChange(
					ExportEntityCategory.Animation,
					"Walk",
					ExportNoticeReason.UnresolvedAnimationElement("MissingBone"),
				),
			),
		)
		assertEquals(10, notices.size)
	}

	/**
	 * Keeps the legacy export signature identical to the notice-carrying export.
	 */
	@Test
	fun legacyExportMatchesExportWithNoticesBytes() {
		val model =
			RuntimeModel(
				elements = listOf(Element(name = ElementId("Cube"), rescale = true)),
			)
		val withNotices = exportModelWithNotices("model.json", model)
		val bytes = exportModel("model.json", model)

		assertContentEquals(withNotices.bytes, bytes)
		assertEquals(1, withNotices.notices.size)
		assertTrue(describeExportNotice(withNotices.notices.single()).contains("rescale"))
	}

	/**
	 * Reports nothing for a model whose values all have a faithful document representation.
	 */
	@Test
	fun cleanModelExportsWithNoNotices() {
		val model =
			RuntimeModel(
				elements = listOf(Element(name = ElementId("Cube"))),
				texturePaths = mapOf(TextureCode("skin") to "entity/skin"),
				textureSizes = mapOf(TextureCode("skin") to TextureSize(16, 16)),
			)
		val result = exportModelWithNotices("model.json", model)

		assertTrue(result.isEmpty)
		assertTrue(result.notices.isEmpty())
	}
}
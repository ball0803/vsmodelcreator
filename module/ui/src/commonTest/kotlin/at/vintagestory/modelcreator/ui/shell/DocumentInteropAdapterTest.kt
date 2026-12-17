package at.vintagestory.modelcreator.ui.shell

import at.vintagestory.modelcreator.edit.EditorDocument
import at.vintagestory.modelcreator.edit.ElementGroup
import at.vintagestory.modelcreator.edit.GroupChild
import at.vintagestory.modelcreator.edit.GroupId
import at.vintagestory.modelcreator.format.DocumentReadResult
import at.vintagestory.modelcreator.format.FormatRegistry
import at.vintagestory.modelcreator.runtime.id.ElementId
import at.vintagestory.modelcreator.runtime.id.TextureCode
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DocumentInteropAdapterTest {
	/** Probes texture files, reads PNG dimensions, records sizes, and reports missing files. */
	@Test
	fun ingestProbesTexturesAndReconcilesPixelDimensions() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/base".toPath())
			fileSystem.write("/base/bark.png".toPath()) { write(pngHeader(8, 8)) }
			val adapter = DocumentInteropAdapter(fileSystem = fileSystem)
			val result =
				adapter.ingest(
					fileName = "/docs/model.json",
					content = textureDocumentJson(),
					textureBasePath = "/base",
					projectType = "normal",
					noTextureScale = 2,
					textureFileExists = { path -> fileSystem.exists(path.toPath()) },
				)
			val loaded = assertIs<DocumentLoadResult.Loaded>(result)
			val bark = loaded.document.texturesByCode.getValue(TextureCode("bark"))
			val size = loaded.document.textureSizes.getValue(TextureCode("bark"))

			assertEquals(8, bark.width)
			assertEquals(8, bark.height)
			assertEquals(4.0, size.width, 0.0001)
			assertEquals(4.0, size.height, 0.0001)
			assertTrue(TextureCode("ghost") in loaded.document.missingTexturesByCode)
		} finally {
			fileSystem.close()
		}
	}

	/** Exports current texture paths with the configured base prefix stripped and without stale entries. */
	@Test
	fun exportDerivesTexturePathsFromTheCurrentDocument() {
		val fileSystem = FakeFileSystem()

		try {
			fileSystem.createDirectories("/base".toPath())
			fileSystem.write("/base/bark.png".toPath()) { write(pngHeader(8, 8)) }
			val adapter = DocumentInteropAdapter(fileSystem = fileSystem)
			val loaded =
				assertIs<DocumentLoadResult.Loaded>(
					adapter.ingest(
						fileName = "/docs/model.json",
						content = textureDocumentJson(),
						textureBasePath = "/base",
						textureFileExists = { path -> fileSystem.exists(path.toPath()) },
					),
				)
			val exported = adapter.export("model.json", loaded.document, saveDisabledFaces = true, textureBasePath = "/base")
			val decoded = assertIs<DocumentReadResult.Decoded>(FormatRegistry.default.decode("model.json", exported))

			assertEquals("bark", decoded.document.textures["bark"])
			assertEquals("ghost", decoded.document.textures["ghost"])
			assertFalse(String(exported).contains("/base/bark.png"))
		} finally {
			fileSystem.close()
		}
	}

	/** Preserves nested groups, names, visibility, and collapsed flags across adapter and format round trips. */
	@Test
	fun groupsRoundTripThroughAdapterAndFormat() {
		val adapter = DocumentInteropAdapter()
		val source =
			"""
			{
				"elements": [
					{ "name": "Body", "from": [0, 0, 0], "to": [1, 1, 1] },
					{ "name": "Hat", "from": [0, 1, 0], "to": [1, 2, 1] }
				],
				"editor": {
					"groups": [
						{
							"id": "group-1",
							"name": "Character",
							"visible": true,
							"collapsed": false,
							"children": [
								{ "group": "group-2" },
								{ "element": "Body" }
							]
						},
						{
							"id": "group-2",
							"name": "Accessories",
							"visible": false,
							"collapsed": true,
							"children": [
								{ "element": "Hat" }
							]
						}
					]
				}
			}
			""".trimIndent().encodeToByteArray()
		val loaded = assertIs<DocumentLoadResult.Loaded>(adapter.ingest("model.json", source, textureBasePath = null))
		val rootGroup = loaded.document.groups.first { group -> group.id == GroupId("group-1") }
		val nestedGroup = loaded.document.groups.first { group -> group.id == GroupId("group-2") }

		assertEquals("Character", rootGroup.name)
		assertEquals(true, rootGroup.visible)
		assertEquals(false, rootGroup.collapsed)
		assertEquals(
			listOf(GroupChild.GroupRef(GroupId("group-2")), GroupChild.ElementRef(ElementId("Body"))),
			rootGroup.children,
		)
		assertEquals("Accessories", nestedGroup.name)
		assertEquals(false, nestedGroup.visible)
		assertEquals(true, nestedGroup.collapsed)
		assertEquals(listOf(GroupChild.ElementRef(ElementId("Hat"))), nestedGroup.children)

		val exported = adapter.export("model.json", loaded.document, saveDisabledFaces = true)
		val decoded = assertIs<DocumentReadResult.Decoded>(FormatRegistry.default.decode("model.json", exported))
		val decodedRoot = decoded.document.editor.groups.first { group -> group.id == "group-1" }
		val decodedNested = decoded.document.editor.groups.first { group -> group.id == "group-2" }

		assertEquals("Character", decodedRoot.name)
		assertEquals(false, decodedNested.visible)
		assertEquals(true, decodedNested.collapsed)
		assertEquals(2, decodedRoot.children.size)
		assertEquals(1, decodedNested.children.size)

		val reloaded = assertIs<DocumentLoadResult.Loaded>(adapter.ingest("model.json", exported, textureBasePath = null))

		assertEquals(loaded.document.groups, reloaded.document.groups)
	}

	/** Merging remaps colliding imported group ids and names and rewrites their nested references. */
	@Test
	fun mergeRemapsCollidingGroupsAndRefs() {
		val adapter = DocumentInteropAdapter()
		val current =
			EditorDocument(
				groups =
					listOf(
						ElementGroup(
							id = GroupId("group-1"),
							name = "Group",
							children = listOf(GroupChild.ElementRef(ElementId("Existing"))),
						),
					),
			)
		val imported =
			EditorDocument(
				groups =
					listOf(
						ElementGroup(
							id = GroupId("group-1"),
							name = "Group",
							children = listOf(GroupChild.GroupRef(GroupId("group-2")), GroupChild.ElementRef(ElementId("New"))),
						),
						ElementGroup(id = GroupId("group-2"), name = "Nested"),
					),
			)
		val merged = adapter.merge(current, imported)

		assertEquals(3, merged.groups.size)
		assertEquals(GroupId("group-1"), merged.groups.first().id)
		assertEquals("Group", merged.groups.first().name)
		val remappedRoot = merged.groups.first { group -> group.name == "Group 2" }

		assertNotEquals(GroupId("group-1"), remappedRoot.id)
		val nestedReference = remappedRoot.children.filterIsInstance<GroupChild.GroupRef>().single()

		assertEquals("Nested", merged.groups.first { group -> group.id == nestedReference.groupId }.name)
	}

	/**
	 * Builds a minimal document JSON with one loadable and one missing texture.
	 *
	 * @return ByteArray The encoded document bytes.
	 */
	private fun textureDocumentJson(): ByteArray =
		"""
		{
			"elements": [
				{ "name": "Cube", "from": [0, 0, 0], "to": [1, 1, 1] }
			],
			"textures": {
				"bark": "bark",
				"ghost": "ghost"
			}
		}
		""".trimIndent().encodeToByteArray()

	/**
	 * Builds a minimal 24-byte PNG signature and IHDR header carrying the dimensions.
	 *
	 * @param Int width The PNG pixel width.
	 * @param Int height The PNG pixel height.
	 * @return ByteArray The PNG header bytes.
	 */
	private fun pngHeader(width: Int, height: Int): ByteArray =
		byteArrayOf(
			0x89.toByte(),
			0x50,
			0x4E,
			0x47,
			0x0D,
			0x0A,
			0x1A,
			0x0A,
			0,
			0,
			0,
			13,
			'I'.code.toByte(),
			'H'.code.toByte(),
			'D'.code.toByte(),
			'R'.code.toByte(),
			(width shr 24).toByte(),
			(width shr 16).toByte(),
			(width shr 8).toByte(),
			width.toByte(),
			(height shr 24).toByte(),
			(height shr 16).toByte(),
			(height shr 8).toByte(),
			height.toByte(),
		)
}
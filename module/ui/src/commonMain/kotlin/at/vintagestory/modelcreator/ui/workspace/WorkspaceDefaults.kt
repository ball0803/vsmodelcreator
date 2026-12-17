package at.vintagestory.modelcreator.ui.workspace

import kotlin.random.Random

/**
 * Mints a fresh, unique area id.  Uses a random token rather than a global counter so there is no
 * shared mutable state to make tests order-dependent or to reset across runs.  Uniqueness within a
 * single layout is overwhelmingly assured.  The id is never reused once a leaf is closed, so it is
 * safe as a stable Compose key and render-surface handle.
 *
 * @return String A new area id.
 */
fun newAreaId(): String = "area-" + Random.nextLong().toULong().toString(16)

/**
 * Mints a fresh, unique workspace id.  Like [newAreaId] it uses a random token rather than a counter,
 * and the id is locale-free and never reused.  The persisted layout keys on it, while a user-created
 * workspace's display name lives separately in [Workspace.name].
 *
 * @return String A new workspace id.
 */
fun newWorkspaceId(): String = "ws-" + Random.nextLong().toULong().toString(16)

/**
 * Deep-copies an area tree, minting a fresh id for every leaf.  Duplicating a workspace must not
 * reuse the source's leaf ids because those ids key view state and the render surface slots.  The
 * space kind and split orientation and ratio are preserved so the copy looks identical.
 *
 * @param AreaNode node The tree to clone.
 * @return AreaNode A structurally identical tree with fresh leaf ids.
 */
fun cloneAreaTree(node: AreaNode): AreaNode =
	when (node) {
		is LeafArea -> LeafArea(newAreaId(), node.space)
		is SplitNode -> node.copy(first = cloneAreaTree(node.first), second = cloneAreaTree(node.second))
	}

/**
 * Resolves a unique display name from [base] given the [existing] workspaces: returns [base]
 * unchanged when no other workspace already uses it, otherwise appends the lowest free numeric suffix
 * starting at 2.  Only stored [Workspace.name] values are considered taken; built-ins resolve their
 * title from id and never collide with a stored name.
 *
 * @param String base The desired base name.
 * @param List<Workspace> existing The current workspaces to avoid colliding with.
 * @return String A name not already used by any existing workspace.
 */
fun uniqueWorkspaceName(base: String, existing: List<Workspace>): String {
	val takenNames = existing.mapNotNull { workspace -> workspace.name }.toSet()

	if (base !in takenNames) {
		return base
	}

	var candidateSuffix = 2

	while ("$base $candidateSuffix" in takenNames) {
		candidateSuffix++
	}

	return "$base $candidateSuffix"
}

/**
 * The seeded default layout used when no saved layout exists.  Three workspaces:
 *
 *  - "modelling" puts Keyframes over the UV editor on the left, the 3D viewport in the middle, and
 *    the element tree over the element inspector on the right.
 *  - "texturing" puts the UV editor on the left, the viewport in the middle, and a right column of
 *    Textures over FaceInspector over ElementTree.
 *  - "animation" puts Keyframes on the left, the viewport in the middle, and a right column of
 *    ElementTree over KeyframeChannels.
 *
 * Modelling is active.  Each built-in seeds name = null so its tab stays localized.
 *
 * @return InterfaceLayout The default three-workspace layout.
 */
fun defaultLayout(): InterfaceLayout {
	val modelling =
		Workspace(
			id = "modelling",
			root =
				SplitNode(
					orientation = SplitOrientation.Horizontal,
					ratio = 0.2f,
					first =
						SplitNode(
							orientation = SplitOrientation.Vertical,
							ratio = 0.55f,
							first = LeafArea(newAreaId(), SpaceKind.Keyframes),
							second = LeafArea(newAreaId(), SpaceKind.UvEditor),
						),
					second =
						SplitNode(
							orientation = SplitOrientation.Horizontal,
							ratio = 0.6875f,
							first = LeafArea(newAreaId(), SpaceKind.Viewport),
							second =
								SplitNode(
									orientation = SplitOrientation.Vertical,
									ratio = 0.5f,
									first = LeafArea(newAreaId(), SpaceKind.ElementTree),
									second = LeafArea(newAreaId(), SpaceKind.ElementInspector),
								),
						),
				),
		)
	val texturing =
		Workspace(
			id = "texturing",
			root =
				SplitNode(
					orientation = SplitOrientation.Horizontal,
					ratio = 0.25f,
					first = LeafArea(newAreaId(), SpaceKind.UvEditor),
					second =
						SplitNode(
							orientation = SplitOrientation.Horizontal,
							ratio = 0.6667f,
							first = LeafArea(newAreaId(), SpaceKind.Viewport),
							second =
								SplitNode(
									orientation = SplitOrientation.Vertical,
									ratio = 0.34f,
									first = LeafArea(newAreaId(), SpaceKind.Textures),
									second =
										SplitNode(
											orientation = SplitOrientation.Vertical,
											ratio = 0.5f,
											first = LeafArea(newAreaId(), SpaceKind.FaceInspector),
											second = LeafArea(newAreaId(), SpaceKind.ElementTree),
										),
								),
						),
				),
		)
	val animation =
		Workspace(
			id = "animation",
			root =
				SplitNode(
					orientation = SplitOrientation.Horizontal,
					ratio = 0.2f,
					first = LeafArea(newAreaId(), SpaceKind.Keyframes),
					second =
						SplitNode(
							orientation = SplitOrientation.Horizontal,
							ratio = 0.6875f,
							first = LeafArea(newAreaId(), SpaceKind.Viewport),
							second =
								SplitNode(
									orientation = SplitOrientation.Vertical,
									ratio = 0.5f,
									first = LeafArea(newAreaId(), SpaceKind.ElementTree),
									second = LeafArea(newAreaId(), SpaceKind.KeyframeChannels),
								),
						),
				),
		)

	return InterfaceLayout(
		activeWorkspaceId = "modelling",
		workspaces = listOf(modelling, texturing, animation),
	)
}
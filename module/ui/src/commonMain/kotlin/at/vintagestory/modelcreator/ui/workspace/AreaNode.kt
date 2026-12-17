package at.vintagestory.modelcreator.ui.workspace

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How a [SplitNode] divides its space.  Horizontal lays the two children side by side, with a
 * vertical divider dragged left and right.  Vertical stacks them top over bottom, with a horizontal
 * divider.  The name follows the axis the children occupy, while the interface labels the visual
 * result as left/right versus top/bottom.
 */
@Serializable
enum class SplitOrientation {
	Horizontal,
	Vertical,
}

/**
 * A node in a workspace's recursive area tree: either a [SplitNode] or a [LeafArea].  A sealed
 * interface so the layout engine and reducer match exhaustively, and serializable so the whole tree
 * round-trips through the workspace layout setting.  Polymorphism uses a "type" discriminator with
 * the per-subtype [SerialName] values split and leaf.
 */
@Serializable
sealed interface AreaNode

/** The smallest fraction either child of a split may shrink to, keeping both areas usable. */
const val MIN_RATIO: Float = 0.05f

/**
 * An internal split: two child nodes divided along [orientation], with [ratio] giving the first
 * child's fraction of the axis from 0 to 1.  Splits nest arbitrarily, so [first] and [second] may
 * themselves be split nodes.  A split has no stable id because it is addressed structurally through
 * the leaves it contains.
 *
 * @property SplitOrientation orientation The division axis.
 * @property Float ratio The first child's fraction of the axis.
 * @property AreaNode first The leading child, left or top.
 * @property AreaNode second The trailing child, right or bottom.
 */
@Serializable
@SerialName("split")
data class SplitNode(
	val orientation: SplitOrientation,
	val ratio: Float,
	val first: AreaNode,
	val second: AreaNode,
) : AreaNode

/**
 * A leaf area hosting exactly one editor [space], identified by a stable, position-independent
 * [id].  The id is minted once and never reused, so a leaf keeps its identity when an unrelated area
 * splits or closes.  View state and the render surface slots key on this id.
 *
 * @property String id The stable, never-reused area identity.
 * @property SpaceKind space The editor space shown in this area.
 */
@Serializable
@SerialName("leaf")
data class LeafArea(
	val id: String,
	val space: SpaceKind,
) : AreaNode

/**
 * The first leaf under this node that [predicate] accepts, in tree order: a split's first child
 * before its second, left before right and top before bottom.  Returns null when none qualifies.
 *
 * @param Function predicate Whether a leaf qualifies.
 * @return LeafArea? The first qualifying leaf, or null.
 */
fun AreaNode.firstLeafOrNull(predicate: (LeafArea) -> Boolean): LeafArea? =
	when (this) {
		is LeafArea -> {
			if (predicate(this)) {
				this
			} else {
				null
			}
		}

		is SplitNode -> {
			first.firstLeafOrNull(predicate) ?: second.firstLeafOrNull(predicate)
		}
	}

/**
 * Every leaf's id under this node, in tree order: a split's first child before its second.
 *
 * @return List<String> The leaf ids.
 */
fun AreaNode.leafAreaIds(): List<String> =
	when (this) {
		is LeafArea -> listOf(id)
		is SplitNode -> first.leafAreaIds() + second.leafAreaIds()
	}

/**
 * Reports whether a leaf with [areaId] exists anywhere under this node.
 *
 * @param String areaId The leaf id to look for.
 * @return Boolean True when the tree contains that leaf.
 */
fun AreaNode.containsLeaf(areaId: String): Boolean = firstLeafOrNull { leaf -> leaf.id == areaId } != null
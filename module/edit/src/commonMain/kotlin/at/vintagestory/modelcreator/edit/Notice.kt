package at.vintagestory.modelcreator.edit

/**
 * Where the shell surfaces a [Notice]: the status-bar slot, or a transient label next to the pointer.
 */
enum class NoticePlacement {
	StatusBar,
	NearCursor,
	StatusBarAndNearCursor,
}

/**
 * A transient user notice: a stable message key plus a monotonic [serial] that distinguishes it from an
 * identical earlier message.  Carries a key rather than display text so this module stays presentation-free
 * and the UI layer resolves the localized string.
 *
 * @property String messageKey The stable notice key the UI layer resolves to a localized message.
 * @property Long serial The stamping order, where higher is newer.
 * @property NoticePlacement placement Where the shell surfaces this notice.
 * @property List<String> arguments The values the localized message formats in, empty for a message with none.
 */
data class Notice(
	val messageKey: String,
	val serial: Long,
	val placement: NoticePlacement = NoticePlacement.StatusBar,
	val arguments: List<String> = emptyList(),
)
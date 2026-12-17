package at.vintagestory.modelcreator.edit

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The session's notice channel: the current transient user notice, and the serial that tells a repeat of
 * the same message from the message it repeats.  Off the undo history and the change bus by design.
 */
class SessionNotices {
	private val mutableNotice = MutableStateFlow<Notice?>(null)

	/** The current transient user notice, or null when none is showing. */
	val notice: StateFlow<Notice?> = mutableNotice.asStateFlow()

	private var noticeSerial: Long = 0L

	/**
	 * Emits a transient user notice; it stays current until dismissed or replaced by a newer one.
	 *
	 * @param String messageKey The stable notice key the UI layer resolves to a localized message.
	 * @param NoticePlacement placement Where the shell surfaces the notice.
	 * @param List<String> arguments The values the message formats in, in its placeholder order.
	 */
	fun emit(
		messageKey: String,
		placement: NoticePlacement = NoticePlacement.StatusBar,
		arguments: List<String> = emptyList(),
	) {
		noticeSerial += 1
		mutableNotice.value = Notice(messageKey, noticeSerial, placement, arguments)
	}

	/**
	 * Dismisses the notice with the given [serial], but only if it is still the current one.
	 *
	 * @param Long serial The serial of the notice to dismiss.
	 */
	fun clear(serial: Long) {
		if (mutableNotice.value?.serial == serial) {
			mutableNotice.value = null
		}
	}
}
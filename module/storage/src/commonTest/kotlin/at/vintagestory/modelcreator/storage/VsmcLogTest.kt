package at.vintagestory.modelcreator.storage

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Unit-tests [VsmcLog]'s retained buffer and its sinks.  Resets the buffer before each case and
 * detaches every sink it attaches, because VsmcLog is an app-lifetime singleton.
 */
class VsmcLogTest {
	@BeforeTest
	fun reset() {
		VsmcLog.clear()
	}

	@Test
	fun infoRecordsAnInfoEntry() {
		VsmcLog.info("started")

		val entry = VsmcLog.entries.value.single()
		assertEquals(LogLevel.Info, entry.level)
		assertEquals("started", entry.message)
	}

	@Test
	fun warnRecordsAWarnEntry() {
		VsmcLog.warn("odd")

		assertEquals(LogLevel.Warn, VsmcLog.entries.value.single().level)
	}

	@Test
	fun errorWithCauseRecordsTheComposedMessage() {
		VsmcLog.error("could not open", RuntimeException("missing"))

		val entry = VsmcLog.entries.value.single()
		assertEquals(LogLevel.Error, entry.level)
		assertEquals("could not open: missing", entry.message)
	}

	@Test
	fun errorWithoutCauseRecordsTheBareMessage() {
		VsmcLog.error("plain failure")

		assertEquals("plain failure", VsmcLog.entries.value.single().message)
	}

	@Test
	fun bufferCapsAtTheMaximumDroppingOldest() {
		val cap = 2000
		val overflow = 50

		for (lineIndex in 0 until cap + overflow) {
			VsmcLog.info("line $lineIndex")
		}

		val entries = VsmcLog.entries.value
		assertEquals(cap, entries.size)
		assertEquals("line $overflow", entries.first().message)
		assertEquals("line ${cap + overflow - 1}", entries.last().message)
	}

	@Test
	fun aSinkReceivesEachLevelWithTheRetainedMessageAndTheCause() {
		val received = ArrayList<LogRecord>()
		val detach = VsmcLog.addSink { logged -> received.add(logged) }
		val failure = RuntimeException("missing")

		try {
			VsmcLog.info("started")
			VsmcLog.warn("odd")
			VsmcLog.error("could not open", failure)
		} finally {
			detach()
		}

		assertEquals(listOf(LogLevel.Info, LogLevel.Warn, LogLevel.Error), received.map { logged -> logged.level })
		assertEquals(VsmcLog.entries.value.map { entry -> entry.message }, received.map { logged -> logged.message })
		assertNull(received[0].cause)
		assertSame(failure, received[2].cause)
	}

	@Test
	fun aDetachedSinkReceivesNothingFurther() {
		val received = ArrayList<LogRecord>()
		val detach = VsmcLog.addSink { logged -> received.add(logged) }

		try {
			VsmcLog.info("before")
		} finally {
			detach()
		}

		VsmcLog.info("after")

		assertEquals(listOf("before"), received.map { logged -> logged.message })
		assertEquals(2, VsmcLog.entries.value.size, "the buffer still takes every line")
	}
}
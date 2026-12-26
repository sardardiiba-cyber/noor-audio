package ir.noor.audio.player

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sleep timer state shared by the UI and the playback service (same process).
 * The service enforces it, so it keeps working after the screen is closed.
 */
object SleepTimer {
    sealed interface State {
        data object Off : State
        data class Countdown(val endsAtElapsed: Long) : State
        data object EndOfTrack : State
    }

    private val mutable = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = mutable.asStateFlow()

    fun startMinutes(minutes: Int) = startMillis(minutes * 60_000L)

    fun startMillis(duration: Long) {
        mutable.value = State.Countdown(SystemClock.elapsedRealtime() + duration)
    }

    fun endOfTrack() {
        mutable.value = State.EndOfTrack
    }

    fun cancel() {
        mutable.value = State.Off
    }
}

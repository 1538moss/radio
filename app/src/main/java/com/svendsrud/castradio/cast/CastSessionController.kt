package com.svendsrud.castradio.cast

/**
 * Seam around the Google Cast SDK (CastContext/CastSession can't be faked directly),
 * so [com.svendsrud.castradio.ui.RadioViewModel] can be unit-tested against a fake.
 */
interface CastSessionController {

    val isAvailable: Boolean

    fun isSessionConnected(): Boolean

    /** contentId of whatever is loaded on the currently connected session, if any. */
    fun currentContentId(): String?

    fun currentPlayerState(): CastPlayerState?

    fun loadMedia(streamUrl: String, contentType: String, title: String)

    fun endSession()

    fun addListener(listener: CastSessionListener)

    fun removeListener(listener: CastSessionListener)
}

enum class CastPlayerState { BUFFERING, PLAYING, IDLE, IDLE_ERROR }

interface CastSessionListener {
    fun onSessionStarted()
    fun onSessionResumed()
    fun onSessionEnded()
    fun onSessionStartFailed()
    fun onSessionResumeFailed()
    fun onPlayerStateChanged(state: CastPlayerState)
}

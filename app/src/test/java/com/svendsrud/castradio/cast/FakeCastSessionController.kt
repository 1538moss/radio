package com.svendsrud.castradio.cast

class FakeCastSessionController(
    override val isAvailable: Boolean = true
) : CastSessionController {

    var sessionConnected: Boolean = false
    var contentId: String? = null
    var playerState: CastPlayerState? = null
    var endSessionCalled: Boolean = false
        private set
    val loadedMedia: MutableList<Triple<String, String, String>> = mutableListOf()

    private var listener: CastSessionListener? = null

    override fun isSessionConnected(): Boolean = sessionConnected

    override fun currentContentId(): String? = contentId

    override fun currentPlayerState(): CastPlayerState? = playerState

    override fun loadMedia(streamUrl: String, contentType: String, title: String) {
        loadedMedia += Triple(streamUrl, contentType, title)
    }

    override fun endSession() {
        endSessionCalled = true
    }

    override fun addListener(listener: CastSessionListener) {
        this.listener = listener
    }

    override fun removeListener(listener: CastSessionListener) {
        if (this.listener === listener) {
            this.listener = null
        }
    }

    fun hasListener(): Boolean = listener != null

    fun emitSessionStarted() = listener?.onSessionStarted()
    fun emitSessionResumed() = listener?.onSessionResumed()
    fun emitSessionEnded() = listener?.onSessionEnded()
    fun emitSessionStartFailed() = listener?.onSessionStartFailed()
    fun emitSessionResumeFailed() = listener?.onSessionResumeFailed()
    fun emitPlayerStateChanged(state: CastPlayerState) = listener?.onPlayerStateChanged(state)
}

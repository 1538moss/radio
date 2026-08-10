package com.svendsrud.castradio.cast

import android.content.Context
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleCastSessionController @Inject constructor(
    @ApplicationContext context: Context
) : CastSessionController {

    // Stasjonslisten må vises selv om Google Play Services / Cast-init feiler på enheten.
    private val castContext: CastContext? = try {
        CastContext.getSharedInstance(context)
    } catch (e: Exception) {
        null
    }

    override val isAvailable: Boolean = castContext != null

    private var listener: CastSessionListener? = null

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val state = currentPlayerState() ?: return
            listener?.onPlayerStateChanged(state)
        }
    }

    private val sessionManagerListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) {
            session.remoteMediaClient?.registerCallback(mediaCallback)
            listener?.onSessionStarted()
        }

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            session.remoteMediaClient?.registerCallback(mediaCallback)
            listener?.onSessionResumed()
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            session.remoteMediaClient?.unregisterCallback(mediaCallback)
            listener?.onSessionEnded()
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            listener?.onSessionStartFailed()
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            listener?.onSessionResumeFailed()
        }

        override fun onSessionStarting(session: CastSession) {}
        override fun onSessionEnding(session: CastSession) {}
        override fun onSessionResuming(session: CastSession, sessionId: String) {}
        override fun onSessionSuspended(session: CastSession, reason: Int) {}
    }

    init {
        castContext?.sessionManager?.let { manager ->
            manager.addSessionManagerListener(sessionManagerListener, CastSession::class.java)
            currentSession()?.remoteMediaClient?.registerCallback(mediaCallback)
        }
    }

    override fun isSessionConnected(): Boolean = currentSession()?.isConnected == true

    override fun currentContentId(): String? =
        currentSession()?.remoteMediaClient?.mediaStatus?.mediaInfo?.contentId

    override fun currentPlayerState(): CastPlayerState? {
        val mediaStatus = currentSession()?.remoteMediaClient?.mediaStatus ?: return null
        return when (mediaStatus.playerState) {
            MediaStatus.PLAYER_STATE_BUFFERING -> CastPlayerState.BUFFERING
            MediaStatus.PLAYER_STATE_PLAYING -> CastPlayerState.PLAYING
            MediaStatus.PLAYER_STATE_IDLE ->
                if (mediaStatus.idleReason == MediaStatus.IDLE_REASON_ERROR) {
                    CastPlayerState.IDLE_ERROR
                } else {
                    CastPlayerState.IDLE
                }
            else -> null
        }
    }

    override fun loadMedia(streamUrl: String, contentType: String, title: String) {
        val session = currentSession() ?: return
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK).apply {
            putString(MediaMetadata.KEY_TITLE, title)
        }
        val mediaInfo = MediaInfo.Builder(streamUrl)
            .setStreamType(MediaInfo.STREAM_TYPE_LIVE)
            .setContentType(contentType)
            .setMetadata(metadata)
            .build()
        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(true)
            .build()
        session.remoteMediaClient?.load(request)
    }

    override fun endSession() {
        castContext?.sessionManager?.endCurrentSession(true)
    }

    override fun addListener(listener: CastSessionListener) {
        this.listener = listener
    }

    override fun removeListener(listener: CastSessionListener) {
        if (this.listener === listener) {
            this.listener = null
        }
    }

    private fun currentSession(): CastSession? = castContext?.sessionManager?.currentCastSession
}

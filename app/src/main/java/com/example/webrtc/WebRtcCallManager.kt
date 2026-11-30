package com.example.webrtc

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.example.data.model.IceCandidateDoc
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

enum class WebRtcConnectionState {
    IDLE, INITIALIZING, CONNECTING, CONNECTED, DISCONNECTED, FAILED
}

class WebRtcCallManager(
    private val context: Context,
    private val onLocalIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    private val onOfferCreated: (String) -> Unit,
    private val onAnswerCreated: (String) -> Unit
) {
    private val eglBase: EglBase = EglBase.create()
    val eglContext: EglBase.Context get() = eglBase.eglBaseContext

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var remoteVideoTrack: VideoTrack? = null

    private val _connectionState = MutableStateFlow(WebRtcConnectionState.IDLE)
    val connectionState: StateFlow<WebRtcConnectionState> = _connectionState.asStateFlow()

    private val _micMuted = MutableStateFlow(false)
    val micMuted: StateFlow<Boolean> = _micMuted.asStateFlow()

    private val _speakerEnabled = MutableStateFlow(false)
    val speakerEnabled: StateFlow<Boolean> = _speakerEnabled.asStateFlow()

    private val _videoEnabled = MutableStateFlow(true)
    val videoEnabled: StateFlow<Boolean> = _videoEnabled.asStateFlow()

    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var isRemoteDescriptionSet = false

    fun initialize(isVideoCall: Boolean, customTurnUrl: String = "") {
        if (factory != null) return
        _connectionState.value = WebRtcConnectionState.INITIALIZING
        _videoEnabled.value = isVideoCall

        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )

        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()

        val iceServers = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
        )
        if (customTurnUrl.isNotBlank()) {
            iceServers.add(PeerConnection.IceServer.builder(customTurnUrl).createIceServer())
        }

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        peerConnection = factory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) {
                onLocalIceCandidate(candidate.sdpMid ?: "0", candidate.sdpMLineIndex, candidate.sdp)
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                Log.d(TAG, "ICE state: $state")
                _connectionState.value = when (state) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> WebRtcConnectionState.CONNECTED
                    PeerConnection.IceConnectionState.FAILED -> WebRtcConnectionState.FAILED
                    PeerConnection.IceConnectionState.DISCONNECTED,
                    PeerConnection.IceConnectionState.CLOSED -> WebRtcConnectionState.DISCONNECTED
                    else -> WebRtcConnectionState.CONNECTING
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                    remoteRenderer?.let { track.addSink(it) }
                }
            }

            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onAddStream(p0: MediaStream?) {}
            override fun onRemoveStream(p0: MediaStream?) {}
            override fun onDataChannel(p0: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
        })

        // Audio Track
        audioSource = factory?.createAudioSource(MediaConstraints())
        localAudioTrack = factory?.createAudioTrack("the98_audio_0", audioSource)?.apply {
            setEnabled(true)
        }
        localAudioTrack?.let { peerConnection?.addTrack(it, listOf("the98_stream")) }

        // Video Track if video call
        if (isVideoCall) {
            setupLocalVideo()
        }

        setSpeakerphone(isVideoCall)
    }

    private fun setupLocalVideo() {
        val f = factory ?: return
        val enumerator = Camera2Enumerator(context)
        val deviceName = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            ?: enumerator.deviceNames.firstOrNull()
        if (deviceName != null) {
            videoCapturer = enumerator.createCapturer(deviceName, null)
            videoSource = f.createVideoSource(videoCapturer?.isScreencast ?: false)
            surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
            videoCapturer?.initialize(surfaceTextureHelper, context.applicationContext, videoSource?.capturerObserver)
            try {
                videoCapturer?.startCapture(720, 1280, 30)
            } catch (e: Exception) {
                Log.e(TAG, "Camera capture start failed", e)
            }
            localVideoTrack = f.createVideoTrack("the98_video_0", videoSource)?.apply {
                setEnabled(true)
            }
            localVideoTrack?.let {
                peerConnection?.addTrack(it, listOf("the98_stream"))
                localRenderer?.let { sink -> it.addSink(sink) }
            }
        }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        localRenderer = renderer
        localVideoTrack?.addSink(renderer)
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteRenderer = renderer
        remoteVideoTrack?.addSink(renderer)
    }

    fun createOffer(isVideoCall: Boolean) {
        val pc = peerConnection ?: return
        _connectionState.value = WebRtcConnectionState.CONNECTING
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideoCall.toString()))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription) {
                pc.setLocalDescription(SimpleSdpObserver(), sdp)
                onOfferCreated(sdp.description)
            }
        }, constraints)
    }

    fun handleRemoteOfferAndCreateAnswer(offerSdp: String, isVideoCall: Boolean) {
        val pc = peerConnection ?: return
        _connectionState.value = WebRtcConnectionState.CONNECTING
        val remote = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                isRemoteDescriptionSet = true
                flushPendingCandidates()
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", isVideoCall.toString()))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(sdp: SessionDescription) {
                        pc.setLocalDescription(SimpleSdpObserver(), sdp)
                        onAnswerCreated(sdp.description)
                    }
                }, constraints)
            }
        }, remote)
    }

    fun handleRemoteAnswer(answerSdp: String) {
        if (isRemoteDescriptionSet || answerSdp.isBlank()) return
        val pc = peerConnection ?: return
        val remote = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                isRemoteDescriptionSet = true
                flushPendingCandidates()
            }
        }, remote)
    }

    fun addRemoteIceCandidate(doc: IceCandidateDoc) {
        val cand = IceCandidate(doc.sdpMid, doc.sdpMLineIndex.toInt(), doc.candidate)
        if (isRemoteDescriptionSet) {
            peerConnection?.addIceCandidate(cand)
        } else {
            pendingIceCandidates.add(cand)
        }
    }

    private fun flushPendingCandidates() {
        pendingIceCandidates.forEach { peerConnection?.addIceCandidate(it) }
        pendingIceCandidates.clear()
    }

    fun toggleMute() {
        val next = !_micMuted.value
        _micMuted.value = next
        localAudioTrack?.setEnabled(!next)
    }

    fun toggleVideo() {
        val next = !_videoEnabled.value
        _videoEnabled.value = next
        localVideoTrack?.setEnabled(next)
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(null)
    }

    fun setSpeakerphone(enabled: Boolean) {
        _speakerEnabled.value = enabled
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = enabled
    }

    fun release() {
        try {
            videoCapturer?.stopCapture()
            videoCapturer?.dispose()
        } catch (_: Exception) {
        }
        try {
            surfaceTextureHelper?.dispose()
            videoSource?.dispose()
            audioSource?.dispose()
            peerConnection?.close()
            peerConnection?.dispose()
            factory?.dispose()
            eglBase.release()
        } catch (_: Exception) {
        }
        factory = null
        peerConnection = null
        _connectionState.value = WebRtcConnectionState.IDLE
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.e(TAG, "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.e(TAG, "SDP set failure: $error")
        }
    }

    private companion object {
        const val TAG = "WebRtcCallManager"
    }
}

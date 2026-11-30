package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.model.CallSession
import com.example.data.repository.SocialAndCallRepository
import com.example.ui.components.The98Avatar
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.MissedCallRed
import com.example.ui.theme.The98DeepTeal
import com.example.ui.theme.The98Emerald
import com.example.webrtc.WebRtcCallManager
import com.example.webrtc.WebRtcConnectionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun IncomingCallScreen(
    call: CallSession,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val isVideo = call.callType == "VIDEO"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1F18), DarkBackground)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isVideo) "INCOMING VIDEO CALL" else "INCOMING VOICE CALL",
                style = MaterialTheme.typography.labelMedium,
                color = The98Emerald
            )
            Spacer(Modifier.height(24.dp))
            The98Avatar(call.callerName, call.callerPhotoUrl, size = 124.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = call.callerName.ifBlank { "THE98 User" },
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "THE98 CHAT WebRTC Encrypted Call",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onDecline,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MissedCallRed)
                        .testTag("decline_call_button")
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "Decline call", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text("Decline", color = Color.White)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onAccept,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(The98Emerald)
                        .testTag("accept_call_button")
                ) {
                    Icon(
                        if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                        contentDescription = "Accept call",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Accept", color = Color.White)
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    callId: String,
    currentUserId: String,
    turnServerUrl: String,
    socialRepo: SocialAndCallRepository,
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val callSession by socialRepo.observeCallSession(callId).collectAsState(initial = null)
    val isVideoCall = callSession?.callType == "VIDEO"
    val isCaller = callSession?.callerUid == currentUserId
    val participantUids = callSession?.participantUids.orEmpty()

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasPermissions = grants[Manifest.permission.RECORD_AUDIO] == true
    }

    LaunchedEffect(isVideoCall) {
        val required = if (isVideoCall) {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = required.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permLauncher.launch(missing.toTypedArray())
        } else {
            hasPermissions = true
        }
    }

    val callManager = remember(callId) {
        WebRtcCallManager(
            context = context,
            onLocalIceCandidate = { sdpMid, mLine, cand ->
                val sub = if (isCaller) "caller_candidates" else "callee_candidates"
                if (participantUids.isNotEmpty()) {
                    scope.launch {
                        socialRepo.addIceCandidate(callId, sub, participantUids, sdpMid, mLine, cand)
                    }
                }
            },
            onOfferCreated = { offerSdp ->
                scope.launch {
                    socialRepo.updateCallSdpOrStatus(callId, mapOf("offerSdp" to offerSdp))
                }
            },
            onAnswerCreated = { answerSdp ->
                scope.launch {
                    socialRepo.updateCallSdpOrStatus(callId, mapOf("answerSdp" to answerSdp, "status" to "ACTIVE"))
                }
            }
        )
    }

    val connState by callManager.connectionState.collectAsState()
    val micMuted by callManager.micMuted.collectAsState()
    val speakerOn by callManager.speakerEnabled.collectAsState()
    val videoEnabled by callManager.videoEnabled.collectAsState()

    var initialized by remember { mutableStateOf(false) }
    var offerProcessed by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    val remoteSub = if (isCaller) "callee_candidates" else "caller_candidates"
    val remoteCandidates by socialRepo.observeIceCandidates(callId, remoteSub, currentUserId)
        .collectAsState(initial = emptyList())
    val seenCandidateIds = remember { mutableSetOf<String>() }

    LaunchedEffect(hasPermissions, callSession?.id) {
        val session = callSession ?: return@LaunchedEffect
        if (hasPermissions && !initialized) {
            initialized = true
            callManager.initialize(session.callType == "VIDEO", turnServerUrl)
            if (session.callerUid == currentUserId && session.offerSdp.isBlank()) {
                callManager.createOffer(session.callType == "VIDEO")
            }
        }
    }

    LaunchedEffect(initialized, callSession?.offerSdp, callSession?.answerSdp, callSession?.status) {
        val session = callSession ?: return@LaunchedEffect
        if (!initialized) return@LaunchedEffect
        if (!isCaller && session.offerSdp.isNotBlank() && !offerProcessed) {
            offerProcessed = true
            callManager.handleRemoteOfferAndCreateAnswer(session.offerSdp, session.callType == "VIDEO")
        }
        if (isCaller && session.answerSdp.isNotBlank()) {
            callManager.handleRemoteAnswer(session.answerSdp)
        }
        if (session.status == "ENDED" || session.status == "DECLINED") {
            onCallEnded()
        }
    }

    LaunchedEffect(remoteCandidates) {
        remoteCandidates.forEach { cand ->
            if (seenCandidateIds.add(cand.id)) {
                callManager.addRemoteIceCandidate(cand)
            }
        }
    }

    LaunchedEffect(connState) {
        if (connState == WebRtcConnectionState.CONNECTED) {
            while (true) {
                delay(1000L)
                elapsedSec++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { callManager.release() }
    }

    val peerName = if (isCaller) callSession?.calleeName ?: "Calling..." else callSession?.callerName ?: "Connected"
    val peerPhoto = if (isCaller) callSession?.calleePhotoUrl else callSession?.callerPhotoUrl

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(The98DeepTeal, DarkBackground)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isVideoCall && hasPermissions) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(callManager.eglContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        callManager.attachRemoteRenderer(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(callManager.eglContext, null)
                        setMirror(true)
                        setZOrderMediaOverlay(true)
                        setEnableHardwareScaler(true)
                        callManager.attachLocalRenderer(this)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .size(width = 110.dp, height = 160.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                The98Avatar(peerName, peerPhoto, size = 128.dp)
                Spacer(Modifier.height(20.dp))
                Text(peerName, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val stateLabel = when {
                    !hasPermissions -> "Microphone permission required"
                    connState == WebRtcConnectionState.CONNECTED -> formatDurationMs(elapsedSec * 1000L)
                    callSession?.status == "ACTIVE" -> "Connecting media..."
                    else -> "Ringing..."
                }
                Text(stateLabel, style = MaterialTheme.typography.titleMedium, color = The98Emerald)
            }
        }

        if (!hasPermissions) {
            Button(
                onClick = {
                    val perms = if (isVideoCall) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                    else arrayOf(Manifest.permission.RECORD_AUDIO)
                    permLauncher.launch(perms)
                },
                colors = ButtonDefaults.buttonColors(containerColor = The98Emerald),
                modifier = Modifier.align(Alignment.Center).padding(top = 240.dp)
            ) {
                Text("Grant Call Permissions", color = Color.White)
            }
        }

        // Bottom Controls Bar
        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { callManager.setSpeakerphone(!speakerOn) },
                    modifier = Modifier.size(48.dp).clip(CircleShape)
                        .background(if (speakerOn) Color.White else Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(Icons.Filled.VolumeUp, "Speakerphone", tint = if (speakerOn) Color.Black else Color.White)
                }

                IconButton(
                    onClick = { callManager.toggleMute() },
                    modifier = Modifier.size(48.dp).clip(CircleShape)
                        .background(if (micMuted) Color.White else Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic, "Mute microphone", tint = if (micMuted) Color.Black else Color.White)
                }

                if (isVideoCall) {
                    IconButton(
                        onClick = { callManager.toggleVideo() },
                        modifier = Modifier.size(48.dp).clip(CircleShape)
                            .background(if (!videoEnabled) Color.White else Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(if (videoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff, "Toggle camera", tint = if (!videoEnabled) Color.Black else Color.White)
                    }
                    IconButton(
                        onClick = { callManager.switchCamera() },
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Filled.Cameraswitch, "Switch camera", tint = Color.White)
                    }
                }

                IconButton(
                    onClick = {
                        scope.launch {
                            socialRepo.updateCallSdpOrStatus(
                                callId,
                                mapOf("status" to "ENDED", "durationSeconds" to elapsedSec)
                            )
                            onCallEnded()
                        }
                    },
                    modifier = Modifier.size(54.dp).clip(CircleShape).background(MissedCallRed).testTag("end_call_button")
                ) {
                    Icon(Icons.Filled.CallEnd, "End call", tint = Color.White)
                }
            }
        }
    }
}

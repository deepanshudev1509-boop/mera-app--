package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

sealed interface VoiceConnectionState {
    data object Idle : VoiceConnectionState
    data class Connected(
        val channelId: String,
        val isBroadcasting: Boolean,
        val isLocalSpeaking: Boolean,
        val activeSpeakerDetected: Boolean
    ) : VoiceConnectionState
    data class Error(val message: String) : VoiceConnectionState
}

class WebRtcVoiceManager(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val currentUserId: String,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private val peerConnections = ConcurrentHashMap<String, PeerConnection>()
    private val pendingIceByPeer = ConcurrentHashMap<String, MutableList<IceCandidate>>()
    private val processedSignalIds = ConcurrentHashMap.newKeySet<String>()

    private var peersListener: ListenerRegistration? = null
    private var signalsListener: ListenerRegistration? = null
    private var statsPollJob: Job? = null
    private var localSilenceResetJob: Job? = null

    private var currentRoomId: String? = null
    private var isBroadcasting = false
    private var isMutedState = true
    private var noiseReductionEnabled = true
    private var previousAudioMode: Int? = null
    private var previousSpeakerphoneOn: Boolean? = null

    private val _connectionState = MutableStateFlow<VoiceConnectionState>(VoiceConnectionState.Idle)
    val connectionState: StateFlow<VoiceConnectionState> = _connectionState.asStateFlow()

    private val _localSpeaking = MutableStateFlow(false)
    val localSpeaking: StateFlow<Boolean> = _localSpeaking.asStateFlow()

    private val _remoteSpeakersActive = MutableStateFlow(false)
    val remoteSpeakersActive: StateFlow<Boolean> = _remoteSpeakersActive.asStateFlow()

    private val _remotePeerBroadcasting = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val remotePeerBroadcasting: StateFlow<Map<String, Boolean>> = _remotePeerBroadcasting.asStateFlow()

    private val _remoteSpeakingUids = MutableStateFlow<Set<String>>(emptySet())
    val remoteSpeakingUids: StateFlow<Set<String>> = _remoteSpeakingUids.asStateFlow()

    private val activeSpeakingPeers = ConcurrentHashMap.newKeySet<String>()

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()
    )

    @Synchronized
    private fun ensureFactory(): PeerConnectionFactory? {
        if (peerConnectionFactory != null) return peerConnectionFactory
        return try {
            val initOptions = PeerConnectionFactory.InitializationOptions
                .builder(appContext.applicationContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
            PeerConnectionFactory.initialize(initOptions)

            val adm = JavaAudioDeviceModule.builder(appContext.applicationContext)
                .setUseHardwareAcousticEchoCanceler(JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported())
                .setUseHardwareNoiseSuppressor(JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported())
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setSamplesReadyCallback { samples ->
                    onLocalAudioSamples(samples)
                }
                .createAudioDeviceModule()
            audioDeviceModule = adm

            val factory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()

            val audioConstraints = buildAudioConstraints(noiseReductionEnabled)
            val source = factory.createAudioSource(audioConstraints)
            val track = factory.createAudioTrack(LOCAL_AUDIO_TRACK_ID, source).apply {
                setEnabled(false)
            }
            localAudioSource = source
            localAudioTrack = track
            peerConnectionFactory = factory
            factory
        } catch (t: Throwable) {
            Log.w(TAG, "WebRTC engine unavailable in this environment: ${t.message}", t)
            _connectionState.value = VoiceConnectionState.Error("WebRTC voice unavailable on device")
            null
        }
    }

    private fun onLocalAudioSamples(samples: JavaAudioDeviceModule.AudioSamples) {
        if (!isBroadcasting || isMutedState || currentRoomId == null) {
            if (_localSpeaking.value) {
                _localSpeaking.value = false
                emitConnectedState()
            }
            return
        }
        val bytes = samples.data
        if (bytes.size < 2) return
        val sampleCount = bytes.size / 2
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val s = buffer.getShort().toDouble()
            sumSq += s * s
        }
        val rms = sqrt(sumSq / sampleCount)
        val speaking = rms > LOCAL_RMS_THRESHOLD
        if (speaking) {
            if (!_localSpeaking.value) {
                _localSpeaking.value = true
                emitConnectedState()
            }
            localSilenceResetJob?.cancel()
            localSilenceResetJob = scope.launch {
                delay(450L)
                if (_localSpeaking.value) {
                    _localSpeaking.value = false
                    emitConnectedState()
                }
            }
        }
    }

    fun joinChannel(channelId: String, startAsBroadcaster: Boolean, startMuted: Boolean) {
        if (channelId.isBlank()) return
        if (currentRoomId != null && currentRoomId != channelId) {
            leaveChannel()
        }
        currentRoomId = channelId
        isMutedState = startMuted || !startAsBroadcaster
        isBroadcasting = startAsBroadcaster && !isMutedState

        configureRoomAudioRouting(enable = true)

        val factory = ensureFactory()
        applyMicMuteState()

        if (factory == null) {
            return
        }

        emitConnectedState()
        publishPeerPresence(channelId, isBroadcasting)
        startSignalingListeners(channelId)
        startRemoteStatsPolling()
    }

    fun updateAudioRole(isSeated: Boolean, isMuted: Boolean) {
        isMutedState = isMuted || !isSeated
        isBroadcasting = isSeated && !isMuted
        applyMicMuteState()
        val roomId = currentRoomId ?: return
        publishPeerPresence(roomId, isBroadcasting)
        emitConnectedState()
    }

    fun setNoiseReduction(enabled: Boolean) {
        if (noiseReductionEnabled == enabled) return
        noiseReductionEnabled = enabled
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching {
            audioManager?.setParameters("noise_suppression=${if (enabled) "on" else "off"}")
        }
        val factory = peerConnectionFactory ?: return
        if (currentRoomId != null) {
            runCatching {
                val newSource = factory.createAudioSource(buildAudioConstraints(enabled))
                val newTrack = factory.createAudioTrack(LOCAL_AUDIO_TRACK_ID, newSource).apply {
                    setEnabled(isBroadcasting && !isMutedState)
                }
                peerConnections.values.forEach { pc ->
                    pc.senders.firstOrNull { it.track()?.kind() == "audio" }?.setTrack(newTrack, true)
                }
                localAudioTrack?.dispose()
                localAudioSource?.dispose()
                localAudioSource = newSource
                localAudioTrack = newTrack
            }.onFailure { err ->
                Log.w(TAG, "Unable to recreate noise-reduced track dynamically: ${err.message}")
            }
        }
    }

    private fun buildAudioConstraints(noiseSuppression: Boolean): MediaConstraints {
        val ns = if (noiseSuppression) "true" else "false"
        return MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", ns))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression2", ns))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", ns))
        }
    }

    fun leaveChannel() {
        val leavingRoom = currentRoomId
        currentRoomId = null
        isBroadcasting = false
        isMutedState = true
        _localSpeaking.value = false
        _remoteSpeakersActive.value = false
        _remotePeerBroadcasting.value = emptyMap()
        _remoteSpeakingUids.value = emptySet()
        activeSpeakingPeers.clear()
        applyMicMuteState()

        localSilenceResetJob?.cancel()
        localSilenceResetJob = null
        statsPollJob?.cancel()
        statsPollJob = null

        peersListener?.remove()
        peersListener = null
        signalsListener?.remove()
        signalsListener = null

        peerConnections.values.forEach { pc ->
            runCatching {
                pc.close()
                pc.dispose()
            }
        }
        peerConnections.clear()
        pendingIceByPeer.clear()
        processedSignalIds.clear()

        if (!leavingRoom.isNullOrBlank() && auth.currentUser?.uid == currentUserId) {
            db.collection("rooms").document(leavingRoom)
                .collection("rtc_peers").document(currentUserId)
                .delete()
        }

        configureRoomAudioRouting(enable = false)
        _connectionState.value = VoiceConnectionState.Idle
    }

    fun destroy() {
        leaveChannel()
        scope.cancel()
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { localAudioSource?.dispose() }
        localAudioSource = null
        runCatching { peerConnectionFactory?.dispose() }
        peerConnectionFactory = null
        runCatching { audioDeviceModule?.release() }
        audioDeviceModule = null
    }

    private fun applyMicMuteState() {
        val activeMic = isBroadcasting && !isMutedState && currentRoomId != null
        runCatching {
            localAudioTrack?.setEnabled(activeMic)
            audioDeviceModule?.setMicrophoneMute(!activeMic)
            peerConnections.values.forEach { pc ->
                runCatching { pc.setAudioRecording(activeMic) }
            }
        }
        if (!activeMic && _localSpeaking.value) {
            _localSpeaking.value = false
        }
    }

    private fun syncRemoteReceiverAudio(remoteUid: String, pc: PeerConnection, isRemoteBroadcasting: Boolean) {
        runCatching {
            pc.receivers.forEach { receiver ->
                val track = receiver.track()
                if (track?.kind() == "audio") {
                    track.setEnabled(isRemoteBroadcasting)
                }
            }
        }
        if (!isRemoteBroadcasting && activeSpeakingPeers.remove(remoteUid)) {
            _remoteSpeakingUids.value = activeSpeakingPeers.toSet()
            _remoteSpeakersActive.value = activeSpeakingPeers.isNotEmpty()
        }
    }

    private fun configureRoomAudioRouting(enable: Boolean) {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (enable) {
                if (previousAudioMode == null) {
                    previousAudioMode = audioManager.mode
                }
                if (previousSpeakerphoneOn == null) {
                    @Suppress("DEPRECATION")
                    previousSpeakerphoneOn = audioManager.isSpeakerphoneOn
                }
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = true
            } else {
                previousAudioMode?.let { audioManager.mode = it }
                previousAudioMode = null
                previousSpeakerphoneOn?.let {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = it
                }
                previousSpeakerphoneOn = null
            }
        }
    }

    private fun publishPeerPresence(roomId: String, broadcasting: Boolean) {
        if (auth.currentUser?.uid != currentUserId) return
        val payload = mapOf(
            "userId" to currentUserId,
            "roomId" to roomId,
            "isBroadcasting" to broadcasting,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("rooms").document(roomId)
            .collection("rtc_peers").document(currentUserId)
            .set(payload)
            .addOnFailureListener { err ->
                Log.w(TAG, "Failed to update WebRTC peer presence: ${err.message}")
            }
    }

    private fun startSignalingListeners(roomId: String) {
        peersListener?.remove()
        signalsListener?.remove()

        peersListener = db.collection("rooms").document(roomId)
            .collection("rtc_peers")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "WebRTC peers listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null || currentRoomId != roomId) return@addSnapshotListener

                val broadcastStatusByUid = LinkedHashMap<String, Boolean>(snapshot.documents.size)
                for (doc in snapshot.documents) {
                    val peerUid = doc.getString("userId") ?: doc.id
                    if (peerUid.isNotBlank()) {
                        broadcastStatusByUid[peerUid] = doc.getBoolean("isBroadcasting") == true
                    }
                }
                _remotePeerBroadcasting.value = broadcastStatusByUid

                val activeRemoteIds = broadcastStatusByUid.keys
                    .filter { it != currentUserId }
                    .toSet()

                val removedPeers = peerConnections.keys.filter { it !in activeRemoteIds }
                removedPeers.forEach { closePeer(it) }

                for (remoteUid in activeRemoteIds) {
                    val existingPc = peerConnections[remoteUid]
                    val remoteBroadcasting = broadcastStatusByUid[remoteUid] == true
                    if (existingPc == null) {
                        val shouldInitiate = currentUserId < remoteUid
                        val pc = createPeerConnection(roomId, remoteUid)
                        if (pc != null) {
                            syncRemoteReceiverAudio(remoteUid, pc, remoteBroadcasting)
                            if (shouldInitiate) {
                                createAndSendOffer(roomId, remoteUid, pc)
                            }
                        }
                    } else {
                        syncRemoteReceiverAudio(remoteUid, existingPc, remoteBroadcasting)
                    }
                }
            }

        signalsListener = db.collection("rooms").document(roomId)
            .collection("rtc_signals")
            .whereEqualTo("toUid", currentUserId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "WebRTC signals listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null || currentRoomId != roomId) return@addSnapshotListener

                for (change in snapshot.documentChanges) {
                    if (change.type != DocumentChange.Type.ADDED) continue
                    val doc = change.document
                    if (!processedSignalIds.add(doc.id)) continue
                    val fromUid = doc.getString("fromUid").orEmpty()
                    val type = doc.getString("type").orEmpty()
                    if (fromUid.isBlank() || fromUid == currentUserId) {
                        doc.reference.delete()
                        continue
                    }

                    when (type) {
                        "offer" -> {
                            val sdp = doc.getString("sdp").orEmpty()
                            if (sdp.isNotBlank()) {
                                handleIncomingOffer(roomId, fromUid, sdp)
                            }
                        }
                        "answer" -> {
                            val sdp = doc.getString("sdp").orEmpty()
                            if (sdp.isNotBlank()) {
                                handleIncomingAnswer(fromUid, sdp)
                            }
                        }
                        "ice" -> {
                            val candidateStr = doc.getString("candidate").orEmpty()
                            val sdpMid = doc.getString("sdpMid").orEmpty()
                            val sdpMLineIndex = (doc.get("sdpMLineIndex") as? Number)?.toInt() ?: 0
                            if (candidateStr.isNotBlank()) {
                                handleIncomingIce(fromUid, IceCandidate(sdpMid, sdpMLineIndex, candidateStr))
                            }
                        }
                    }
                    doc.reference.delete()
                }
            }
    }

    private fun createPeerConnection(roomId: String, remoteUid: String): PeerConnection? {
        peerConnections[remoteUid]?.let { return it }
        val factory = peerConnectionFactory ?: return null

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val observer = object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                Log.d(TAG, "WebRTC ICE state with $remoteUid: $state")
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null && currentRoomId == roomId) {
                    sendSignal(
                        roomId = roomId,
                        toUid = remoteUid,
                        type = "ice",
                        extra = mapOf(
                            "candidate" to candidate.sdp,
                            "sdpMid" to (candidate.sdpMid ?: "0"),
                            "sdpMLineIndex" to candidate.sdpMLineIndex
                        )
                    )
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(channel: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val allowed = _remotePeerBroadcasting.value[remoteUid] == true
                runCatching {
                    val track = receiver?.track()
                    if (track?.kind() == "audio") {
                        track.setEnabled(allowed)
                    }
                }
                Log.d(TAG, "Remote WebRTC audio track added from $remoteUid (allowed=$allowed)")
            }
            override fun onTrack(transceiver: RtpTransceiver?) = Unit
        }

        val pc = factory.createPeerConnection(rtcConfig, observer) ?: return null
        val activeMic = isBroadcasting && !isMutedState && currentRoomId == roomId
        runCatching {
            pc.setAudioPlayout(true)
            pc.setAudioRecording(activeMic)
        }
        localAudioTrack?.let { track ->
            pc.addTrack(track, listOf(LOCAL_MEDIA_STREAM_ID))
        }
        peerConnections[remoteUid] = pc
        return pc
    }

    private fun createAndSendOffer(roomId: String, remoteUid: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver("createOffer:$remoteUid") {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                pc.setLocalDescription(object : SimpleSdpObserver("setLocalOffer:$remoteUid") {
                    override fun onSetSuccess() {
                        sendSignal(
                            roomId = roomId,
                            toUid = remoteUid,
                            type = "offer",
                            extra = mapOf("sdp" to sdp.description)
                        )
                    }
                }, sdp)
            }
        }, constraints)
    }

    private fun handleIncomingOffer(roomId: String, fromUid: String, sdpText: String) {
        val pc = createPeerConnection(roomId, fromUid) ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.OFFER, sdpText)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteOffer:$fromUid") {
            override fun onSetSuccess() {
                drainPendingIce(fromUid, pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver("createAnswer:$fromUid") {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        if (answer == null) return
                        pc.setLocalDescription(object : SimpleSdpObserver("setLocalAnswer:$fromUid") {
                            override fun onSetSuccess() {
                                sendSignal(
                                    roomId = roomId,
                                    toUid = fromUid,
                                    type = "answer",
                                    extra = mapOf("sdp" to answer.description)
                                )
                            }
                        }, answer)
                    }
                }, constraints)
            }
        }, remoteDesc)
    }

    private fun handleIncomingAnswer(fromUid: String, sdpText: String) {
        val pc = peerConnections[fromUid] ?: return
        val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, sdpText)
        pc.setRemoteDescription(object : SimpleSdpObserver("setRemoteAnswer:$fromUid") {
            override fun onSetSuccess() {
                drainPendingIce(fromUid, pc)
            }
        }, remoteDesc)
    }

    private fun handleIncomingIce(fromUid: String, candidate: IceCandidate) {
        val pc = peerConnections[fromUid]
        if (pc != null && pc.remoteDescription != null) {
            pc.addIceCandidate(candidate)
        } else {
            val queue = pendingIceByPeer.getOrPut(fromUid) { mutableListOf() }
            synchronized(queue) {
                queue.add(candidate)
            }
        }
    }

    private fun drainPendingIce(peerUid: String, pc: PeerConnection) {
        val queued = pendingIceByPeer.remove(peerUid) ?: return
        synchronized(queued) {
            queued.forEach { pc.addIceCandidate(it) }
            queued.clear()
        }
    }

    private fun sendSignal(
        roomId: String,
        toUid: String,
        type: String,
        extra: Map<String, Any>
    ) {
        if (auth.currentUser?.uid != currentUserId || currentRoomId != roomId) return
        val payload = HashMap<String, Any>(extra.size + 5).apply {
            put("roomId", roomId)
            put("fromUid", currentUserId)
            put("toUid", toUid)
            put("type", type)
            put("createdAt", FieldValue.serverTimestamp())
            putAll(extra)
        }
        db.collection("rooms").document(roomId)
            .collection("rtc_signals")
            .add(payload)
            .addOnFailureListener { err ->
                Log.w(TAG, "Failed to send WebRTC $type signal to $toUid: ${err.message}")
            }
    }

    private fun closePeer(remoteUid: String) {
        pendingIceByPeer.remove(remoteUid)
        if (activeSpeakingPeers.remove(remoteUid)) {
            _remoteSpeakingUids.value = activeSpeakingPeers.toSet()
            _remoteSpeakersActive.value = activeSpeakingPeers.isNotEmpty()
        }
        peerConnections.remove(remoteUid)?.let { pc ->
            runCatching {
                pc.close()
                pc.dispose()
            }
        }
    }

    private fun startRemoteStatsPolling() {
        statsPollJob?.cancel()
        statsPollJob = scope.launch {
            while (isActive && currentRoomId != null) {
                val entries = peerConnections.entries.toList()
                if (entries.isEmpty()) {
                    if (activeSpeakingPeers.isNotEmpty() || _remoteSpeakersActive.value) {
                        activeSpeakingPeers.clear()
                        _remoteSpeakingUids.value = emptySet()
                        _remoteSpeakersActive.value = false
                        emitConnectedState()
                    }
                } else {
                    for ((remoteUid, pc) in entries) {
                        val isAllowedToBroadcast = _remotePeerBroadcasting.value[remoteUid] == true
                        if (!isAllowedToBroadcast) {
                            if (activeSpeakingPeers.remove(remoteUid)) {
                                _remoteSpeakingUids.value = activeSpeakingPeers.toSet()
                                _remoteSpeakersActive.value = activeSpeakingPeers.isNotEmpty()
                                emitConnectedState()
                            }
                            continue
                        }
                        pc.getStats { report ->
                            val active = report.statsMap.values.any { stats ->
                                stats.type == "inbound-rtp" &&
                                    stats.members["kind"] == "audio" &&
                                    ((stats.members["audioLevel"] as? Number)?.toDouble() ?: 0.0) > REMOTE_AUDIO_LEVEL_THRESHOLD
                            }
                            val changed = if (active) {
                                activeSpeakingPeers.add(remoteUid)
                            } else {
                                activeSpeakingPeers.remove(remoteUid)
                            }
                            if (changed) {
                                _remoteSpeakingUids.value = activeSpeakingPeers.toSet()
                                _remoteSpeakersActive.value = activeSpeakingPeers.isNotEmpty()
                                emitConnectedState()
                            }
                        }
                    }
                }
                delay(450L)
            }
        }
    }

    private fun emitConnectedState() {
        val roomId = currentRoomId ?: return
        _connectionState.value = VoiceConnectionState.Connected(
            channelId = roomId,
            isBroadcasting = isBroadcasting,
            isLocalSpeaking = _localSpeaking.value && isBroadcasting && !isMutedState,
            activeSpeakerDetected = _remoteSpeakersActive.value
        )
    }

    private open class SimpleSdpObserver(private val label: String) : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "$label create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "$label set failure: $error")
        }
    }

    private companion object {
        const val TAG = "WebRtcVoiceManager"
        const val LOCAL_AUDIO_TRACK_ID = "voice_party_local_audio"
        const val LOCAL_MEDIA_STREAM_ID = "voice_party_stream"
        const val LOCAL_RMS_THRESHOLD = 450.0
        const val REMOTE_AUDIO_LEVEL_THRESHOLD = 0.025
    }
}

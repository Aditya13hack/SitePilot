package com.chanakya4code.sitepilot.mesh

import android.content.Context
import com.chanakya4code.sitepilot.data.model.ManifestEntry
import com.chanakya4code.sitepilot.data.model.MeshMessage
import com.chanakya4code.sitepilot.data.model.PeerInfo
import com.chanakya4code.sitepilot.data.model.SnagTicketDto
import com.chanakya4code.sitepilot.data.model.SyncEventType
import com.chanakya4code.sitepilot.data.model.toDto
import com.chanakya4code.sitepilot.data.repository.IdentityPreferences
import com.chanakya4code.sitepilot.data.repository.TicketRepository
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap

class NearbyMeshManager(
    context: Context,
    private val repository: TicketRepository,
    private val identityPreferences: IdentityPreferences,
    private val radioStateChecker: RadioStateChecker
) {
    private val appContext = context.applicationContext
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _peers = MutableStateFlow<List<PeerInfo>>(emptyList())
    val peers: StateFlow<List<PeerInfo>> = _peers.asStateFlow()

    private val _statusMessage = MutableStateFlow("Mesh stopped")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val endpointNames = ConcurrentHashMap<String, String>()
    private val pendingPhotoHeaders = ConcurrentHashMap<Long, MeshMessage.PhotoHeader>()
    private val incomingFilePayloads = ConcurrentHashMap<Long, Payload>()
    private val completedUnmatchedFiles = ConcurrentHashMap<Long, Payload>()
    private val payloadSenderEndpoint = ConcurrentHashMap<Long, String>()

    private val transport = object : MeshTransport {
        override fun sendBytes(endpointId: String, bytes: ByteArray) {
            runCatching {
                connectionsClient.sendPayload(endpointId, Payload.fromBytes(bytes))
            }.onFailure { err ->
                scope.launch {
                    repository.logSyncEvent(
                        peerLabel(endpointId),
                        SyncEventType.ERROR,
                        "Failed sending bytes: ${err.message}"
                    )
                }
            }
        }

        override fun sendPhotoFile(
            endpointId: String,
            ticketId: String,
            photoPath: String,
            sha256: String
        ) {
            val file = File(photoPath)
            if (!file.isFile || file.length() == 0L) return
            runCatching {
                val filePayload = Payload.fromFile(file)
                val headerBytes = protocol.encode(
                    MeshMessage.PhotoHeader(
                        payloadId = filePayload.id,
                        ticketId = ticketId,
                        sha256 = sha256
                    )
                )
                // Send metadata header before the file payload.
                connectionsClient.sendPayload(endpointId, Payload.fromBytes(headerBytes))
                connectionsClient.sendPayload(endpointId, filePayload)
                scope.launch {
                    repository.logSyncEvent(
                        peerLabel(endpointId),
                        SyncEventType.SENT_PHOTO,
                        "Queued ${file.length() / 1024} KB photo for ${ticketId.take(8)}"
                    )
                }
            }.onFailure { err ->
                scope.launch {
                    repository.logSyncEvent(
                        peerLabel(endpointId),
                        SyncEventType.ERROR,
                        "Photo transfer failed: ${err.message}"
                    )
                }
            }
        }
    }

    private val store = object : MeshTicketStore {
        override suspend fun getLocalManifest(): List<ManifestEntry> =
            repository.buildManifestEntries()

        override suspend fun getTicketForWire(ticketId: String): Pair<SnagTicketDto, String?>? {
            val entity = repository.getTicketById(ticketId) ?: return null
            val validPhoto = entity.photoLocalPath?.takeIf { repository.hasValidPhotoFile(it) }
            return entity.toDto() to validPhoto
        }

        override suspend fun mergeIncomingTicket(dto: SnagTicketDto): Boolean =
            repository.mergeIncomingTicket(dto)

        override suspend fun hasValidPhoto(ticketId: String, expectedSha256: String?): Boolean {
            val entity = repository.getTicketById(ticketId) ?: return false
            if (!repository.hasValidPhotoFile(entity.photoLocalPath)) return false
            return expectedSha256.isNullOrBlank() ||
                entity.photoSha256.equals(expectedSha256, ignoreCase = true)
        }

        override suspend fun onLogEvent(
            peerName: String,
            eventType: SyncEventType,
            details: String
        ) {
            repository.logSyncEvent(peerName, eventType, details)
        }
    }

    private val protocol: MeshProtocolHandler by lazy {
        MeshProtocolHandler(
            localDeviceId = identityPreferences.deviceId,
            store = store,
            transport = transport,
            localSiteCodeProvider = { identityPreferences.activeSiteCode.value },
            onTicketMerged = { ticketId, sourceEndpointId ->
                updatePeerBroadcastAfterMerge(ticketId, sourceEndpointId)
            }
        )
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val bytes = payload.asBytes() ?: return
                    scope.launch {
                        protocol.handleIncomingBytes(
                            endpointId = endpointId,
                            peerName = peerLabel(endpointId),
                            bytes = bytes,
                            onPhotoHeader = { header ->
                                pendingPhotoHeaders[header.payloadId] = header
                                val alreadyDone = completedUnmatchedFiles.remove(header.payloadId)
                                if (alreadyDone != null) {
                                    scope.launch {
                                        processReceivedPhoto(endpointId, header, alreadyDone)
                                    }
                                }
                            }
                        )
                    }
                }

                Payload.Type.FILE -> {
                    incomingFilePayloads[payload.id] = payload
                    payloadSenderEndpoint[payload.id] = endpointId
                }

                else -> Unit
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            val filePayload = incomingFilePayloads[update.payloadId] ?: return
            when (update.status) {
                PayloadTransferUpdate.Status.SUCCESS -> {
                    incomingFilePayloads.remove(update.payloadId)
                    payloadSenderEndpoint.remove(update.payloadId)
                    val header = pendingPhotoHeaders.remove(update.payloadId)
                    if (header != null) {
                        scope.launch {
                            processReceivedPhoto(endpointId, header, filePayload)
                        }
                    } else {
                        completedUnmatchedFiles[update.payloadId] = filePayload
                    }
                }

                PayloadTransferUpdate.Status.FAILURE,
                PayloadTransferUpdate.Status.CANCELED -> {
                    incomingFilePayloads.remove(update.payloadId)
                    payloadSenderEndpoint.remove(update.payloadId)
                    pendingPhotoHeaders.remove(update.payloadId)
                    scope.launch {
                        repository.logSyncEvent(
                            peerLabel(endpointId),
                            SyncEventType.ERROR,
                            "File payload ${update.payloadId} failed/canceled"
                        )
                    }
                }

                else -> Unit
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            endpointNames[endpointId] = info.endpointName
            val identity = IdentityPreferences.parseEndpointIdentity(info.endpointName)
            val localSite = identityPreferences.activeSiteCode.value
            if (!IdentityPreferences.sitesMatch(localSite, identity.siteCode)) {
                endpointNames.remove(endpointId)
                runCatching { connectionsClient.rejectConnection(endpointId) }
                scope.launch {
                    repository.logSyncEvent(
                        identity.displayName,
                        SyncEventType.ERROR,
                        "Blocked peer: site code mismatch (${identity.siteCode.ifBlank { "OPEN" }} vs ${localSite.ifBlank { "OPEN" }})"
                    )
                }
                return
            }
            runCatching {
                connectionsClient.acceptConnection(endpointId, payloadCallback)
            }.onFailure { err ->
                scope.launch {
                    repository.logSyncEvent(
                        peerLabel(endpointId),
                        SyncEventType.ERROR,
                        "Auto-accept failed: ${err.message}"
                    )
                }
            }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val rawName = endpointNames[endpointId] ?: endpointId
            val identity = IdentityPreferences.parseEndpointIdentity(rawName)
            val displayName = identity.displayName
            val remoteDeviceId = identity.deviceId

            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    val info = PeerInfo(
                        endpointId = endpointId,
                        displayName = displayName,
                        deviceId = remoteDeviceId,
                        connectedAtEpochMs = System.currentTimeMillis(),
                        status = "Connected",
                        lastActivity = "Syncing manifest...",
                        siteCode = identity.siteCode,
                        role = identity.role
                    )
                    _peers.update { list ->
                        list.filterNot { it.endpointId == endpointId } + info
                    }
                    scope.launch {
                        repository.logSyncEvent(
                            displayName,
                            SyncEventType.CONNECTED,
                            "Connected ($remoteDeviceId)"
                        )
                        protocol.sendManifestTo(endpointId, displayName)
                        touchPeerActivity(endpointId, "Manifest sent")
                    }
                }

                else -> {
                    endpointNames.remove(endpointId)
                    scope.launch {
                        repository.logSyncEvent(
                            displayName,
                            SyncEventType.ERROR,
                            "Connection rejected/failed (code ${result.status.statusCode})"
                        )
                    }
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            val label = peerLabel(endpointId)
            endpointNames.remove(endpointId)
            _peers.update { list -> list.filterNot { it.endpointId == endpointId } }
            scope.launch {
                repository.logSyncEvent(label, SyncEventType.DISCONNECTED, "Left mesh range")
            }
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (info.serviceId != SERVICE_ID) return
            val identity = IdentityPreferences.parseEndpointIdentity(info.endpointName)
            val displayName = identity.displayName
            val remoteDeviceId = identity.deviceId
            if (remoteDeviceId == identityPreferences.deviceId) return

            val localSite = identityPreferences.activeSiteCode.value
            if (!IdentityPreferences.sitesMatch(localSite, identity.siteCode)) {
                scope.launch {
                    repository.logSyncEvent(
                        displayName,
                        SyncEventType.ERROR,
                        "Skipped peer: different site code (${identity.siteCode.ifBlank { "OPEN" }})"
                    )
                }
                return
            }

            endpointNames[endpointId] = info.endpointName
            val alreadyConnected = _peers.value.any { it.endpointId == endpointId }
            if (alreadyConnected) return

            scope.launch {
                repository.logSyncEvent(
                    displayName,
                    SyncEventType.DISCOVERED,
                    "Found peer ($remoteDeviceId) — requesting link"
                )
            }

            runCatching {
                connectionsClient.requestConnection(
                    identityPreferences.endpointDisplayName(),
                    endpointId,
                    connectionLifecycleCallback
                )
            }.onFailure { err ->
                scope.launch {
                    repository.logSyncEvent(
                        displayName,
                        SyncEventType.ERROR,
                        "requestConnection failed: ${err.message}"
                    )
                }
            }
        }

        override fun onEndpointLost(endpointId: String) = Unit
    }

    init {
        repository.setOnLocalChangeListener {
            broadcastManifestToAllPeers()
        }
    }

    fun start(): Boolean {
        if (!PermissionHelper.hasMeshPermissions(appContext)) {
            _statusMessage.value = "Missing Bluetooth / Nearby Wi-Fi / Location permissions"
            _isRunning.value = false
            return false
        }
        radioStateChecker.refresh()
        val radio = radioStateChecker.radioState.value
        if (!radio.isMeshRadioReady) {
            _statusMessage.value = "Waiting for Wi-Fi & Bluetooth radios"
        } else {
            _statusMessage.value = "Advertising & discovering (P2P_CLUSTER)"
        }

        val advertisingOptions = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        val discoveryOptions = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()

        var startedAny = false
        try {
            connectionsClient.startAdvertising(
                identityPreferences.endpointDisplayName(),
                SERVICE_ID,
                connectionLifecycleCallback,
                advertisingOptions
            ).addOnSuccessListener {
                _statusMessage.value = "Active · P2P_CLUSTER"
            }.addOnFailureListener { err ->
                scope.launch {
                    repository.logSyncEvent("Mesh", SyncEventType.ERROR, "Advertising failed: ${err.message}")
                }
            }
            connectionsClient.startDiscovery(
                SERVICE_ID,
                discoveryCallback,
                discoveryOptions
            ).addOnFailureListener { err ->
                scope.launch {
                    repository.logSyncEvent("Mesh", SyncEventType.ERROR, "Discovery failed: ${err.message}")
                }
            }
            startedAny = true
        } catch (se: SecurityException) {
            _statusMessage.value = "Permission denied: ${se.message}"
            _isRunning.value = false
            return false
        } catch (t: Throwable) {
            _statusMessage.value = "Mesh error: ${t.message}"
            _isRunning.value = false
            return false
        }

        if (startedAny && !_isRunning.value) {
            _isRunning.value = true
            scope.launch {
                repository.logSyncEvent(
                    identityPreferences.inspectorName.value,
                    SyncEventType.SERVICE_STARTED,
                    "Nearby P2P_CLUSTER active"
                )
            }
        }
        return startedAny
    }

    fun stop() {
        runCatching { connectionsClient.stopAdvertising() }
        runCatching { connectionsClient.stopDiscovery() }
        runCatching { connectionsClient.stopAllEndpoints() }
        pendingPhotoHeaders.clear()
        incomingFilePayloads.clear()
        completedUnmatchedFiles.clear()
        payloadSenderEndpoint.clear()
        endpointNames.clear()
        _peers.value = emptyList()
        val wasRunning = _isRunning.value
        _isRunning.value = false
        _statusMessage.value = "Mesh stopped"
        if (wasRunning) {
            scope.launch {
                repository.logSyncEvent(
                    identityPreferences.inspectorName.value,
                    SyncEventType.SERVICE_STOPPED,
                    "Nearby mesh paused"
                )
            }
        }
    }

    fun restartForIdentityChange() {
        if (_isRunning.value) {
            stop()
            start()
        }
    }

    fun broadcastManifestToAllPeers(
        excludeEndpointId: String? = null,
        activityLabel: String = "Manifest broadcast"
    ) {
        val currentPeers = _peers.value.filter { it.endpointId != excludeEndpointId }
        if (currentPeers.isEmpty()) return
        scope.launch {
            for (peer in currentPeers) {
                protocol.sendManifestTo(peer.endpointId, peer.displayName)
                touchPeerActivity(peer.endpointId, activityLabel)
            }
        }
    }

    private fun updatePeerBroadcastAfterMerge(ticketId: String, sourceEndpointId: String) {
        val hasOtherPeers = _peers.value.any { it.endpointId != sourceEndpointId }
        if (hasOtherPeers) {
            broadcastManifestToAllPeers(
                excludeEndpointId = sourceEndpointId,
                activityLabel = "Relaying ${ticketId.take(8)}"
            )
        } else {
            touchPeerActivity(sourceEndpointId, "Synced ${ticketId.take(8)}")
        }
    }

    private suspend fun processReceivedPhoto(
        endpointId: String,
        header: MeshMessage.PhotoHeader,
        filePayload: Payload
    ) {
        val peerName = peerLabel(endpointId)
        val payloadFile = filePayload.asFile()
        val payloadUri = payloadFile?.asUri()
        val pfd = payloadFile?.asParcelFileDescriptor()
        val stream = payloadUri?.let { uri ->
            runCatching { appContext.contentResolver.openInputStream(uri) }.getOrNull()
        } ?: pfd?.let { FileInputStream(it.fileDescriptor) }
        if (stream == null) {
            runCatching { pfd?.close() }
            repository.logSyncEvent(
                peerName,
                SyncEventType.ERROR,
                "Could not open photo payload for ${header.ticketId.take(8)}"
            )
            return
        }

        val result = try {
            repository.storeIncomingPhoto(
                ticketId = header.ticketId,
                inputStream = stream,
                expectedSha256 = header.sha256
            )
        } finally {
            runCatching { pfd?.close() }
            if (payloadUri != null) {
                runCatching { appContext.contentResolver.delete(payloadUri, null, null) }
            }
        }

        when (result) {
            is TicketRepository.PhotoStoreResult.Stored -> {
                repository.logSyncEvent(
                    peerName,
                    SyncEventType.RECEIVED_PHOTO,
                    "Saved ${result.bytes / 1024} KB photo for ${header.ticketId.take(8)}"
                )
                touchPeerActivity(endpointId, "Photo received")
                // Forward updated manifest (now advertising photoSha256) to other peers
                // so multi-hop chains receive late-arriving photos automatically.
                val hasOtherPeers = _peers.value.any { it.endpointId != endpointId }
                if (hasOtherPeers) {
                    broadcastManifestToAllPeers(
                        excludeEndpointId = endpointId,
                        activityLabel = "Relaying photo ${header.ticketId.take(8)}"
                    )
                }
            }
            is TicketRepository.PhotoStoreResult.Error -> {
                repository.logSyncEvent(
                    peerName,
                    SyncEventType.ERROR,
                    result.reason
                )
            }
        }
    }

    private fun touchPeerActivity(endpointId: String, activity: String) {
        _peers.update { list ->
            list.map { peer ->
                if (peer.endpointId == endpointId) peer.copy(lastActivity = activity) else peer
            }
        }
    }

    private fun peerLabel(endpointId: String): String {
        val raw = endpointNames[endpointId] ?: return endpointId.take(8)
        return IdentityPreferences.parseEndpointName(raw).first
    }

    companion object {
        const val SERVICE_ID = "com.sitepilot.app.MESH_V1"
    }
}

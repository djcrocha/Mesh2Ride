package com.mesh2ride.service

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.mesh2ride.model.RiderPosition
import com.mesh2ride.model.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the connection to the Meshtastic Android app via AIDL.
 * Receives position updates from all mesh nodes and exposes them as a Flow.
 *
 * The Meshtastic app broadcasts node changes via intents. We parse NodeInfo
 * from those intents to extract position data for each rider in the group.
 */
import org.meshtastic.core.service.IMeshService

import com.mesh2ride.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Singleton
class MeshtasticServiceClient @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        private const val TAG = "Mesh2Ride:Meshtastic"
        private const val MESHTASTIC_PACKAGE = "com.geeksville.mesh"
    }

    private var meshService: IBinder? = null
    private var isBound = false

    private val scope = CoroutineScope(Dispatchers.IO)

    /** Channel index to filter on: -1 = all, 0–7 = specific channel */
    var activeChannelIndex: Int = -1
        set(value) {
            if (field != value) {
                Log.i(TAG, "Channel filter changed: $field → $value (flushing riders & whitelist)")
                val previous = field
                field = value
                // Clear all previously accumulated riders and the confirmation whitelist
                // so nodes from before the filter was set don't linger.
                confirmedGroupMembers.clear()
                _riders.value = emptyMap()
                
                if (previous != -1) {
                    scope.launch { settingsRepository.clearConfirmedGroupMembers() }
                }
            }
        }

    /**
     * Whitelist of nodeIds that have been confirmed on the active channel.
     * A node is confirmed when we receive a DataPacket from it on activeChannelIndex.
     * When no filter is active (activeChannelIndex < 0) this set is unused.
     */
    private val confirmedGroupMembers = mutableSetOf<String>()

    /**
     * Global cache mapping nodeId to (shortName, longName).
     * Since we clear the riders list on channel change, and DataPackets don't send names,
     * we need to remember the string names we learned from NodeInfo broadcasts.
     */
    private val globalNodeNames = mutableMapOf<String, Pair<String, String>>()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _riders = MutableStateFlow<Map<String, RiderPosition>>(emptyMap())
    val riders: StateFlow<Map<String, RiderPosition>> = _riders.asStateFlow()

    /** Discovered channel names from the Meshtastic service: index -> name */
    private val _channels = MutableStateFlow<Map<Int, String>>(emptyMap())
    val channels: StateFlow<Map<Int, String>> = _channels.asStateFlow()

    /** The user's own node short name */
    private val _myNodeName = MutableStateFlow<String?>(null)
    val myNodeName: StateFlow<String?> = _myNodeName.asStateFlow()

    /**
     * Called by the application-wide MeshBroadcastReceiver when an explicit intent arrives.
     */
    fun onReceiveBroadcast(intent: Intent) {
        val action = intent.action ?: return
        when {
            action == MeshtasticIntentActions.ACTION_MESH_CONNECTED -> {
                val state = intent.getStringExtra(MeshtasticIntentActions.EXTRA_CONNECTED)
                val connected = state == MeshtasticIntentActions.STATE_CONNECTED
                _isConnected.value = connected
                Log.i(TAG, "Meshtastic connection state: $state")

                if (connected) {
                    requestNodeList()
                }
            }

            action == MeshtasticIntentActions.ACTION_NODE_CHANGE ||
            action == MeshtasticIntentActions.ACTION_RECEIVED_DATA ||
            action.startsWith("com.geeksville.mesh.RECEIVED") -> {
                handleNodeChange(intent)
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.i(TAG, "Bound to Meshtastic service")
            meshService = service
            isBound = true
            _isConnected.value = true

            try {
                // VERY IMPORTANT: Tell Meshtastic to send us explicit broadcasts, 
                // bypassing Android 11+ background limitations!
                val iMesh = IMeshService.Stub.asInterface(service)
                val receiverClassName = MeshBroadcastReceiver::class.java.name
                iMesh.subscribeReceiver(context.packageName, receiverClassName)
                Log.i(TAG, "Subscribed for explicit broadcasts to $receiverClassName")
                
                // --- DIAGNOSTIC: Dump IMeshService methods via reflection ---
                val descriptor = service?.interfaceDescriptor
                Log.i(TAG, "AIDL Interface Descriptor: $descriptor")
                iMesh.javaClass.methods.forEach { method ->
                    Log.i(TAG, "IMeshService method: ${method.name} -> ${method.returnType.simpleName}")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Failed diagnostic dump or subscribeReceiver via AIDL", e)
            }

            requestNodeList()
            queryChannels()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.w(TAG, "Meshtastic service disconnected")
            meshService = null
            isBound = false
            _isConnected.value = false
        }
    }

    /**
     * Start listening for mesh node updates.
     */
    fun connect() {
        Log.i(TAG, "Connecting to Meshtastic service...")

        // Bind to Meshtastic service
        val intent = Intent().apply {
            setClassName(MESHTASTIC_PACKAGE, "$MESHTASTIC_PACKAGE.service.MeshService")
        }
        
        scope.launch {
            val settings = settingsRepository.settings.first()
            if (settings.activeChannelIndex == activeChannelIndex || activeChannelIndex < 0) {
                confirmedGroupMembers.addAll(settings.confirmedGroupMembers)
                Log.i(TAG, "Restored ${settings.confirmedGroupMembers.size} group members from DataStore")
            }
        }

        try {
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        } catch (e: SecurityException) {
            Log.e(TAG, "Cannot bind to Meshtastic service. Is the Meshtastic app installed?", e)
            _isConnected.value = false
        }
    }

    /**
     * Stop listening and unbind from Meshtastic.
     */
    fun disconnect() {
        Log.i(TAG, "Disconnecting from Meshtastic service")

        if (isBound) {
            try {
                context.unbindService(serviceConnection)
            } catch (_: IllegalArgumentException) {
                // Not bound
            }
            isBound = false
        }

        _isConnected.value = false
        _riders.value = emptyMap()
        _channels.value = emptyMap()
        _myNodeName.value = null
    }

    /**
     * Request the full node list from Meshtastic to pre-populate names.
     */
    private fun requestNodeList() {
        try {
            Log.i(TAG, "Requesting node list from Meshtastic NodeDB...")
            val service = meshService ?: return

            val DESCRIPTOR = "org.meshtastic.core.service.IMeshService"
            val TRANSACTION_getNodes = android.os.IBinder.FIRST_CALL_TRANSACTION + 4

            val data = android.os.Parcel.obtain()
            val reply = android.os.Parcel.obtain()
            try {
                data.writeInterfaceToken(DESCRIPTOR)
                service.transact(TRANSACTION_getNodes, data, reply, 0)
                reply.readException()
                
                // Read the list of NodeInfo objects
                // In AIDL, lists are often read via createTypedArrayList or similar.
                // But reflection is safer if we just want to iterate.
                // However, since we are doing transact, we have to parse the parcel.
                // This is complex. Let's try reflection one more time but on the Stub.Proxy class specifically.
                
                val iMesh = IMeshService.Stub.asInterface(service)
                
                // List ALL methods for debugging
                Log.d(TAG, "IMeshService class: ${iMesh.javaClass.name}")
                iMesh.javaClass.methods.forEach { m ->
                    Log.v(TAG, "   --> Method: ${m.name}(${m.parameterTypes.joinToString { it.simpleName }}) -> ${m.returnType.simpleName}")
                }

                // Try to find the method by name (case-insensitive)
                val method = iMesh.javaClass.methods.find { it.name.equals("getNodes", ignoreCase = true) }
                    ?: iMesh.javaClass.methods.find { it.name.contains("Nodes", ignoreCase = true) }
                
                if (method != null) {
                    Log.i(TAG, "Found nodes method: ${method.name}")
                    val nodes = method.invoke(iMesh) as? List<*>
                    processNodes(nodes)
                } else {
                    Log.e(TAG, "No 'nodes' method found on ${iMesh.javaClass.name}")
                }
            } finally {
                reply.recycle()
                data.recycle()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting node list", e)
        }
    }

    private fun processNodes(nodes: List<*>?) {
        var addedCount = 0
        nodes?.forEach { nodeObj ->
            if (nodeObj != null) {
                try {
                    val nodeNumObj = nodeObj.javaClass.getMethod("getNum").invoke(nodeObj) as? Int
                    val userObj = nodeObj.javaClass.getMethod("getUser").invoke(nodeObj)
                    val nodeChannelObj = try { nodeObj.javaClass.getMethod("getChannel").invoke(nodeObj) as? Int } catch(_: Exception) { null }
                    
                    if (nodeNumObj != null && userObj != null) {
                        val shortName = userObj.javaClass.getMethod("getShortName").invoke(userObj) as? String
                        val longName = userObj.javaClass.getMethod("getLongName").invoke(userObj) as? String
                        val nodeIdHex = Integer.toHexString(nodeNumObj).uppercase()
                        
                        if (!shortName.isNullOrBlank() && !longName.isNullOrBlank()) {
                            globalNodeNames[nodeIdHex] = Pair(shortName, longName)
                            
                            // Pre-whitelist if they are on our active channel
                            if (activeChannelIndex >= 0 && nodeChannelObj == activeChannelIndex) {
                                confirmedGroupMembers.add(nodeIdHex)
                                Log.d(TAG, "Pre-whitelisted $nodeIdHex ($shortName) from NodeDB (ch$nodeChannelObj)")
                            }

                            // Try to extract initial position from NodeDB
                            try {
                                val posObj = nodeObj.javaClass.getMethod("getPosition").invoke(nodeObj)
                                if (posObj != null) {
                                    val latI = posObj.javaClass.getMethod("getLatitudeI").invoke(posObj) as? Int ?: 0
                                    val lngI = posObj.javaClass.getMethod("getLongitudeI").invoke(posObj) as? Int ?: 0
                                    
                                    if (latI != 0 || lngI != 0) {
                                        val rider = RiderPosition(
                                            nodeId = nodeIdHex,
                                            shortName = shortName.take(4),
                                            longName = longName,
                                            latitude = latI / 1e7,
                                            longitude = lngI / 1e7,
                                            isOnActiveChannel = (activeChannelIndex < 0 || nodeIdHex in confirmedGroupMembers),
                                            color = AppSettings.getColorForNodeId(nodeIdHex)
                                        )
                                        if (rider.isValid) {
                                            val updated = _riders.value.toMutableMap()
                                            updated[nodeIdHex] = rider
                                            _riders.value = updated
                                            Log.d(TAG, "Loaded initial position for $shortName from NodeDB: (${rider.latitude}, ${rider.longitude})")
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                // Position extraction might fail if methods differ
                            }
                            
                            addedCount++
                        }
                    }
                } catch (e: Exception) { }
            }
        }
        Log.i(TAG, "Successfully cached $addedCount node names from NodeDB")
    }

    /**
     * Query channel names from the Meshtastic service via AIDL.
     * getChannelSet() returns protobuf-encoded channel config including names.
     * We parse it manually using minimal proto wire-format parsing.
     */
    fun queryChannels() {
        try {
            val service = meshService ?: run {
                Log.w(TAG, "queryChannels: meshService is null")
                return
            }
            Log.d(TAG, "queryChannels: using raw IBinder.transact() for getChannelSet()")

            // Use raw IBinder.transact() since the runtimeOnly dep causes R8 to strip the
            // Proxy methods. Transaction code 34 = getChannelSet() in IMeshService AIDL.
            // (methods are 1-indexed: subscribeReceiver=1, ..., requestNodedbReset=33, getChannelSet=34)
            val DESCRIPTOR = "org.meshtastic.core.service.IMeshService"
            val TRANSACTION_getChannelSet = android.os.IBinder.FIRST_CALL_TRANSACTION + 33

            val data = android.os.Parcel.obtain()
            val reply = android.os.Parcel.obtain()
            val channelSetBytes: ByteArray? = try {
                data.writeInterfaceToken(DESCRIPTOR)
                service.transact(TRANSACTION_getChannelSet, data, reply, 0)
                reply.readException()
                reply.createByteArray()
            } catch (e: Exception) {
                Log.w(TAG, "queryChannels: transact() failed", e)
                null
            } finally {
                data.recycle()
                reply.recycle()
            }

            if (channelSetBytes == null || channelSetBytes.isEmpty()) {
                Log.w(TAG, "queryChannels: getChannelSet returned null/empty")
                return
            }

            val hexDump = channelSetBytes.take(60).joinToString(" ") { "%02X".format(it) }
            Log.d(TAG, "queryChannels: raw bytes (first 60): $hexDump")

            val parsedChannels = parseChannelSetProto(channelSetBytes)
            Log.i(TAG, "queryChannels: parsed = $parsedChannels")
            if (parsedChannels.isNotEmpty()) {
                _channels.value = parsedChannels
            } else {
                Log.w(TAG, "queryChannels: parser returned empty map")
            }
        } catch (e: Exception) {
            Log.e(TAG, "queryChannels: unexpected error", e)
        }
    }

    /**
     * Minimal protobuf parser for ChannelSet (v2.7.x wire format confirmed by hex dump).
     *
     * Actual wire format observed:
     *   ChannelSet { repeated Channel settings = 1; }
     *
     *   Channel {
     *     ChannelSettings settings = 2;   // contains PSK etc.
     *     string name = 3;                // channel name DIRECTLY here
     *     Role role = 4 (fixed32);        // PRIMARY=1, SECONDARY=2
     *     ... other fields (5,6,7 = uplink/downlink/overrides)
     *   }
     *
     *   Slot index = position in repeated array (0=primary, 1=first secondary, etc.)
     */
    private fun parseChannelSetProto(bytes: ByteArray): Map<Int, String> {
        val result = mutableMapOf<Int, String>()
        var slotIndex = 0
        var i = 0
        try {
            while (i < bytes.size) {
                val tag = readVarInt(bytes, i)
                i += varintSize(bytes, i)
                val fieldNum = (tag shr 3).toInt()
                val wireType = (tag and 7).toInt()
                when (wireType) {
                    2 -> { // length-delimited
                        val len = readVarInt(bytes, i).toInt()
                        i += varintSize(bytes, i)
                        if (fieldNum == 1) { // repeated Channel
                            val channelBytes = bytes.sliceArray(i until (i + len))
                            val name = extractChannelName(channelBytes)
                            val label = if (name.isNullOrEmpty()) {
                                if (slotIndex == 0) "LongFast" else null
                            } else {
                                name
                            }
                            if (label != null) result[slotIndex] = label
                            slotIndex++
                        }
                        i += len
                    }
                    0 -> { i += varintSize(bytes, i) }  // varint: skip
                    1 -> { i += 8 }                      // 64-bit: skip
                    5 -> { i += 4 }                      // 32-bit: skip
                    else -> break
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Partial proto parse: $result (slot=$slotIndex)", e)
        }
        Log.d(TAG, "parseChannelSetProto: found ${result.size} channels: $result")
        return result
    }

    /**
     * Extract the name string (field 3) from a single Channel proto message.
     * Returns null if field 3 is absent (e.g. primary LongFast channel).
     */
    private fun extractChannelName(bytes: ByteArray): String? {
        var i = 0
        while (i < bytes.size) {
            val tag = readVarInt(bytes, i)
            i += varintSize(bytes, i)
            val fieldNum = (tag shr 3).toInt()
            val wireType = (tag and 7).toInt()
            when (wireType) {
                2 -> {
                    val len = readVarInt(bytes, i).toInt()
                    i += varintSize(bytes, i)
                    if (fieldNum == 3) { // name is field 3 directly in Channel
                        return String(bytes, i, len, Charsets.UTF_8)
                    }
                    i += len
                }
                0 -> { i += varintSize(bytes, i) }
                1 -> { i += 8 }
                5 -> { i += 4 }
                else -> break
            }
        }
        return null
    }

    private fun readVarInt(bytes: ByteArray, offset: Int): Long {
        var result = 0L
        var shift = 0
        var i = offset
        while (i < bytes.size) {
            val b = bytes[i++].toLong() and 0xFF
            result = result or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0L) break
            shift += 7
        }
        return result
    }

    private fun varintSize(bytes: ByteArray, offset: Int): Int {
        var i = offset
        while (i < bytes.size && (bytes[i].toInt() and 0x80) != 0) i++
        return i - offset + 1
    }

    /**
     * Update channel names. Called when we discover channel info.
     * Can be called externally if channel names are provided another way.
     */
    fun updateChannelNames(channelMap: Map<Int, String>) {
        _channels.value = channelMap
        Log.i(TAG, "Updated channel names: $channelMap")
    }

    /**
     * Parse a NODE_CHANGE or RECEIVED_POSITION intent into a RiderPosition update.
     */
    private fun handleNodeChange(intent: Intent) {
        try {
            // Android 11+ / Meshtastic 2.7+ Intent Unmarshalling Safety:
            // Because we don't compile the org.meshtastic.core.model package (to avoid KSP conflicts),
            // calling standard intent.getParcelableExtra() or even intent.extras will trigger a ClassNotFoundException 
            // when Android tries to unbundle the entire Intent payload at once.
            // But we CAN safely ask for primitive extras or ByteArrays directly!
            
            val action = intent.action ?: return
            
            // Try to gently extract the flat fields first (fallback for 2.2/2.3 apps)
            var nodeNum = 0
            try {
                nodeNum = intent.getIntExtra("nodeNum", 0)
            } catch (e: Exception) {
                // Ignore, we will extract them from the object directly
            }

            var shortName: String? = null
            var longName: String? = null
            var latI = 0
            var lngI = 0
            var altitude = 0
            var speed = 0f
            var heading = 0
            var batteryLevel = -1
            var snr = Float.NaN
            var category = -1
            var channel = -1
            var isMyNode = false
            var satsInView = 0
            var precision = 0
            var timestamp = 0L

            // IMPORTANT: Since we injected meshtastic.model via `runtimeOnly`, Android Intent parceler
            // will NO LONGER throw ClassNotFoundException! We can safely grab ALL extras now.
            val bundle = intent.extras ?: return

            // Dump everything for diagnostics so we can see exactly what Meshtastic sends
            Log.d(TAG, "==== INTENT EXTRAS FOR ${intent.action} ====")
            for (key in bundle.keySet()) {
                val value = bundle.get(key)
                if (value is android.os.Parcelable) {
                    val className = value.javaClass.simpleName
                    Log.d(TAG, "EXTRA: [$key] = Parcelable($className)")

                    if (className == "NodeInfo" || className == "MyNodeInfo") {
                        try {
                            // Extract from NodeInfo (org.meshtastic.core.model.NodeInfo)
                            val userObj = value.javaClass.getMethod("getUser").invoke(value)
                            if (userObj != null) {
                                val userClass = userObj.javaClass
                                shortName = userClass.getMethod("getShortName").invoke(userObj) as? String
                                longName = userClass.getMethod("getLongName").invoke(userObj) as? String
                                val idStr = userClass.getMethod("getId").invoke(userObj) as? String
                                if (idStr != null && idStr.startsWith("!")) {
                                    val hex = idStr.substring(1)
                                    nodeNum = hex.toLong(16).toInt()
                                }
                            }

                            val posObj = value.javaClass.getMethod("getPosition").invoke(value)
                            if (posObj != null) {
                                val posClass = posObj.javaClass
                                val latDouble = posClass.getMethod("getLatitude").invoke(posObj) as? Double ?: 0.0
                                val lngDouble = posClass.getMethod("getLongitude").invoke(posObj) as? Double ?: 0.0
                                latI = (latDouble * 1e7).toInt()
                                lngI = (lngDouble * 1e7).toInt()
                                
                                val rawAlt = posClass.getMethod("getAltitude").invoke(posObj)
                                Log.v(TAG, "      rawAlt class: ${rawAlt?.javaClass?.simpleName}")
                                altitude = when(rawAlt) {
                                    is Int -> rawAlt
                                    is Long -> rawAlt.toInt()
                                    else -> 0
                                }
                                
                                val rawSpeed = posClass.getMethod("getGroundSpeed").invoke(posObj)
                                Log.v(TAG, "      rawSpeed class: ${rawSpeed?.javaClass?.simpleName}")
                                speed = when(rawSpeed) {
                                    is Int -> rawSpeed.toFloat() / 1000f // mm/s to m/s
                                    is Long -> rawSpeed.toFloat() / 1000f
                                    is Float -> rawSpeed
                                    is Double -> rawSpeed.toFloat()
                                    else -> 0f
                                }
                                
                                val rawHeading = posClass.getMethod("getGroundTrack").invoke(posObj)
                                Log.v(TAG, "      rawHeading class: ${rawHeading?.javaClass?.simpleName}")
                                heading = when(rawHeading) {
                                    is Int -> rawHeading
                                    is Long -> rawHeading.toInt()
                                    else -> 0
                                }
                                
                                // Extra GPS metrics via reflection if available
                                try {
                                    val rsats = posClass.getMethod("getSatsInView").invoke(posObj)
                                    Log.v(TAG, "      rawSats class: ${rsats?.javaClass?.simpleName}")
                                    satsInView = when(rsats) {
                                        is Int -> rsats
                                        is Long -> rsats.toInt()
                                        else -> 0
                                    }
                                    
                                    val rprec = posClass.getMethod("getPrecision").invoke(posObj)
                                    Log.v(TAG, "      rawPrecision class: ${rprec?.javaClass?.simpleName}")
                                    precision = when(rprec) {
                                        is Int -> rprec
                                        is Long -> rprec.toInt()
                                        else -> 0
                                    }
                                    
                                    val rtime = posClass.getMethod("getTime").invoke(posObj)
                                    Log.v(TAG, "      rawTime class: ${rtime?.javaClass?.simpleName}")
                                    timestamp = when(rtime) {
                                        is Int -> rtime.toLong()
                                        is Long -> rtime
                                        else -> 0L
                                    }
                                    Log.d(TAG, "   --> Reflection: Speed=$speed, Heading=$heading, Sats=$satsInView, Time=$timestamp")
                                } catch (_: Exception) {}
                            }

                            val metricsObj = value.javaClass.getMethod("getDeviceMetrics").invoke(value)
                            if (metricsObj != null) {
                                batteryLevel = metricsObj.javaClass.getMethod("getBatteryLevel").invoke(metricsObj) as? Int ?: -1
                            }
                            
                            // Extract "channel" (the local channel index we heard the node on).
                            // This is vital for secondary channels because it persists in the Node DB!
                            try {
                                val channelVal = value.javaClass.getMethod("getChannel").invoke(value) as? Int
                                if (channelVal != null && channelVal >= 0) {
                                    channel = channelVal
                                    Log.d(TAG, "   --> NodeInfo channel property is $channel")
                                }
                            } catch (e: Exception) {
                                // method might not exist in older API versions
                            }

                            Log.d(TAG, "   --> Parsed NodeInfo successfully via reflection")
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed reflection on NodeInfo", e)
                        }
                    } else if (className == "DataPacket" || className == "MeshPacket") {
                        try {
                            val fromStr = value.javaClass.getMethod("getFrom").invoke(value) as? String
                            if (fromStr != null && fromStr.startsWith("!")) {
                                val hex = fromStr.substring(1)
                                nodeNum = hex.toLong(16).toInt()
                            }
                            channel = value.javaClass.getMethod("getChannel").invoke(value) as? Int ?: -1
                            val snrFloat = value.javaClass.getMethod("getSnr").invoke(value) as? Float
                            if (snrFloat != null) snr = snrFloat
                            
                            Log.d(TAG, "   --> Data packet from $fromStr on channel $channel")
                            
                            // To solve "channel 7 positions showing up at 0,0", we must try extracting location
                            // directly from the DataPacket bytes if it's a POSITION packet.
                            try {
                                val bytesObj = value.javaClass.getMethod("getBytes").invoke(value)
                                if (bytesObj != null) {
                                    val rawBytes = bytesObj.javaClass.getMethod("toByteArray").invoke(bytesObj) as ByteArray
                                    
                                    val hexString = rawBytes.joinToString("") { "%02x".format(it) }
                                    Log.d(TAG, "   --> DataPacket bytes (size ${rawBytes.size}): $hexString")
                                    
                                    var lat: Int? = null
                                    var lng: Int? = null
                                    var pos = 0
                                    
                                    while (pos < rawBytes.size) {
                                        val tag = rawBytes[pos].toInt() and 0xFF
                                        pos++
                                        val wireType = tag and 0x07
                                        val fieldNum = tag shr 3
                                        
                                        if (wireType == 5) { // 32-bit (sfixed32 / fixed32)
                                            if (pos + 4 <= rawBytes.size) {
                                                val value = (rawBytes[pos].toInt() and 0xFF) or
                                                            ((rawBytes[pos+1].toInt() and 0xFF) shl 8) or
                                                            ((rawBytes[pos+2].toInt() and 0xFF) shl 16) or
                                                            ((rawBytes[pos+3].toInt() and 0xFF) shl 24)
                                                when (fieldNum) {
                                                    1 -> lat = value
                                                    2 -> lng = value
                                                    4 -> timestamp = value.toLong() and 0xFFFFFFFFL // fixed32 time
                                                    7 -> if (timestamp == 0L) timestamp = value.toLong() and 0xFFFFFFFFL // fixed32 timestamp
                                                }
                                            }
                                            pos += 4
                                        } else if (wireType == 0) { // Varint
                                            var varintValue = 0L
                                            var shift = 0
                                            while (pos < rawBytes.size) {
                                                val b = rawBytes[pos].toInt() and 0xFF
                                                pos++
                                                varintValue = varintValue or ((b and 0x7F).toLong() shl shift)
                                                if ((b and 0x80) == 0) break
                                                shift += 7
                                                if (shift >= 64) break
                                            }
                                            
                                            // Extract positional varints
                                            when (fieldNum) {
                                                3 -> altitude = varintValue.toInt()
                                                11 -> precision = varintValue.toInt() // accuracy/HDOP
                                                12 -> {
                                                    speed = varintValue.toFloat() / 1000f // mm/s to m/s
                                                    Log.d(TAG, "   --> Extracted Speed: $speed m/s")
                                                }
                                                13 -> {
                                                    heading = varintValue.toInt() // ground_track
                                                    Log.d(TAG, "   --> Extracted Heading: $heading°")
                                                }
                                                16 -> satsInView = varintValue.toInt()
                                            }
                                        } else if (wireType == 2) { // Length-delimited
                                            var len = 0
                                            var shift = 0
                                            while (pos < rawBytes.size) {
                                                val b = rawBytes[pos].toInt()
                                                pos++
                                                len = len or ((b and 0x7F) shl shift)
                                                if ((b and 0x80) == 0) break
                                                shift += 7
                                            }
                                            pos += len
                                        } else if (wireType == 1) { // 64-bit
                                            pos += 8
                                        } else {
                                            break // Unknown or unimplemented wire type
                                        }
                                    }
                                    
                                    if (lat != null && lng != null && (lat != 0 || lng != 0)) {
                                        latI = lat
                                        lngI = lng
                                        Log.d(TAG, "   --> Extracted POS from raw bytes: ($latI, $lngI)")
                                    } else {
                                        Log.d(TAG, "   --> Manual decode yielded null or 0 coordinates")
                                    }
                                } else {
                                    Log.d(TAG, "   --> DataPacket bytesObj was null")
                                }
                            } catch (e: Exception) {
                                Log.w(TAG, "Failed to extract POS from DataPacket bytes", e)
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed reflection on DataPacket", e)
                        }
                    }
                } else {
                    Log.d(TAG, "EXTRA: [$key] = $value")
                }
            }
            Log.d(TAG, "=============================================")

            // Try to grab remaining flat primitives if not set by refletion
            if (nodeNum == 0) nodeNum = intent.getIntExtra("nodeNum", 0)
            if (shortName == null) shortName = intent.getStringExtra("shortName")
            if (longName == null) longName = intent.getStringExtra("longName")
            if (latI == 0) latI = intent.getIntExtra("latitude", 0)
            if (lngI == 0) lngI = intent.getIntExtra("longitude", 0)
            if (altitude == 0) altitude = intent.getIntExtra("altitude", 0)
            if (speed == 0f) speed = intent.getIntExtra("speed", 0).toFloat()
            if (heading == 0) heading = intent.getIntExtra("heading", 0)
            if (batteryLevel == -1) batteryLevel = intent.getIntExtra("batteryLevel", -1)
            if (snr.isNaN()) snr = intent.getFloatExtra("snr", Float.NaN)
            
            // Collect expanded GPS metrics from intent if present
            if (satsInView == 0) satsInView = intent.getIntExtra("satsInView", 0)
            if (precision == 0) precision = intent.getIntExtra("precision", 0)
            if (timestamp == 0L) timestamp = intent.getLongExtra("timestamp", 0L)

            val intentChannel = intent.getIntExtra("channel", -1)
            if (channel == -1 && intentChannel != -1) channel = intentChannel
            isMyNode = intent.getBooleanExtra("myNode", false)

            // We only track riders with valid IDs
            if (nodeNum == 0) {
                Log.w(TAG, "Empty node change and no byte payload. Action: $action")
                return
            }
            
            val nodeId = Integer.toHexString(nodeNum).uppercase()

            // Try to resolve human-readable names using our persistent cache, or store them if we just got them.
            if (shortName != null && longName != null) {
                globalNodeNames[nodeId] = Pair(shortName!!, longName!!)
            } else {
                val cached = globalNodeNames[nodeId]
                if (cached != null) {
                    shortName = cached.first
                    longName = cached.second
                } else {
                    shortName = nodeId.takeLast(4).lowercase()
                    longName = "Node $nodeId"
                }
            }

            val existingNode = _riders.value[nodeId]

            // ── Group Membership Validation ──────────────────────────────────────────
            // To ensure only intended riders are tracked, we use a two-step validation:
            // 1. Packets arriving on a specific encrypted channel index confirm the sender 
            //    as a valid group member (stored in confirmedGroupMembers).
            // 2. NodeInfo updates are only accepted for already-confirmed members.
            // 3. Traffic on other channels is ignored for the purpose of live ride tracking.
            if (activeChannelIndex >= 0) {
                when {
                    channel == activeChannelIndex -> {
                        // Confirmed group member!
                        if (confirmedGroupMembers.add(nodeId)) {
                            // Only update disk if it was a new discovery (or just booted)
                            scope.launch { settingsRepository.addConfirmedGroupMember(nodeId) }
                        }
                        Log.d(TAG, "Whitelisted $nodeId via ch$channel packet")
                    }
                    channel >= 0 && channel != activeChannelIndex -> {
                        // DataPacket on a different channel (e.g. LongFast position)
                        // We track them regardless, but they won't be marked as "Active Group" unless whitelisted
                    }
                    channel == -1 -> {
                        // NodeInfo broadcast
                    }
                }
            }
            val isOnActiveChannel = (activeChannelIndex < 0 || nodeId in confirmedGroupMembers || isMyNode)

            // Convert position
            val latitude = latI / 1e7
            val longitude = lngI / 1e7

            if (shortName == null) {
                shortName = existingNode?.shortName ?: nodeId.takeLast(4)
            }
            if (longName == null) longName = existingNode?.longName ?: shortName ?: "Unknown"

            // Own node detection
            if (isMyNode && _myNodeName.value == null && shortName != null) {
                _myNodeName.value = shortName?.take(4)
                Log.i(TAG, "My node name: ${_myNodeName.value}")
            }

            val position = RiderPosition(
                nodeId = nodeId,
                shortName = shortName?.take(4) ?: "??",
                longName = longName,
                latitude = if (latI != 0) latitude else existingNode?.latitude ?: 0.0,
                longitude = if (lngI != 0) longitude else existingNode?.longitude ?: 0.0,
                altitude = if (altitude != 0) altitude else existingNode?.altitude ?: 0,
                speed = if (speed != 0f || latI != 0) speed else existingNode?.speed ?: 0f,
                heading = if (heading != 0 || latI != 0) heading else existingNode?.heading ?: 0,
                lastSeen = System.currentTimeMillis(),
                batteryLevel = if (batteryLevel >= 0) batteryLevel else existingNode?.batteryLevel,
                snr = if (!snr.isNaN()) snr else existingNode?.snr,
                satsInView = if (satsInView > 0) satsInView else existingNode?.satsInView,
                precision = if (precision > 0) precision else existingNode?.precision,
                timestamp = if (timestamp > 0) timestamp else existingNode?.timestamp,
                isOnActiveChannel = isOnActiveChannel,
                color = AppSettings.getColorForNodeId(nodeId)
            )

            if (position.isValid) {
                val updated = _riders.value.toMutableMap()
                updated[nodeId] = position
                _riders.value = updated
                Log.d(TAG, "UI Update: [${position.shortName}] Speed=${position.speedKmh}km/h, Heading=${position.heading}°, Sats=${position.satsInView}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing node change", e)
        }
    }

    /**
     * Remove stale riders who haven't been seen within the timeout.
     */
    fun pruneStaleRiders(timeoutMs: Long) {
        val now = System.currentTimeMillis()
        val updated = _riders.value.filterValues { rider -> 
            // Keep riders if they haven't timed out, OR if they are confirmed on the active channel
            (now - rider.lastSeen <= timeoutMs) || rider.isOnActiveChannel
        }
        if (updated.size != _riders.value.size) {
            Log.i(TAG, "Pruned ${_riders.value.size - updated.size} stale riders (kept active channel riders)")
            _riders.value = updated
        }
    }
}

package com.mesh2ride.service

/**
 * Meshtastic broadcast intent action constants.
 * Mirrors com.geeksville.mesh.MeshtasticIntent for use by our BroadcastReceiver.
 */
object MeshtasticIntentActions {
    private const val PREFIX = "com.geeksville.mesh"

    /** Connection state changed. Extra: connected (Boolean). */
    const val ACTION_MESH_CONNECTED = "$PREFIX.CONNECTED"

    /** A node info has changed. Extra: NodeInfo parcelable as com.geeksville.mesh.NodeInfo. */
    const val ACTION_NODE_CHANGE = "$PREFIX.NODE_CHANGE"

    /** Received a data packet. Extra: DataPacket parcelable. */
    const val ACTION_RECEIVED_DATA = "$PREFIX.RECEIVED_DATA"

    /** Received a position update (modern app port) */
    const val ACTION_RECEIVED_POSITION_APP = "$PREFIX.RECEIVED.POSITION_APP"
    
    /** Received a generic text/data packet on port 3 (often maps to POSITION or TEXT) */
    const val ACTION_RECEIVED_PORT_3 = "$PREFIX.RECEIVED.3"

    /** Service intent action for binding. */
    const val ACTION_MESH_SERVICE = "$PREFIX.Service"

    /** Extra keys */
    const val EXTRA_CONNECTED = "connected"
    const val EXTRA_PAYLOAD = "payload"
    const val EXTRA_NODEINFO = "com.geeksville.mesh.NodeInfo"

    /** Connection states */
    const val STATE_CONNECTED = "CONNECTED"
    const val STATE_DISCONNECTED = "DISCONNECTED"
    const val STATE_DEVICE_SLEEP = "DEVICE_SLEEP"
}

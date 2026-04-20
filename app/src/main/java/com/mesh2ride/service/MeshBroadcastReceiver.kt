package com.mesh2ride.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MeshBroadcastReceiver : BroadcastReceiver() {
    
    @Inject
    lateinit var meshtasticClient: MeshtasticServiceClient

    override fun onReceive(context: Context, intent: Intent) {
        Log.d("Mesh2Ride:Receiver", "Received explicit broadcast: ${intent.action}")
        meshtasticClient.onReceiveBroadcast(intent)
    }
}

package com.sd.demo.network

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.sd.lib.network.FNetwork
import com.sd.lib.network.NetworkState
import com.sd.lib.network.debounceNoneNetwork
import kotlinx.coroutines.launch

/**
 * 监听当前网络状态
 */
class SampleNetwork : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      lifecycleScope.launch {
        FNetwork.networkFlow
          .debounceNoneNetwork()
          .collect { networkState -> networkState.log() }
      }
    }
  }
}

private fun NetworkState.log() {
  val transports = buildList {
    if (hasTransportWifi) add("Wifi")
    if (hasTransportCellular) add("Cellular")
    if (hasTransportEthernet) add("Ethernet")
    if (hasTransportVpn) add("Vpn")
  }
  val type = when {
    transports.isNotEmpty() -> transports.joinToString("+")
    isConnected -> "Other"
    else -> "None"
  }
  logMsg { "$type $this" }
}
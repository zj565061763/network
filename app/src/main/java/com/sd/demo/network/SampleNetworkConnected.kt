package com.sd.demo.network

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.sd.lib.network.FNetwork
import kotlinx.coroutines.launch

/** 监听网络是否已连接 */
class SampleNetworkConnected : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    lifecycleScope.launch {
      FNetwork.isConnectedFlow().collect { isConnected ->
        logMsg { "isConnected:$isConnected" }
      }
    }
  }
}

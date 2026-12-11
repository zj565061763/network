package com.sd.lib.network

import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.first

/** 如果当前网络未连接，则挂起直到网络连接 */
suspend fun awaitNetworkConnected() {
  FNetwork.isConnectedFlow(0).first { it }
}

/** 如果当前网络不满足 [condition]，则挂起直到满足 [condition]，要求 Android 8.0（API 26）及以上 */
@RequiresApi(Build.VERSION_CODES.O)
suspend fun awaitNetwork(condition: (NetworkState) -> Boolean) {
  FNetwork.networkFlow(0).first { condition(it) }
}
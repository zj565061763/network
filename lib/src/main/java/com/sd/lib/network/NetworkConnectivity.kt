package com.sd.lib.network

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** 监听系统默认网络状态，无订阅者超时后自动注销系统回调 */
internal fun defaultNetworkFlow(
  manager: ConnectivityManager,
  scope: CoroutineScope,
): Flow<NetworkState> {
  return callbackFlow {
    val lock = Any()
    var hasCallbackValue = false

    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        val state = newNetworkState(network, networkCapabilities)
        synchronized(lock) {
          hasCallbackValue = true
          trySend(state)
        }
      }

      override fun onLost(network: Network) {
        synchronized(lock) {
          hasCallbackValue = true
          trySend(NetworkStateNone)
        }
      }
    }

    registerCallbackWithRetry(
      register = { manager.registerDefaultNetworkCallback(callback) },
    ) { registered ->
      val state = manager.currentNetworkState() ?: NetworkStateNone
      synchronized(lock) {
        if (!registered || !hasCallbackValue) {
          trySend(state)
        }
      }
    }

    awaitClose {
      unregisterCallbackSafely(manager, callback)
    }
  }.shareNetworkState(scope)
}

/** 监听所有具备上网能力的网络状态，无订阅者超时后自动注销系统回调 */
internal fun allNetworksFlow(
  manager: ConnectivityManager,
  scope: CoroutineScope,
): Flow<List<NetworkState>> {
  return callbackFlow {
    val lock = Any()
    var hasCallbackValue = false
    val networks = mutableMapOf<Network, NetworkState>()

    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        val state = newNetworkState(network, networkCapabilities)
        synchronized(lock) {
          hasCallbackValue = true
          networks[network] = state
          trySend(networks.values.toList())
        }
      }

      override fun onLost(network: Network) {
        synchronized(lock) {
          hasCallbackValue = true
          networks.remove(network)
          trySend(networks.values.toList())
        }
      }
    }

    val request = NetworkRequest.Builder()
      .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      .build()

    registerCallbackWithRetry(
      register = { manager.registerNetworkCallback(request, callback) },
    ) { registered ->
      val state = manager.currentNetworkState()
      val list = if (state?.isConnected == true) listOf(state) else emptyList()
      synchronized(lock) {
        if (!registered || !hasCallbackValue) {
          trySend(list)
        }
      }
    }

    awaitClose {
      unregisterCallbackSafely(manager, callback)
    }
  }.shareNetworkState(scope)
}

/** 获取当前默认网络快照，系统服务异常时降级返回 null */
internal fun ConnectivityManager.currentNetworkState(): NetworkState? {
  return try {
    val network = activeNetwork ?: return null
    val capabilities = getNetworkCapabilities(network) ?: return null
    newNetworkState(network, capabilities)
  } catch (e: RuntimeException) {
    e.printStackTrace()
    null
  }
}

/** 将系统网络与能力快照转换为 [NetworkState] */
private fun newNetworkState(
  network: Network,
  networkCapabilities: NetworkCapabilities,
): NetworkState {
  return NetworkStateModel(
    netId = network.toString(),
    transportWifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
    transportCellular = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
    transportEthernet = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET),
    netCapabilityInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
  )
}

/** 按需共享网络状态流，无订阅 5 秒后停止上游监听并清空缓存 */
private fun <T> Flow<T>.shareNetworkState(scope: CoroutineScope): Flow<T> {
  return conflate()
    .distinctUntilChanged()
    .shareIn(
      scope = scope,
      started = SharingStarted.WhileSubscribed(
        stopTimeout = 5.seconds,
        replayExpiration = Duration.ZERO,
      ),
      replay = 1,
    )
}

/** 注册系统网络回调，失败时回填当前快照并每隔 1 秒重试直至成功 */
private suspend fun registerCallbackWithRetry(
  register: () -> Unit,
  onResult: (registered: Boolean) -> Unit,
) {
  while (true) {
    val registered = try {
      register()
      true
    } catch (e: RuntimeException) {
      e.printStackTrace()
      false
    }
    onResult(registered)
    if (registered) {
      break
    }
    delay(1.seconds)
  }
}

private fun unregisterCallbackSafely(
  manager: ConnectivityManager,
  callback: ConnectivityManager.NetworkCallback,
) {
  try {
    manager.unregisterNetworkCallback(callback)
  } catch (_: RuntimeException) {
  }
}

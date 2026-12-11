package com.sd.lib.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 网络状态获取与监听 */
@SuppressLint("StaticFieldLeak")
object FNetwork {

  /** 所有网络状态，要求 Android 8.0（API 26）及以上 */
  @get:RequiresApi(Build.VERSION_CODES.O)
  val networksFlow: Flow<List<NetworkState>> by lazy {
    allNetworksFlow(_connectivityManager)
  }

  @Volatile
  private var _context: Context? = null

  private val _connectivityManager by lazy {
    val context = _context ?: error("You should call FNetwork.init() before this.")
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  }

  private val _networkFlow: Flow<NetworkState> by lazy {
    defaultNetworkFlow(_connectivityManager)
  }

  private val _isConnectedFlow: Flow<Boolean> by lazy {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      _networkFlow.map { it.isConnected }.distinctUntilChanged()
    } else {
      legacyConnectedFlow(_connectivityManager)
    }
  }

  /** 默认在主进程自动初始化，如果要在其他进程使用，需要在其他进程手动初始化 */
  @JvmStatic
  fun init(context: Context) {
    context.applicationContext?.also { appContext ->
      _context = appContext
    }
  }

  /** 当前网络状态 */
  @JvmStatic
  fun currentNetworkState(): NetworkState {
    return _connectivityManager.currentNetworkState() ?: NetworkStateNone
  }

  /** 网络是否已连接（仅表示存在网络连接，不校验外网连通性），未连接时默认防抖延迟 [timeoutMillis] 毫秒，传 0 则不防抖 */
  fun isConnectedFlow(timeoutMillis: Long = 500): Flow<Boolean> {
    return if (timeoutMillis > 0L) {
      @OptIn(FlowPreview::class)
      _isConnectedFlow.debounce { if (!it) timeoutMillis else 0 }.distinctUntilChanged()
    } else {
      _isConnectedFlow
    }
  }

  /** 当前网络状态，无网络时默认防抖延迟 [timeoutMillis] 毫秒，传 0 则不防抖，要求 Android 8.0（API 26）及以上 */
  @RequiresApi(Build.VERSION_CODES.O)
  fun networkFlow(timeoutMillis: Long = 500): Flow<NetworkState> {
    return if (timeoutMillis > 0L) {
      @OptIn(FlowPreview::class)
      _networkFlow.debounce { if (!it.isConnected) timeoutMillis else 0 }.distinctUntilChanged()
    } else {
      _networkFlow
    }
  }
}

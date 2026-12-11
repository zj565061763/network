package com.sd.lib.network

import android.net.NetworkCapabilities

/** 网络状态 */
data class NetworkState(
  /** 网络Id，无网络时为空字符串 */
  val id: String,

  /** 网络能力快照，无网络时为 null */
  val capabilities: NetworkCapabilities?,
) {
  /** 是否具备 Wi-Fi 传输类型，对应 [NetworkCapabilities.TRANSPORT_WIFI] */
  val transportWifi: Boolean get() = hasTransport(NetworkCapabilities.TRANSPORT_WIFI)

  /** 是否具备蜂窝移动网络传输类型，对应 [NetworkCapabilities.TRANSPORT_CELLULAR] */
  val transportCellular: Boolean get() = hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)

  /** 是否具备有线以太网传输类型，对应 [NetworkCapabilities.TRANSPORT_ETHERNET] */
  val transportEthernet: Boolean get() = hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)

  /** 是否具备 VPN 传输类型，对应 [NetworkCapabilities.TRANSPORT_VPN] */
  val transportVpn: Boolean get() = hasTransport(NetworkCapabilities.TRANSPORT_VPN)

  /** 是否具备访问互联网能力，对应 [NetworkCapabilities.NET_CAPABILITY_INTERNET] */
  val capabilityInternet: Boolean get() = hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

  /** 是否具备指定传输类型，对应 [NetworkCapabilities.hasTransport] */
  fun hasTransport(transportType: Int): Boolean {
    return capabilities?.hasTransport(transportType) == true
  }

  /** 是否具备指定网络能力，对应 [NetworkCapabilities.hasCapability] */
  fun hasCapability(capability: Int): Boolean {
    return capabilities?.hasCapability(capability) == true
  }
}

internal val NetworkStateNone = NetworkState(
  id = "",
  capabilities = null,
)

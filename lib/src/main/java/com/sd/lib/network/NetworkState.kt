package com.sd.lib.network

import android.net.NetworkCapabilities

/** 网络状态 */
data class NetworkState(
  /** 网络Id，无网络时为空字符串 */
  val id: String,

  /** 是否具备 Wi-Fi 传输类型，对应 [NetworkCapabilities.TRANSPORT_WIFI] */
  val hasTransportWifi: Boolean,

  /** 是否具备蜂窝移动网络传输类型，对应 [NetworkCapabilities.TRANSPORT_CELLULAR] */
  val hasTransportCellular: Boolean,

  /** 是否具备有线以太网传输类型，对应 [NetworkCapabilities.TRANSPORT_ETHERNET] */
  val hasTransportEthernet: Boolean,

  /** 是否具备 VPN 传输类型，对应 [NetworkCapabilities.TRANSPORT_VPN] */
  val hasTransportVpn: Boolean,
)

internal val NetworkStateNone = NetworkState(
  id = "",
  hasTransportWifi = false,
  hasTransportCellular = false,
  hasTransportEthernet = false,
  hasTransportVpn = false,
)

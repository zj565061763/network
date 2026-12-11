[![Maven Central](https://img.shields.io/maven-central/v/io.github.zj565061763.android/network)](https://central.sonatype.com/search?q=g:io.github.zj565061763.android+network)
[![JitPack](https://jitpack.io/v/zj565061763/network.svg)](https://jitpack.io/#zj565061763/network)

# Gradle

```kotlin
// Maven Central
implementation("io.github.zj565061763.android:network:$version")

// JitPack
implementation("com.github.zj565061763:network:$version")
```

# 关于

这是一个获取和监听网络状态的库。

# 常用方法

默认在主进程自动初始化，如果要在其他进程使用，需要在其他进程手动初始化。

```kotlin
// 非主进程，手动初始化
FNetwork.init(context)
```

```kotlin
// 获取当前网络状态
val networkState: NetworkState = FNetwork.currentNetworkState()
```

```kotlin
data class NetworkState(
  /** 网络Id */
  val id: String,

  /** 是否具备 Wi-Fi 传输类型，对应 [NetworkCapabilities.TRANSPORT_WIFI] */
  val hasTransportWifi: Boolean,

  /** 是否具备蜂窝移动网络传输类型，对应 [NetworkCapabilities.TRANSPORT_CELLULAR] */
  val hasTransportCellular: Boolean,

  /** 是否具备有线以太网传输类型，对应 [NetworkCapabilities.TRANSPORT_ETHERNET] */
  val hasTransportEthernet: Boolean,

  /** 是否具备 VPN 传输类型，对应 [NetworkCapabilities.TRANSPORT_VPN] */
  val hasTransportVpn: Boolean,
) {
  /** 网络是否已连接（仅表示存在网络连接，不校验外网连通性） */
  val isConnected: Boolean get() = id.isNotEmpty()
}
```

# 监听网络是否已连接

```kotlin
lifecycleScope.launch {
  // 无防抖可使用 FNetwork.isConnectedFlow
  FNetwork.isConnectedDebouncedFlow().collect { isConnected ->
    // 监听网络是否已连接
  }
}
```

# 监听当前网络状态

- 要求 Android 8.0（API 26）及以上（仅监听是否已连接可使用支持 API 24+ 的 `FNetwork.isConnectedFlow` 或 `FNetwork.isConnectedDebouncedFlow()`）。

```kotlin
lifecycleScope.launch {
  FNetwork.networkFlow
    // 如果无网络则debounce
    .debounceNoneNetwork()
    .collect { networkState ->
      // 监听当前网络状态
    }
}
```

# 监听所有网络状态

- 要求 Android 8.0（API 26）及以上。

```kotlin
lifecycleScope.launch {
  FNetwork.networksFlow.collect { list: List<NetworkState> ->
    // 监听所有网络状态
  }
}
```

# 协程挂起

```kotlin
/** 如果当前网络未连接，则挂起直到网络连接 */
suspend fun awaitNetworkConnected()

/** 如果当前网络不满足 [condition]，则挂起直到满足 [condition]，要求 Android 8.0（API 26）及以上 */
suspend fun awaitNetwork(condition: (NetworkState) -> Boolean)
```
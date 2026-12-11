# Changelog

## 3.0.0

### ⚠️ Breaking Changes

- **`NetworkState` 由接口改为 `data class` 并持有 `NetworkCapabilities`**：移除 `isWifi`、`isCellular`、`isEthernet`、`isConnected` 属性，改为提供 `capabilities: NetworkCapabilities?`（无网络时为 `null`）、`transportWifi`、`transportCellular`、`transportEthernet`、`transportVpn`、`capabilityInternet` 属性以及 `hasTransport(Int)`、`hasCapability(Int)` 方法。
- **`FNetwork.isConnectedFlow` 由属性改为带防抖参数的函数，且仅表示存在系统网络连接**：签名改为 `fun isConnectedFlow(timeoutMillis: Long = 500): Flow<Boolean>`（不校验外网连通性），未连接状态默认防抖延迟 `500` 毫秒，传 `0` 则不防抖。
- **移除 `Flow<NetworkState>.debounceNoneNetwork` 扩展函数**：需要断连防抖的连接状态监听请改用 `FNetwork.isConnectedFlow(timeoutMillis)`。
- **`FNetwork.networkFlow`、`FNetwork.networksFlow` 与 `awaitNetwork` 要求 Android 8.0（API 26）及以上**：API 24–25 设备请使用 `FNetwork.isConnectedFlow()`、`awaitNetworkConnected()` 或 `FNetwork.currentNetworkState()`。
- **`FNetwork.networksFlow` 不再过滤 VPN 与无互联网能力的网络**：现包含 VPN 与局域网等所有已连接网络，如需筛选具备互联网能力的网络请结合 `NetworkState.capabilityInternet` 判断。

### ✨ Improvements

- **按需注册与自动注销系统网络回调**：状态流仅在有订阅时注册系统网络回调，停止订阅后自动注销，避免长期占用进程的网络回调配额。
- **支持通过 JitPack 引入**：使用 `com.github.zj565061763:network` 坐标，版本号填写 Git 标签。

### 🐛 Bug Fixes

- **修复 `FNetwork.currentNetworkState()` 在系统服务异常时未捕获 `RuntimeException`**：权限缺失或系统服务异常时降级返回无网络状态（`id` 为空字符串，`capabilities` 为 `null`）。
- **修复 `kotlin_module` 文件名冲突**：此前 AAR 中的 `META-INF/lib_release.kotlin_module` 可能与其他库重名，现改为 `META-INF/com.sd.lib.network_release.kotlin_module`。
- **修正 POM 中的许可证**：此前发布的 POM 声明为 Apache 2.0，与仓库的 `LICENSE` 不一致，现改为 MIT。
- **修复 Maven POM 的源码检出地址**：将源码检出地址由 `git://` 改为 `https://`，使 Maven SCM 工具可通过 HTTPS 从 GitHub 检出源码。

### Migration

```kotlin
// 2.0.0
val state = FNetwork.currentNetworkState()
val isWifi = state.isWifi
val isConnected = state.isConnected

FNetwork.isConnectedFlow.collect { connected -> /* ... */ }

FNetwork.networkFlow
  .debounceNoneNetwork(500)
  .collect { networkState -> /* ... */ }

// 3.0.0
val state = FNetwork.currentNetworkState()
val isWifi = state.transportWifi
val hasInternet = state.capabilityInternet

// 默认未连接防抖 500ms，传 0 则不防抖（支持 API 24+）
FNetwork.isConnectedFlow().collect { connected -> /* ... */ }

// 监听网络状态（要求 API 26+）
FNetwork.networkFlow.collect { networkState -> /* ... */ }
```

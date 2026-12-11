# AGENTS.md

## 项目概览

- `network` 是基于 `ConnectivityManager` 与 Kotlin Flow 的 Android 网络状态获取与监听库，Maven 坐标为 `io.github.zj565061763.android:network`（JitPack 坐标为 `com.github.zj565061763:network`）。
- 仓库包含核心库 `:lib`（`com.sd.lib.network`）与示例应用 `:app`（`com.sd.demo.network`）两个模块。
- 编译环境为 `compileSdk = 35`、`minSdk = 24`、JVM Target `1.8`、Kotlin `1.9.25`。

| 模块 / 配置 | 关键路径 | 职责 |
|---|---|---|
| `:lib` | `lib/src/main/java/com/sd/lib/network/` | 网络状态查询、Flow 监听与协程挂起等待实现 |
| `:lib` 清单 | `lib/src/main/AndroidManifest.xml` | 声明 `ACCESS_NETWORK_STATE` 权限与 `androidx.startup` 自动初始化 |
| `:lib` 发布配置 | `lib/build.gradle.kts`、`lib/gradle.properties`、`jitpack.yml` | 单变体 `release` 发布配置、Maven Central 元数据与 JitPack 构建配置 |
| `:app` | `app/src/main/java/com/sd/demo/network/` | Jetpack Compose 示例应用 |
| 版本目录 | `gradle/libs.versions.toml` | 统一管理插件与依赖版本 |

## 常用命令

| 命令 | 用途 |
|---|---|
| `./gradlew :lib:assembleRelease` | 构建 `:lib` 的 Release AAR |
| `./gradlew :app:assembleDebug` | 构建 `:app` 的 Debug APK |
| `./gradlew lint` | 执行 Android Lint 检查 |
| `./gradlew check` | 执行全量检查与单元测试 |
| `./gradlew :lib:publishToMavenLocal -PRELEASE_SIGNING_ENABLED=false` | 无签名发布 `:lib` 到本地 Maven 仓库 |

## 源码结构

| 文件 | 公开符号 | 内部职责 |
|---|---|---|
| `lib/src/main/java/com/sd/lib/network/FNetwork.kt` | `FNetwork` | 保存 `applicationContext`，懒加载 `ConnectivityManager` 与共享状态流，暴露同步查询与带默认防抖的状态流 |
| `lib/src/main/java/com/sd/lib/network/NetworkState.kt` | `NetworkState` | 定义网络状态数据类 `NetworkState` 与内部无网络常量 `NetworkStateNone` |
| `lib/src/main/java/com/sd/lib/network/NetworkConnectivity.kt` | 无 | 基于 `callbackFlow` 与 `shareIn` 构建默认网络流 `defaultNetworkFlow`、多网络流 `allNetworksFlow`、API 24–25 连接状态流 `legacyConnectedFlow` 及快照查询 `currentNetworkState` |
| `lib/src/main/java/com/sd/lib/network/AwaitNetwork.kt` | `awaitNetworkConnected`、`awaitNetwork` | 基于 `Flow.first` 挂起等待网络连接或满足指定条件 |
| `lib/src/main/java/com/sd/lib/network/LibInitializer.kt` | 无 | 实现 `androidx.startup.Initializer`，在主进程启动时自动调用 `FNetwork.init` |

## 核心实现与约束

- `:lib` 运行时仅依赖 `androidx.startup`，对 `androidx.annotation` 与 `kotlinx-coroutines-android` 使用 `compileOnly` 以避免传递额外依赖版本，修改 `:lib` 时不得改为 `implementation` 或 `api`，也不引入额外运行时依赖。
- 对外仅暴露 `FNetwork`、`NetworkState`、`awaitNetworkConnected`、`awaitNetwork`（仅面向 API 26+ 的 `networkFlow`、`networksFlow` 与 `awaitNetwork` 标注 `@RequiresApi(Build.VERSION_CODES.O)`），内部实现函数与辅助属性保持 `internal` 或 `private`，修改公开 API 时保持现有签名、`@JvmStatic` 注解与默认参数的兼容性。
- `LibInitializer` 通过 `InitializationProvider` 默认仅在主进程自动初始化，非主进程使用前必须手动调用 `FNetwork.init(context)`。
- `FNetwork.init(context)` 仅在 `context.applicationContext` 非空时更新 `@Volatile` 的 `_context`，未初始化即访问网络接口会直接抛出 `IllegalStateException`。
- `NetworkState.isConnected` 仅表示是否存在系统网络连接（`id.isNotEmpty()`，即非 `NetworkStateNone`），不校验是否具备外网访问能力。
- `_networkFlow`、`networksFlow` 与 API 24–25 下的 `legacyConnectedFlow` 均在 `GlobalScope` 下采用 `SharingStarted.WhileSubscribed(stopTimeout = 5.seconds, replayExpiration = Duration.ZERO)`（`replay = 1`）共享，有活跃订阅时才注册系统 `NetworkCallback`，无订阅超过 5 秒后通过 `awaitClose` 自动注销回调并清空缓存。
- `registerCallbackWithRetry` 在注册系统回调抛出 `RuntimeException`（如权限缺失或系统回调数量超限）时先回填当前网络快照再通过 `delay(1.seconds)` 循环重试，且 `ConnectivityManager.currentNetworkState()` 内部同样捕获 `RuntimeException` 降级返回 `null`。
- 各状态流在同一把局部锁内维护 `hasCallbackValue` 标志并发射数据，确保注册成功后的初始快照不会覆盖系统回调已推送的最新状态，注册失败重试期间则持续刷新快照。
- 所有 `NetworkCallback` 回调方法内均不调用 `getNetworkCapabilities` 等同步方法以避免跨进程查询竞态，`defaultNetworkFlow` 与 `allNetworksFlow` 仅通过 `onCapabilitiesChanged` 与 `onLost` 更新状态，因此 `networkFlow`、`networksFlow` 与 `awaitNetwork` 仅面向 Android 8.0（API 26+），在 API 24–25 上不做 `onAvailable` 兼容兜底。
- `defaultNetworkFlow` 使用 `registerDefaultNetworkCallback` 跟踪系统默认网络，收到 `onCapabilitiesChanged` 时更新状态，收到 `onLost` 时置为 `NetworkStateNone`。
- `allNetworksFlow` 使用 `NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()` 注册回调（包含 VPN 网络）并以 `MutableMap<Network, NetworkState>` 维护所有已连接网络，注册成功且回调尚未到达时先发射 `emptyList()` 以保持单一数据源（避免多网络或 VPN 下列表跳变），仅在注册失败重试期间回填 `currentNetworkState()` 快照。
- `FNetwork.isConnectedFlow`（及 `awaitNetworkConnected()`）兼容至 `minSdk = 24`：API 26+ 直接由 `_networkFlow.map { it.isConnected }.distinctUntilChanged()` 派生以复用默认网络回调，API 24–25 则使用 `legacyConnectedFlow` 通过 `registerDefaultNetworkCallback` 监听默认网络的 `onAvailable` 与 `onLost`。
- `FNetwork.isConnectedFlow` 与 `FNetwork.networkFlow` 仅对无网络状态（`!it` 或 `!it.isConnected`）延迟 `timeoutMillis`（默认 `500` 毫秒，`timeoutMillis <= 0` 时直接返回原流）、对已连接状态延迟 `0` 毫秒并接 `distinctUntilChanged()`，用于过滤网络切换瞬间的短暂断连抖动；`awaitNetworkConnected` 与 `awaitNetwork` 内部传入 `timeoutMillis = 0` 直接订阅未防抖流。
- `NetworkState` 为 `data class`（包含 `network.toString()` 生成的 `id` 与四种传输类型标志），`distinctUntilChanged()` 与 `NetworkStateNone` 判等均依赖其结构相等性，增删构造属性时需同步评估对去重、防抖及 `copy` / `componentN` 二进制兼容性的影响。

## 验证与发布

- Kotlin 源码与 Gradle 脚本统一使用 2 空格缩进。
- `:lib` 直接依赖系统 `ConnectivityManager`，当前无独立 JVM 单元测试，修改监听、防抖或挂起逻辑后需结合 `:app` 示例在模拟器或设备上验证网络切换行为。

| 示例页面 | 验证场景 |
|---|---|
| `SampleNetworkConnected` | 订阅 `FNetwork.isConnectedFlow()` 并输出网络连接状态日志 |
| `SampleNetwork` | 订阅 `FNetwork.networkFlow()` 并输出默认网络变化日志 |
| `SampleNetworks` | 使用 `collectAsStateWithLifecycle` 实时展示 `FNetwork.networksFlow` 中的所有网络列表 |
| `SampleWaitNetwork` | 循环调用 `awaitNetworkConnected()` 验证断网挂起与联网恢复继续执行 |

- 发布元数据定义在 `lib/gradle.properties`（`GROUP`、`POM_ARTIFACT_ID`、`VERSION_NAME`），`kotlinOptions.moduleName` 固定为 `com.sd.lib.network` 以避免 `.kotlin_module` 冲突，通过 `com.vanniktech.maven.publish` 发布单变体 `release` 及源码、Javadoc JAR。

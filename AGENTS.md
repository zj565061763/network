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
| `lib/src/main/java/com/sd/lib/network/FNetwork.kt` | `FNetwork`、`debounceNoneNetwork` | 保存 `applicationContext`，懒加载 `ConnectivityManager` 与网络连接监听器，暴露同步查询与状态流 |
| `lib/src/main/java/com/sd/lib/network/NetworkState.kt` | `NetworkState` | 定义网络状态接口、内部数据类 `NetworkStateModel` 与无网络常量 `NetworkStateNone` |
| `lib/src/main/java/com/sd/lib/network/NetworkConnectivity.kt` | 无 | 实现回调注册重试基类 `BaseNetworkConnectivity`、默认网络监听 `NetworkConnectivity` 与多网络监听 `NetworksConnectivity` |
| `lib/src/main/java/com/sd/lib/network/AwaitNetwork.kt` | `awaitNetworkConnected`、`awaitNetwork` | 基于 `Flow.first` 挂起等待网络连接或满足指定条件 |
| `lib/src/main/java/com/sd/lib/network/LibInitializer.kt` | 无 | 实现 `androidx.startup.Initializer`，在主进程启动时自动调用 `FNetwork.init` |

## 核心实现与约束

- `:lib` 运行时仅依赖 `androidx.startup`，对 `kotlinx-coroutines-android` 使用 `compileOnly` 以避免传递协程版本，修改 `:lib` 时不得改为 `implementation` 或 `api`，也不引入额外运行时依赖。
- 对外仅暴露 `FNetwork`、`NetworkState`、`debounceNoneNetwork`、`awaitNetworkConnected`、`awaitNetwork`，内部实现类与辅助属性保持 `internal` 或 `private`，修改公开 API 时保持现有签名、`@JvmStatic` 注解与默认参数的兼容性。
- `LibInitializer` 通过 `InitializationProvider` 默认仅在主进程自动初始化，非主进程使用前必须手动调用 `FNetwork.init(context)`。
- `FNetwork.init(context)` 仅在 `context.applicationContext` 非空时更新 `@Volatile` 的 `_context`，未初始化即访问网络接口会直接抛出 `IllegalStateException`。
- `_networkConnectivity` 与 `_networksConnectivity` 均采用 `by lazy` 延迟创建，未访问对应 Flow 时不会向系统注册 `NetworkCallback`。
- `BaseNetworkConnectivity` 在构造后通过 `GlobalScope.launch` 异步注册系统回调，捕获 `RuntimeException`（如权限缺失或系统回调数量超限）时先回填当前网络快照再延迟 `1_000` 毫秒循环重试直至注册成功。
- `NetworkConnectivity` 与 `NetworksConnectivity` 底层以初值为 `null` 的 `MutableStateFlow` 配合 `filterNotNull()` 暴露数据，注册成功时使用 `compareAndSet(null, ...)` 写入主动查询的初始状态以免覆盖系统回调已推送的最新值，注册失败重试期间则直接赋值刷新快照。
- `NetworkConnectivity` 使用 `registerDefaultNetworkCallback`（要求 `minSdk >= 24`）跟踪系统默认网络，收到 `onCapabilitiesChanged` 时更新状态，收到 `onLost` 时置为 `NetworkStateNone`。
- `NetworksConnectivity` 使用带 `NET_CAPABILITY_INTERNET` 的 `NetworkRequest` 注册回调并以 `MutableMap<Network, NetworkState>` 维护所有活跃网络，回调在系统 `ConnectivityThread` 串行执行，修改 `_networks` 读写逻辑时需保证线程安全。
- `FNetwork.isConnectedFlow` 由 `networksFlow.map { it.isNotEmpty() }.distinctUntilChanged()` 派生，`awaitNetworkConnected()` 等待该流发射 `true`，而 `awaitNetwork(condition)` 订阅默认网络流 `FNetwork.networkFlow`。
- `debounceNoneNetwork` 仅对等于 `NetworkStateNone` 的状态延迟 `timeoutMillis`（默认 `500` 毫秒）、对其余状态延迟 `0` 毫秒并接 `distinctUntilChanged()`，用于过滤网络切换瞬间的短暂断连抖动。
- `NetworkStateModel` 为 `data class`（包含 `network.toString()` 生成的 `netId`、三种传输类型标志与 `NET_CAPABILITY_INTERNET` 标志），`distinctUntilChanged()` 与 `NetworkStateNone` 判等均依赖其结构相等性，增删字段时需同步评估对去重和防抖的影响。

## 验证与发布

- Kotlin 源码与 Gradle 脚本统一使用 2 空格缩进。
- `:lib` 直接依赖系统 `ConnectivityManager`，当前无独立 JVM 单元测试，修改监听、防抖或挂起逻辑后需结合 `:app` 示例在模拟器或设备上验证网络切换行为。

| 示例页面 | 验证场景 |
|---|---|
| `SampleNetwork` | 订阅 `FNetwork.networkFlow.debounceNoneNetwork()` 并输出默认网络变化日志 |
| `SampleNetworks` | 使用 `collectAsStateWithLifecycle` 实时展示 `FNetwork.networksFlow` 中的所有网络列表 |
| `SampleWaitNetwork` | 循环调用 `awaitNetworkConnected()` 验证断网挂起与联网恢复继续执行 |

- 发布元数据定义在 `lib/gradle.properties`（`GROUP`、`POM_ARTIFACT_ID`、`VERSION_NAME`），`kotlinOptions.moduleName` 固定为 `com.sd.lib.network` 以避免 `.kotlin_module` 冲突，通过 `com.vanniktech.maven.publish` 发布单变体 `release` 及源码、Javadoc JAR。

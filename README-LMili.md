# Pl3xMap — LMili 适配版

上游：[granny/Pl3xMap](https://github.com/granny/Pl3xMap)（MIT，见 `LICENSE`，
原作者 William Blake Galbreath / granny 等），基于 commit
`5fb5e8d33910d06493de96175eaaea1368d64581`（2026-12-14）移植。
本仓体量大（core + bukkit + fabric + webmap），本次**只改 bukkit 模块的调度入口
与描述文件，不全量重构**；fabric/forge/webmap 未动。

## 原有 Folia 适配与本次改动

上游已经适配 Folia：`plugin.yml` 带 `folia-supported: true`，
`SchedulerUtil` 探测到 Folia 时用 `GlobalRegionScheduler.runAtFixedRate`
每 tick 驱动 core 的 `Scheduler.tick()`，否则用 `BukkitScheduler.runTaskTimer`。
问题只在于 LMili 是 Folia 系：原探测会把 LMili 当 Folia，任务走 Folia 全局区域
调度而不是 LMili 统一调度。

本次把该入口换成 LMili-Plugin-Template universal 模板的调度抽象，复制到
`net.pl3x.map.bukkit.lmili.scheduler`（PlatformDetector + SchedulerAdapter，
另加模板外的 `runAsyncRepeating` / `callGlobal` 以与其它移植插件保持一致）：

- 探测顺序 LMili → Folia → Paper → Bukkit（LMili 必须先于 Folia 查）；
  Folia/LMili 适配器类只在确认平台后才加载。
- `SchedulerUtil.runTaskTimer(plugin, scheduler)` 改走
  `adapter.runRepeating(scheduler::tick, 20, 1)`，语义与原实现一致
  （延迟 20 tick、周期 1 tick）：Bukkit/Paper 走 BukkitScheduler，
  Folia 走 GlobalRegionScheduler，**LMili 走统一调度**。返回 `Cancellable`，
  `Pl3xMapBukkit.onDisable` 显式取消（原实现靠服务端在禁用时自动取消）。
- bukkit 模块内再无其它 BukkitScheduler/runTask* 调用（已全量 grep 确认）。

## 描述文件

- `bukkit/src/main/resources/plugin.yml`：已有 `folia-supported: true`，
  新增 `mili-supported: true`。
- `bukkit/src/main/resources/lmili.json`（新增，jar 根目录）：id `granny.pl3xmap`、
  type `plugin`、trust `LOCAL`、mainClass `net.pl3x.map.bukkit.Pl3xMapBukkit`
  （通用插件声明 mainClass 供 LMili 检查）。`name`/`version`/`mainClass` 用与
  plugin.yml 相同的 Gradle 占位符，`processResources` 的 expand 范围已扩到该文件。
- 未加 `paper-plugin.yml`：bukkit 模块直接引用 `org.bukkit.craftbukkit.CraftWorld`
  等服务端内部类，Paper 插件的类加载隔离会使之失效；以 Bukkit 插件形式在
  Paper/Folia/LMili 上加载照旧。
- `bukkit/build.gradle.kts`：新增 `compileOnly("io.github.xucy10:lmili-api:26.3-R0.2")`
  与 `mavenCentral()`（运行时由 LMili 服务端提供）。

## 已知限制（未改，属全量重构范围）

core 是平台无关模块（fabric 共用），内部仍自建线程池，**未**迁到 LMili 统一调度：

- 渲染线程池 `Pl3xMap-Renderer`（ForkJoinPool，`core/.../Pl3xMap.java` 的
  `ThreadFactory.createService`，含 `CompletableFuture.supplyAsync` 区域扫描）；
- bStats Metrics 的 `ScheduledThreadPoolExecutor`；
- 内置 HTTP 服务（Undertow）的 IO/工作线程。

这些线程不碰 Bukkit 世界状态（渲染读的是 core 自己的世界快照/区域文件），
但严格说不符合 LMili「禁止自建线程」的代码级统一调度要求；要合规需把 core 的
ExecutorService 抽象成平台注入，属于上游级重构，本次不做，特此明示。
另外 core `Scheduler.tick()` 在 LMili 上由统一调度每 50ms 驱动一次，
与 Folia 全局区域 tick 的节奏一致，但不与任何区域 tick 对齐（原 Folia 实现亦然）。

## 验证状态

- Gradle 全量构建**未跑**：`gradle.properties` 要求 `-Xmx3G`，paperweight 还要
  下载并处理 26.3 dev bundle，本机可用内存不足 0.5G，跑不起来，未产出 jar。
- 替代验证：javac（JDK 25，`--release 21`）编译适配层全部 7 个文件 +
  改动后的 `SchedulerUtil` 通过，classpath 为 paper-api 1.21.4 +
  lmili-api 26.3-R0.2 + jspecify；core `Scheduler` 用同签名 stub 代替
  （只用到 `tick()`）。`Pl3xMapBukkit` 的改动（字段类型、onDisable 取消）
  仅做 diff 审查，未编译——它依赖 paperweight 的 NMS 类，javac 路线够不着。
- 未做任何服务端实机运行验证。

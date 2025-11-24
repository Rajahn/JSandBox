# J-Sandbox Overview

J-Sandbox 是一个 Java 动态执行沙箱，提供安全、隔离、可观测的源码/JAR 运行能力，替代传统容器方案。核心目标：**多租户隔离 + 实时日志 + 可控资源/超时 + 多入口灵活执行**。

## 架构分层（自顶向下）
- **API / 接入层**：`api.http.HttpGatewayServer` 暴露 REST + SSE；`application.GatewayService` 封装提交、查询、日志访问。
- **治理层**：`governance.capacity`（AQS 加权容量控制）；`governance.lifecycle`（状态跟踪、WatchDog 超时/取消）。
- **运行时内核**：动态编译、隔离 ClassLoader、入口调用、ThreadLocal 清理、安全校验。
- **日志管道**：任务级 stdout/err 重定向，PULL（结果聚合）与 STREAM（流式 SSE）两种模式，支持心跳/空闲超时。
- **扩展策略**：`spi.ExecutionStrategy` 及源码/JAR 策略实现，便于接入更多语言/类型。

## 关键能力
- **动态执行**：Java 源码内存编译；child-first 加载隔离；支持 `main`/静态方法/实例方法入口。JAR 执行解析 Manifest Main-Class。
- **资源与超时**：加权容量限制控制并发；WatchDog 对源码和 JAR 统一超时取消，并更新任务状态。
- **日志可观测**：PULL 捕获随结果返回；STREAM 通过 SSE 长连接推送，含 `ping` 心跳与 30s 空闲超时终止。
- **安全与清理**：黑名单扫描阻断危险调用（System.exit/Runtime.exec 等）；ThreadLocal 清理（best-effort）降低泄漏风险。

## 启动（Maven）
- 默认 HTTP：`mvn -DskipTests -Dexec.mainClass=com.jsandbox.Application exec:java`
- Vert.x：`mvn -DskipTests -Dexec.mainClass=com.jsandbox.Application -Djsandbox.server.mode=vertx exec:java`
- 关键配置（系统属性）：
  - `jsandbox.capacity.mode=local|redis`，`jsandbox.capacity.total=100`，Redis 时 `jsandbox.redis.url=redis://host:6379`
  - `jsandbox.server.mode=http|vertx`
  - 认证：`jsandbox.auth.enabled=true`, `jsandbox.auth.token=...`
  - 限流：`jsandbox.ratelimit.enabled=true`, `jsandbox.ratelimit.qps=50`
  - 日志：`jsandbox.capacity.waitMs`（容量等待超时，默认0不等待）
默认端口 8080，注册优雅停机（关闭接入层 + RuntimeKernel）。

## 接口快速表
- `POST /api/tasks`：提交任务（字段见 modules.md）。
- `GET /api/tasks/{id}`：查询状态/返回值。
- `GET /api/tasks/{id}/logs`：SSE 流式日志（包含心跳 `event: ping` 与终止 `event: end`）。

# JVM + Arthas 故障实验室

仅在本机或隔离测试环境运行，不要暴露到公网。

## 启动

需要 JDK 17、Maven 3.9+。

```bash
mvn spring-boot:run -Dspring-boot.run.jvmArguments='-Xms256m -Xmx256m -XX:+UseG1GC -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=./'
```

在另一个终端连接 Arthas（先按 Arthas 官方安装方式获取 arthas-boot.jar）：

```bash
java -jar arthas-boot.jar
```

选择本项目的 Java 进程。

## 六个实验

1. CPU 高：`curl http://localhost:8080/lab/cpu/start`；Arthas `thread -n 5`、`thread <id>`；结束 `curl http://localhost:8080/lab/cpu/stop`。
2. Young GC：反复执行 `curl 'http://localhost:8080/lab/young-gc?batches=3000'`；观察 `dashboard`、`jvm`、GC 日志。单次约分配 187 MB 临时数组，实际 GC 次数依赖运行环境。
3. Old Gen / Full GC 压力：反复执行 `curl 'http://localhost:8080/lab/old-gen?mb=8'`，观察老年代和 GC；清理 `curl http://localhost:8080/lab/cache/clear`。可能最终 OOM，请重启服务。
4. 线程池积压：`curl 'http://localhost:8080/lab/pool?count=20'`；观察 `thread`，接口响应中的 active/queued/rejected。
5. 内存泄漏：反复调用 `/lab/old-gen?mb=8`，观察 `memory`，在内存尚有余量时 `heapdump /tmp/lab.hprof`，用 MAT 分析；这与第 3 题共用故障源，但分析重点不同。
6. 慢接口：`curl http://localhost:8080/lab/slow`；Arthas `trace com.example.lab.LabApplication slowBusiness -n 5` 和 `trace com.example.lab.LabApplication queryRemote -n 5`；注意 trace 默认仅跟踪匹配方法的下一层调用。

## 注意

`heapdump` 会有暂停和磁盘占用风险；实验故意制造内存压力。`trace` 等命令有额外开销，建议限制次数。所有接口均为教学用途，无鉴权，不可部署到公共环境。

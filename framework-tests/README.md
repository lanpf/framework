# 独立消费验证

使用 JDK 17 和 Maven 3.9。本模块不在根 POM 模块列表中，不随根工程 `mvn verify` 运行；先执行 `mvn install` 安装各模块，再在工程根目录执行 `mvn -f framework-tests/pom.xml verify`。

| 入口 | 覆盖范围 |
| --- | --- |
| `framework-bom`、`framework-dependencies` | 各自管理 9 个无显式版本的单模块样例，包括[四种本地限频算法、日配额 20 万的令牌桶和间隔计数器](src/it/consumers/ratelimiter/src/main/java/Probe.java)。检查模块清单、BOM、POM、JAR 版本与运行时依赖，调用各模块公共 API。 |
| `framework-dependencies` | 额外验证 Guava 一致性哈希、MapStruct 生成的 Spring 组件、锁和消息方法校验。 |

本模块的 `target/it/consumers/build.log` 记录两个入口的构建过程，`target/failsafe-reports/` 记录各项运行结果。样例见 [src/it/consumers](src/it/consumers/)，隔离机制见[技术设计](../docs/TECH.md#独立消费验证)。

# Basic system generated project

这是 `basic_system` 模板生成结果的最小骨架。

## 结构

- `sys-domain` 领域模型和领域契约
- `sys-application` 业务服务和外部能力接口
- `sys-api` API 契约
- `sys-api-impl` API 适配和 DTO 转换
- `sys-infra` 仓储与外部集成实现
- `sys-server` 启动入口和组合根
- `frontend` 前端入口占位

## 构建

```bash
mvn test
npm --prefix frontend run build
```

本版只锁定 Java 21、Maven 多模块结构和领域边界，没有引入 Spring Boot 或具体前端框架。

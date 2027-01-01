# wms

基于 `basic_system` 生成的仓储管理系统业务脚手架。

## 定位

这个模板保留 `basic_system` 的基础工程模块，并增加仓储管理的最小业务闭环。公司生成系统后，可以在独立仓库中继续加入仓储策略、外部系统集成和业务规则。

## 版本

- 模板版本：`0.1.0`
- 兼容脚手架版本：`0.1.0`

## 当前状态

当前版本已经包含 Java 21 + Maven 多模块后端骨架、无依赖的前端入口、WMS 领域对象和一个系统清单示例。清单校验器可以检查模板、模块和能力依赖。具体 Web 框架、数据库实现和升级命令将在后续迭代中补齐。

模板目录中的 `system.manifest.example.json` 展示了生成系统需要声明的模板、模块和能力。能力必须先登记在仓库根目录的能力目录中，并处于 `available` 状态，才能被系统清单引用。

## 模块边界

| 后端模块 | 职责 | 允许直接依赖的系统模块 |
| --- | --- | --- |
| `sys-domain` | 领域模型和领域契约 | 无 |
| `sys-application` | 应用服务接口、实现和外部能力接口 | `sys-domain` |
| `sys-api` | API 契约 | 无 |
| `sys-api-impl` | API 适配和 DTO 转换 | `sys-api`、`sys-application` |
| `sys-infra` | 仓储与外部集成实现 | `sys-domain`、`sys-application` |
| `sys-server` | 启动入口和组合根 | 按装配需要引用其他系统模块 |

`frontend` 提供独立的前端入口。

## 业务范围

WMS 首版只覆盖库存核心闭环：

- 仓库和库位
- 入库确认并增加库存
- 库存余额查询
- 出库创建并预占库存
- 出库确认并扣减已预占库存

首版暂不包含批次、序列号、效期、波次拣货、库内策略、报表和 ERP/OMS 集成。

主要领域对象位于 `sys-domain`：

- `Warehouse` 和 `Location`
- `InboundReceipt` 和 `InboundLine`
- `Inventory`
- `OutboundOrder` 和 `OutboundLine`

## 构建

在本模板根目录运行以下命令。

```bash
mvn test
npm --prefix frontend run build
```

`mvn test` 会依次执行两类架构检查。

- Maven Enforcer 在 `validate` 阶段按上表检查同一 `groupId` 下的 `sys-*` 直接依赖。子模块通过 `allowed.system.dependencies` 声明允许的依赖。领域模块还禁止直接或间接引入 Spring 和 MyBatis。
- [ArchUnit 架构测试](sys-server/src/test/java/com/company/wms/ArchitectureTest.java) 在 `sys-server` 中按包检查六个模块之间的生产代码依赖。API 适配层可以使用经应用层传递可见的领域类型，但不能引用 `domain.repository` 或 `application.service..impl` 下的类。实现 `DomainRepository` 的类应放在 `infra` 包下。

仅检查 POM 依赖时可运行 `mvn validate`。替换 Java 根包名时，将 `ArchitectureTest` 一并移到新根包，测试会从该包开始扫描。

## 系统清单

`system.manifest.example.json` 展示了一个系统实例如何选择本模板、后端模块和能力。校验命令从仓库根目录执行：

```bash
node scripts/validate-manifest.mjs templates/wms/system.manifest.example.json
```

清单只描述系统选择，不替代具体领域模型。生成后的系统仍需要定义自己的领域对象、业务规则和外部集成。

本版只锁定 Java 21、Maven 多模块结构和 WMS 领域边界，没有引入 Spring Boot 或具体前端框架。

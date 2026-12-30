# basic_system

基础系统模板，作为公司从 0 到 1 创建系统资产的起点。

## 定位

这个模板只提供系统级骨架和稳定扩展点，不预设某个行业的业务模型。公司生成系统后，可以在独立仓库中加入自己的领域模块、BeeBox 和外部系统集成。

## 版本

- 模板版本：`0.1.0`
- 兼容脚手架版本：`0.1.0`

## 当前状态

当前版本已经包含 Java 21 + Maven 多模块后端骨架、无依赖的前端入口，以及一个系统清单示例。清单校验器可以检查模板、模块和能力依赖。生成器、具体 Web 框架、数据库实现和升级命令将在后续迭代中补齐。

模板目录中的 `system.manifest.example.json` 展示了生成系统需要声明的模板、模块和能力。能力必须先登记在仓库根目录的能力目录中，并处于 `available` 状态，才能被系统清单引用。

## 项目结构

- `sys-domain` 领域模型和领域契约
- `sys-application` 业务服务和外部能力接口
- `sys-api` API 契约
- `sys-api-impl` API 适配和 DTO 转换
- `sys-infra` 仓储与外部集成实现
- `sys-server` 启动入口和组合根
- `frontend` 前端入口占位

`demo` 目录下的领域对象、服务和 API 只用于展示脚手架调用链。具体业务模板应替换或删除这些示例对象，再加入自己的领域模型。

## 构建

```bash
mvn test
npm --prefix frontend run build
```

## 系统清单

`system.manifest.example.json` 展示了一个系统实例如何选择本模板、后端模块和能力。校验命令从仓库根目录执行：

```bash
node scripts/validate-manifest.mjs templates/basic_system/system.manifest.example.json
```

清单只描述系统选择，不替代具体领域模型。生成后的系统仍需要定义自己的领域对象、业务规则和外部集成。

本版只锁定 Java 21、Maven 多模块结构和领域边界，没有引入 Spring Boot 或具体前端框架。

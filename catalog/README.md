# 系统清单与能力目录

新项目可以复制[示例清单](../templates/basic_system/system.manifest.example.json)，填写项目名称和 Maven 坐标，选定模板与能力，再运行校验。校验器始终使用仓库中的 [system-manifest.schema.json](system-manifest.schema.json)。可选的 `$schema` 仅供编辑器提示，校验时不访问外部地址。

## 版本约定

| 位置 | 含义 | 校验规则 |
| --- | --- | --- |
| 清单 `version` | 客户系统版本 | 系统独立发布，使用 `x.y.z` |
| 清单 `template.id` 和 `template.version` | 选定的模板 | 目录名与 `template.yaml` 的 `id` 一致，版本与当前模板精确匹配 |
| 清单 `scaffold_version` | 脚手架版本 | 必填，与模板 `scaffold_version` 和能力目录 `scaffoldVersion` 一致 |
| 能力目录 `catalogVersion` | 目录自身版本 | 独立使用 `x.y.z`，不参与脚手架版本比较 |
| 能力条目 `version` | 单项能力版本 | 使用 `x.y.z`，由目录管理 |

脚手架、能力目录和 `basic_system` 为 `0.3.0`。CRM 与 WMS 的模板版本仍为 `0.2.0`，只同步了脚手架版本，未引入管理后台。模板源码中的前端包版本与模板版本一致，Maven 版本允许带 `-SNAPSHOT`。生成独立工程后，前后端构建版本取自系统清单顶层的 `version`。例如，使用模板 `0.3.0` 创建的系统可以从 `0.1.0` 开始发布。

每个模板目录提供一个明确版本。校验、生成和验收共用同一套规则，缺少版本、版本不匹配或必需能力不完整时均报错。已有项目升级时应核对目标版本的清单与工程差异，完成代码迁移后再更新版本声明。

## 模板与工程

`template.yaml` 使用仓库约定的 YAML 子集。顶层字段使用未加引号的单行文本，`required_modules`、`capabilities`、`required_capabilities` 和 `extension_points` 使用每项缩进两个空格的单层列表。业务模板通过 `base_template` 引用同一脚手架版本的基础模板，自己列出完整模块和能力。

- 系统清单的顶层、`template` 和 `package` 均拒绝未知字段。项目坐标独立于模板示例坐标。
- `modules` 与 `required_modules` 必须具有相同的成员，顺序不限。当前三个模板都要求六个后端模块和 `frontend`。
- 后端模块须与 `backend/pom.xml` 的聚合列表一致。校验器逐个核对子模块的 `artifactId` 和父工程坐标，并检查遗漏的 `sys-*/pom.xml`。
- 前端须提供有效的 `frontend/package.json` 和非空的 `scripts.build`。实际编译和架构检查通过[模板构建命令](../README.md#构建模板)执行。

## 能力选择

[capabilities.json](capabilities.json) 中每项能力记录 `id`、`name`、`version`、`status`、`scope`、`description` 和 `dependencies`。目录负责登记元数据，能力进入 `available` 前应补齐实现和测试。

1. 目录中能力 ID 唯一，依赖必须已登记、无重复且无环。可用能力只能依赖其他可用能力。
2. 模板和系统只能选择 `available` 状态的能力。`planned` 和 `deprecated` 可以保留在目录中。
3. `capabilities` 声明模板实际提供的能力，`required_capabilities` 指定其中随源码固定交付的能力。项目清单必须列出必需能力和所有选用能力的完整依赖。生成器按清单生成，不补写项目未选的能力。

例如，`basic_system` 不能选用只由 WMS 提供的 `wms-inventory-core`。WMS 项目选用该能力时，还须列出 `java-maven-backend` 及其依赖 `testing`。

## 生成时的约定

- `package.group` 同时作为 Maven groupId 与 Java 根包，每段都要能用作 Java 包名，不能以数字开头、使用 Java 保留字或占用 `java` 根包。`package.name` 是父工程 artifactId，不能与模块重名。
- `basic_system` 的 `demo-crud` 依赖 `admin-console` 和 `field-permissions`。清单须同时声明 `identity`、`organization`、`access-control`、`data-scope`、`audit` 和运行环境依赖。这些能力一起交付。可选的 `structured-logging` 决定控制台是否输出 JSON 格式的日志。
- 生成后 `system.manifest.json` 的 `$schema` 指向本工程 `docs/` 中的副本，独立仓库无需引用脚手架的相对路径。

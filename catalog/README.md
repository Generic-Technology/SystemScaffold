# 系统清单与能力目录

新项目可以复制[示例清单](../templates/basic_system/system.manifest.example.json)，填写项目名称和 Maven 坐标，选定模板与能力，再运行校验。校验器始终使用仓库中的 [system-manifest.schema.json](system-manifest.schema.json)。可选的 `$schema` 仅供编辑器提示，校验时不访问外部地址。

## 版本约定

| 位置 | 含义 | 校验规则 |
| --- | --- | --- |
| 清单 `version` | 客户系统版本 | 系统独立发布，使用 `x.y.z` |
| 清单 `template.id` 和 `template.version` | 选定的模板 | 目录名与 `template.yaml` 的 `id` 一致，版本与当前模板精确匹配 |
| 清单 `scaffold_version` | 脚手架版本 | 与模板 `scaffold_version` 和能力目录 `scaffoldVersion` 三者一致。旧清单省略时沿用模板值 |
| 能力目录 `catalogVersion` | 目录自身版本 | 独立使用 `x.y.z`，不参与脚手架版本比较 |
| 能力条目 `version` | 单项能力版本 | 使用 `x.y.z`，由目录管理 |

当前每个模板目录提供一个版本。清单不支持版本范围。新清单应显式记录脚手架版本。校验旧清单时不会回写文件。

## 模板与工程

`template.yaml` 使用仓库约定的 YAML 子集。顶层字段使用未加引号的单行文本，`required_modules`、`capabilities` 和 `extension_points` 使用每项缩进两个空格的单层列表。业务模板通过 `base_template` 引用同一脚手架版本的基础模板，自己列出完整模块和能力。

- 系统清单的顶层、`template` 和 `package` 均拒绝未知字段。项目坐标独立于模板示例坐标。
- `modules` 与 `required_modules` 必须具有相同的成员，顺序不限。当前三个模板都要求六个后端模块和 `frontend`。
- 后端模块须与 `backend/pom.xml` 的聚合列表一致。校验器逐个核对子模块的 `artifactId` 和父工程坐标，并检查遗漏的 `sys-*/pom.xml`。
- 前端须提供有效的 `frontend/package.json` 和非空的 `scripts.build`。实际编译和架构检查通过[模板构建命令](../README.md#构建模板)执行。

## 能力选择

[capabilities.json](capabilities.json) 中每项能力记录 `id`、`name`、`version`、`status`、`scope`、`description` 和 `dependencies`。目录负责登记元数据，能力进入 `available` 前应补齐实现和测试。

1. 目录中能力 ID 唯一，依赖必须已登记、无重复且无环。可用能力只能依赖其他可用能力。
2. 模板和系统只能选择 `available` 状态的能力。`planned` 和 `deprecated` 可以保留在目录中。
3. 项目可以选择模板提供的部分能力。模板与项目各自都要显式列出所选能力的全部依赖。

例如，`basic_system` 不能选用只由 WMS 提供的 `wms-inventory-core`。WMS 项目选用该能力时，还须列出 `java-maven-backend` 及其依赖 `testing`。

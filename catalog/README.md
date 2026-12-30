# 能力目录

`capabilities.json` 是 SystemScaffold 的第一版能力注册表。

每个能力至少包含以下信息：

- `id` 能力唯一标识
- `version` 能力版本
- `status` 当前状态，可选 `available`、`planned` 或 `deprecated`
- `scope` 能力适用范围
- `dependencies` 能力依赖

系统清单只能选择 `available` 状态的能力，并且必须显式声明这些能力的依赖。

当前目录只维护能力元数据，还没有为每个能力提供独立代码包。能力实现会在接口契约、配置和生成规则稳定后逐步补充。

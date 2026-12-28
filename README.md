# SystemScaffold

beeOS 的系统资产脚手架集合。

## 目录约定

```text
SystemScaffold/
├── scaffold/                 # 生成器、CLI 和模板校验逻辑
├── shared/                   # 多个模板共用的规范和代码片段
├── templates/
│   └── <template_id>/
│       ├── template.yaml      # 模板元数据和版本
│       ├── README.md          # 模板说明
│       ├── files/             # 生成到公司系统实例的文件
│       └── tests/             # 模板自身的校验
├── examples/                 # 生成结果示例
└── tests/                    # 脚手架整体测试
```

每个模板使用 `templates/<template_id>` 目录维护。生成出的公司系统是独立仓库，记录所使用的 `scaffold_version` 和 `template_version`，不直接作为本仓库的子目录长期维护。

## 当前模板

- `basic_system` 是第一个基础系统模板，包含 Java Maven 多模块后端骨架和无依赖前端入口。

## 模板边界

- `scaffold/` 负责生成、校验和升级，不放具体业务代码。
- `shared/` 只放确实跨模板复用的内容。
- 公司的组织规则、领域模型和外部集成放在生成后的系统实例中。

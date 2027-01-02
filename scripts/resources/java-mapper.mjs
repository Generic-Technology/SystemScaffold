// 所有标识符来自校验过的资源定义。查询值、数据范围和关联 ID 均使用 MyBatis 参数。
export function renderMapper({ model, entity, id, pkg, fields, source, base, infra, repository, imports }) {
  const targets = [...new Set(fields.map(f => f.references).filter(Boolean))];
  const table = 'public.biz_' + id;
  const columns = fields.map(f => `"${f.name}"${f.references ? '::text' : ''}`);
  const select = 'id::text, owner_id::text, department_id::text, updated_at, ' + columns.join(', ');
  const param = f => f.references ? `CAST(#{row.${f.member}} AS uuid)` : `#{row.${f.member}}`;

  source('infra.repository.resource', model + 'Mapper', `
import ${infra}.ResourceSql;
import org.apache.ibatis.annotations.*;

${imports}import java.util.List;
import java.util.Optional;
import java.util.Set;

@Mapper
public interface ${model}Mapper {
    record Row(String id, String ownerId, String departmentId, Instant updatedAt,
${fields.map(f => `               ${f.references ? 'String' : f.java} ${f.member}`).join(',\n')}) {}

    String COLUMNS = ${JSON.stringify(select)};
    String SELECT = "<script>SELECT " + COLUMNS + " FROM ${table} WHERE " + ResourceSql.VISIBLE;

    @Select(SELECT + " ORDER BY updated_at DESC, id </script>")
    List<Row> list(@Param("scope") ResourceSql.Filter scope);

    @Select(SELECT + " AND id = CAST(#{id} AS uuid) </script>")
    Optional<Row> find(@Param("id") String id, @Param("scope") ResourceSql.Filter scope);

    @Insert("""
            INSERT INTO ${table} (id, owner_id, department_id, updated_at,
                ${fields.map(f => `"${f.name}"`).join(', ')})
            VALUES (CAST(#{row.id} AS uuid), CAST(#{row.ownerId} AS uuid), CAST(#{row.departmentId} AS uuid),
                #{row.updatedAt}, ${fields.map(param).join(', ')})
            """)
    int insert(@Param("row") Row row);

    @Select(value = """
            <script>
            UPDATE ${table} SET updated_at = #{row.updatedAt}
${fields.map(f => `                <if test='supplied.contains("${f.name}")'>, "${f.name}" = ${param(f)}</if>`).join('\n')}
            """ + ResourceSql.MATCH + " RETURNING " + COLUMNS + "</script>", affectData = true)
    @Options(flushCache = Options.FlushCachePolicy.TRUE, useCache = false)
    Optional<Row> update(@Param("row") Row row, @Param("supplied") Set<String> supplied);

    @Delete("DELETE FROM ${table} " + ResourceSql.MATCH)
    int delete(@Param("row") Row row);
${targets.map(target => `
    @Select("<script>SELECT id::text FROM public.biz_${target} WHERE " + ResourceSql.VISIBLE
            + " AND id IN " + ResourceSql.ID_LIST + "</script>")
    List<String> readable_${target}(@Param("ids") List<String> ids, @Param("scope") ResourceSql.Filter scope);
`).join('')}}`);

  const lookup = targets.length ? `
    @Override
    public Set<UUID> readable(String target, Set<UUID> ids, Scope scope) {
        var matches = new java.util.HashSet<UUID>();
        var values = ids.stream().map(UUID::toString).toList();
        var filter = ResourceSql.filter(scope);
        for (int i = 0; i < values.size(); i += 500) {
            var batch = values.subList(i, Math.min(i + 500, values.size()));
            List<String> results = switch (target) {
${targets.map(target => `                case "${target}" -> mapper.readable_${target}(batch, filter);`).join('\n')}
                default -> throw new IllegalArgumentException("未声明的关联");
            };
            results.forEach(value -> matches.add(UUID.fromString(value)));
        }
        return matches;
    }
` : '';
  source('infra.repository.resource', 'MyBatis' + model + 'Repository', `
import ${base}.${pkg}.${entity};
import ${repository}.${pkg}.${model}Repository;
import ${infra}.ResourceSql;
import ${infra}.${pkg}.${model}Mapper.Row;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MyBatis${model}Repository implements ${model}Repository {
    private final ${model}Mapper mapper;

    public MyBatis${model}Repository(${model}Mapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public List<${entity}> list(Scope scope) {
        return mapper.list(ResourceSql.filter(scope)).stream().map(MyBatis${model}Repository::entity).toList();
    }

    @Override
    public Optional<${entity}> find(UUID id, Scope scope) {
        return mapper.find(id.toString(), ResourceSql.filter(scope)).map(MyBatis${model}Repository::entity);
    }

    @Override
    public void insert(${entity} record) {
        ResourceSql.write(() -> mapper.insert(row(record)));
    }

    @Override
    public Optional<${entity}> update(${entity} record, Set<String> supplied) {
        return ResourceSql.write(() -> mapper.update(row(record), supplied)).map(MyBatis${model}Repository::entity);
    }

    @Override
    public boolean delete(${entity} record) {
        return ResourceSql.write(() -> mapper.delete(row(record))) == 1;
    }
${lookup}
    private static Row row(${entity} record) {
        var content = record.content();
        return new Row(record.id().toString(), record.ownerId().toString(), record.departmentId().toString(),
                record.updatedAt(),
${fields.map(f => `                ${f.references ? `ResourceSql.text(content.${f.member}())` : `content.${f.member}()`}`).join(',\n')});
    }

    private static ${entity} entity(Row row) {
        return new ${entity}(UUID.fromString(row.id()), UUID.fromString(row.ownerId()), UUID.fromString(row.departmentId()),
                row.updatedAt(), new ${entity}.Content(
${fields.map(f => `                        ${f.references ? `ResourceSql.uuid(row.${f.member}())` : `row.${f.member}()`}`).join(',\n')}));
    }
}`);
}

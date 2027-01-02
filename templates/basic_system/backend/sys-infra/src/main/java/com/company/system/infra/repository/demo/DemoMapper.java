package com.company.system.infra.repository.demo;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Mapper
public interface DemoMapper {
    // 仅在数据库边界转换 UUID，避免依赖 PostgreSQL 驱动的专用类型处理器。
    record Row(String id, String ownerId, String departmentId, String name, String description,
               BigDecimal cost, BigDecimal profit, Instant updatedAt) {}
    record Scope(boolean all, String ownerId, List<String> departmentIds) {}

    String COLUMNS = "id::text, owner_id::text, department_id::text, name, description, cost, profit, updated_at";
    String SELECT = "<script> SELECT " + COLUMNS + """
             FROM demo WHERE (
                #{scope.all} OR owner_id = CAST(#{scope.ownerId} AS uuid)
                <if test="!scope.departmentIds.isEmpty()">
                    OR department_id IN
                    <foreach item="departmentId" collection="scope.departmentIds" open="(" close=")" separator=",">
                        CAST(#{departmentId} AS uuid)
                    </foreach>
                </if>
            )
            """;

    @Select(SELECT + " AND id = CAST(#{id} AS uuid) </script>")
    Optional<Row> findById(@Param("id") String id, @Param("scope") Scope scope);

    @Select(SELECT + " ORDER BY updated_at DESC, id </script>")
    List<Row> findAll(@Param("scope") Scope scope);

    @Insert("""
            INSERT INTO demo (id, owner_id, department_id, name, description, cost, profit, updated_at)
            VALUES (CAST(#{id} AS uuid), CAST(#{ownerId} AS uuid), CAST(#{departmentId} AS uuid),
                    #{name}, #{description}, #{cost}, #{profit}, #{updatedAt})
            """)
    void insert(Row demo);

    // 写入时匹配已授权的行及其归属，避免检查之后记录归属变化导致越权。
    String MATCH = """
            WHERE id = CAST(#{row.id} AS uuid)
              AND owner_id = CAST(#{row.ownerId} AS uuid)
              AND department_id = CAST(#{row.departmentId} AS uuid)
            """;

    @Select(value = """
            <script>
            UPDATE demo SET name = #{row.name}, description = #{row.description}, updated_at = #{row.updatedAt}
                <if test="writeCost">, cost = #{row.cost}</if>
                <if test="writeProfit">, profit = #{row.profit}</if>
            """ + MATCH + " RETURNING " + COLUMNS + "</script>", affectData = true)
    @Options(flushCache = Options.FlushCachePolicy.TRUE, useCache = false)
    Optional<Row> update(@Param("row") Row row, @Param("writeCost") boolean writeCost,
                         @Param("writeProfit") boolean writeProfit);

    @Delete("DELETE FROM demo " + MATCH)
    int delete(@Param("row") Row row);
}

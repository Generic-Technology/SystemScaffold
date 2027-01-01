package com.company.system.infra.repository.demo;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Mapper
public interface DemoMapper {
    // 仅在数据库边界转换 UUID，避免依赖 PostgreSQL 驱动的专用类型处理器。
    record Row(String id, String name, String description, Instant updatedAt) {}

    String SELECT = "SELECT id::text AS id, name, description, updated_at FROM demo";

    @Select(SELECT + " WHERE id = CAST(#{id} AS uuid)")
    Optional<Row> findById(String id);

    @Select(SELECT + " ORDER BY updated_at DESC, id")
    List<Row> findAll();

    @Insert("""
            INSERT INTO demo (id, name, description, updated_at)
            VALUES (CAST(#{id} AS uuid), #{name}, #{description}, #{updatedAt})
            """)
    void insert(Row demo);

    @Update("""
            UPDATE demo SET name = #{name}, description = #{description}, updated_at = #{updatedAt}
            WHERE id = CAST(#{id} AS uuid)
            """)
    int update(Row demo);

    @Delete("DELETE FROM demo WHERE id = CAST(#{id} AS uuid)")
    int delete(String id);
}

package com.company.system.infra.repository.resource;

import com.company.system.application.exception.ConflictException;
import com.company.system.domain.repository.resource.BusinessRepository.Scope;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** 固定 SQL 片段。字段和表名由生成器写入，运行时仅绑定参数。 */
public final class ResourceSql {
    private ResourceSql() {}

    public static final String VISIBLE = """
            (#{scope.all} OR owner_id = CAST(#{scope.owner} AS uuid)
                <if test="!scope.departments.isEmpty()">
                    OR department_id IN
                    <foreach item="dept" collection="scope.departments" open="(" close=")" separator=",">
                        CAST(#{dept} AS uuid)
                    </foreach>
                </if>
            )
            """;

    public static final String ID_LIST = """
            <foreach item="ref" collection="ids" open="(" close=")" separator=",">
                CAST(#{ref} AS uuid)
            </foreach>
            """;

    public static final String MATCH = """
            WHERE id = CAST(#{row.id} AS uuid)
              AND owner_id = CAST(#{row.ownerId} AS uuid)
              AND department_id = CAST(#{row.departmentId} AS uuid)
            """;

    public record Filter(boolean all, String owner, List<String> departments) {}

    public static Filter filter(Scope scope) {
        return new Filter(scope.all(), text(scope.ownerId()), scope.departments().stream().map(UUID::toString).toList());
    }

    public static String text(UUID id) {
        return id == null ? null : id.toString();
    }

    public static UUID uuid(String text) {
        return text == null ? null : UUID.fromString(text);
    }

    public static <T> T write(Supplier<T> statement) {
        try {
            return statement.get();
        } catch (DuplicateKeyException duplicate) {
            throw new ConflictException("唯一字段已存在");
        } catch (DataIntegrityViolationException conflict) {
            throw new ConflictException("关联记录已变更或当前记录正在被引用");
        }
    }
}

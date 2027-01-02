package com.company.system.domain.model.resource;

import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.DomainValueObject;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;

/** 由生成器声明可接受的字段。先按业务类型归一化，再构造聚合。 */
public record BusinessField(String name, String label, Type type, boolean required,
                            boolean sensitive, int length, String references) implements DomainValueObject {
    public enum Type { STRING, INTEGER, DECIMAL, BOOLEAN, DATE, REFERENCE }

    public Object parse(Object input) {
        if (input == null || (type == Type.STRING && input instanceof String s && s.isBlank())) {
            if (required) throw error("不能为空");
            return null;
        }
        return switch (type) {
            case STRING -> {
                if (!(input instanceof String s) || s.indexOf('\0') >= 0 || s.strip().length() > length) {
                    throw error("须为不超过 " + length + " 个字符的文本");
                }
                yield s.strip();
            }
            case BOOLEAN -> {
                if (!(input instanceof Boolean)) throw error("须为布尔值");
                yield input;
            }
            case INTEGER -> {
                if (!(input instanceof Integer)) throw error("须为 32 位整数");
                yield input;
            }
            case DECIMAL -> decimal(input);
            case DATE -> date(input);
            case REFERENCE -> reference(input);
        };
    }

    private BigDecimal decimal(Object input) {
        if (!(input instanceof String || input instanceof Number)) throw error("须为十进制数");
        if (input instanceof String s && (s.length() > 64 || !s.matches("-?[0-9]+(\\.[0-9]+)?"))) {
            throw error("须为十进制数");
        }
        try {
            var number = new BigDecimal(input.toString()).stripTrailingZeros();
            if (number.scale() <= 2 && (long) number.precision() - number.scale() <= 14) return number.setScale(2);
        } catch (ArithmeticException | NumberFormatException ignored) {
            // 不在错误响应里包含实际金额。
        }
        throw error("最多 14 位整数和 2 位小数");
    }

    private LocalDate date(Object input) {
        if (input instanceof String s && s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            try {
                var date = LocalDate.parse(s);
                if (date.getYear() > 0) return date;
            } catch (DateTimeParseException ignored) {
                // 日期还需要通过日历校验。
            }
        }
        throw error("须为有效日期（YYYY-MM-DD）");
    }

    private UUID reference(Object input) {
        if (input instanceof String s && s.matches("(?i)[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")) {
            return UUID.fromString(s);
        }
        throw error("须为有效的关联编号");
    }

    private DomainException error(String message) {
        return new DomainException(label + message);
    }
}

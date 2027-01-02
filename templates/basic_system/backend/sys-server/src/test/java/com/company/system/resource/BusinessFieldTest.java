package com.company.system.resource;

import com.company.system.domain.exception.DomainException;
import com.company.system.domain.model.resource.BusinessField;
import com.company.system.domain.model.resource.BusinessField.Type;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BusinessFieldTest {
    private static BusinessField field(Type type) {
        return new BusinessField("value", "字段", type, true, false, 2, null);
    }

    @Test
    void stripsTextBeforeCheckingLengthAndNormalizesBlankOptionalValues() {
        var text = field(Type.STRING);
        assertEquals("双环", text.parse(" 双环 "));
        for (var bad : new Object[] {null, "  ", "三件套", "x\0", 123}) {
            assertThrows(DomainException.class, () -> text.parse(bad));
        }
        var optional = new BusinessField("note", "备注", Type.STRING, false, false, 30, null);
        assertNull(optional.parse(null));
        assertNull(optional.parse("　 "));
    }

    @Test
    void amountsFitNumeric16Scale2WithoutRoundingOrFloatingPointLoss() {
        var amount = field(Type.DECIMAL);
        assertEquals(new BigDecimal("99999999999999.99"), amount.parse("99999999999999.99"));
        assertEquals(new BigDecimal("-0.10"), amount.parse(new BigDecimal("-0.1000")));
        assertEquals(new BigDecimal("0.00"), amount.parse(0));
        for (var bad : new Object[] {"100000000000000", "0.001", "1e10", new BigDecimal("1e2147483647")}) {
            assertThrows(DomainException.class, () -> amount.parse(bad));
        }
    }

    @Test
    void integerAndBooleanRequireNativeJsonTypes() {
        assertEquals(Integer.MIN_VALUE, field(Type.INTEGER).parse(Integer.MIN_VALUE));
        assertThrows(DomainException.class, () -> field(Type.INTEGER).parse(2147483648L));
        assertThrows(DomainException.class, () -> field(Type.INTEGER).parse("1"));
        assertEquals(false, field(Type.BOOLEAN).parse(false));
        assertThrows(DomainException.class, () -> field(Type.BOOLEAN).parse(1));
    }

    @Test
    void datesAndReferencesRequireValidAndCompleteRepresentations() {
        assertEquals(LocalDate.of(2024, 2, 29), field(Type.DATE).parse("2024-02-29"));
        for (var bad : new String[] {"2026-02-29", "0000-01-01", "2024-2-9"}) {
            assertThrows(DomainException.class, () -> field(Type.DATE).parse(bad));
        }
        var id = UUID.randomUUID();
        assertEquals(id, field(Type.REFERENCE).parse(id.toString()));
        assertThrows(DomainException.class, () -> field(Type.REFERENCE).parse("0-0-0-0-0"));
    }
}

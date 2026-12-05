package dev.vineel.plancalc.core.rating;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrictJsonParserTest {

    @Test
    void parsesNestedDocument() {
        Object parsed = StrictJsonParser.parse(
                " { \"a\" : [ 1 , 2.50 , -0.125 , 1e3 , true , false , null ] , \"b\" : { } , \"c\" : [ ] } ");

        Map<?, ?> root = (Map<?, ?>) parsed;
        List<?> a = (List<?>) root.get("a");
        assertEquals(new BigDecimal("1"), a.get(0));
        assertEquals(new BigDecimal("2.50"), a.get(1));
        assertEquals(new BigDecimal("-0.125"), a.get(2));
        assertEquals(new BigDecimal("1E+3"), a.get(3));
        assertEquals(Boolean.TRUE, a.get(4));
        assertEquals(Boolean.FALSE, a.get(5));
        assertNull(a.get(6));
        assertTrue(((Map<?, ?>) root.get("b")).isEmpty());
        assertTrue(((List<?>) root.get("c")).isEmpty());
    }

    @Test
    void keepsDecimalTextExact() {
        assertEquals(new BigDecimal("0.1"), StrictJsonParser.parse("0.1"));
        assertEquals(new BigDecimal("12.3755"), StrictJsonParser.parse("12.3755"));
        assertEquals(new BigDecimal("1.5E-2"), StrictJsonParser.parse("1.5E-2"));
    }

    @Test
    void decodesEscapes() {
        assertEquals("q\" b\\ s/ \b\f\n\r\t \u00e9", StrictJsonParser.parse("\"q\\\" b\\\\ s\\/ \\b\\f\\n\\r\\t \\u00e9\""));
    }

    @Test
    void preservesKeyOrder() {
        Map<?, ?> root = (Map<?, ?>) StrictJsonParser.parse("{\"z\":1,\"a\":2,\"m\":3}");
        assertEquals(Arrays.asList("z", "a", "m"), List.copyOf(root.keySet()));
    }

    @ParameterizedTest(name = "rejects {0}")
    @ValueSource(strings = {
            "",
            "   ",
            "01",
            "1.",
            ".5",
            "+1",
            "-",
            "1e",
            "NaN",
            "tru",
            "[1,]",
            "[1 2]",
            "{,}",
            "{\"a\":1,}",
            "{\"a\" 1}",
            "{a:1}",
            "{'a':1}",
            "{\"a\":1,\"a\":2}",
            "\"unterminated",
            "\"bad \\x escape\"",
            "\"bad \\u12 escape\"",
            "{} extra",
            "[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[[1]]]]]]]]]]]]]]]]]]]]]]]]]]]]]]]]"
    })
    void rejectsInvalidJson(String json) {
        assertThrows(RateTableFormatException.class, () -> StrictJsonParser.parse(json));
    }

    @Test
    void rejectsRawControlCharactersInStrings() {
        assertThrows(RateTableFormatException.class, () -> StrictJsonParser.parse("\"line\nbreak\""));
    }

    @Test
    void reportsTheOffset() {
        RateTableFormatException e = assertThrows(RateTableFormatException.class,
                () -> StrictJsonParser.parse("{\"a\":1,\"a\":2}"));
        assertEquals("Invalid JSON at offset 7: duplicate key \"a\"", e.getMessage());
    }
}

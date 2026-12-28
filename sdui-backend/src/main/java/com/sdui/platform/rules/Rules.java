package com.sdui.platform.rules;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.DoubleNode;
import com.fasterxml.jackson.databind.node.LongNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.sdui.platform.json.Jn;
import io.github.jamsesso.jsonlogic.JsonLogic;
import io.github.jamsesso.jsonlogic.JsonLogicException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JsonLogic with the SAME custom operators as packages/sdui-react/src/rules/ruleEngine.ts:
 * ageFrom, today, date, regex, len, empty, round, emi.
 * Keep both in sync; src/test/resources/rule-vectors.json holds shared test cases.
 */
public final class Rules {

    private static final Logger log = LoggerFactory.getLogger(Rules.class);
    private static final JsonLogic LOGIC = new JsonLogic();
    private static final Pattern DATE_EXPR = Pattern.compile("^today(?:([+-]\\d+)([dmy]))?$");

    static {
        op("ageFrom", a -> {
            String s = a.length > 0 && a[0] != null ? String.valueOf(a[0]) : "";
            if (s.length() < 10) {
                return 0.0;
            }
            try {
                return (double) Period.between(LocalDate.parse(s.substring(0, 10)), LocalDate.now()).getYears();
            } catch (RuntimeException e) {
                return 0.0;
            }
        });
        op("today", a -> LocalDate.now().toString());
        op("date", a -> resolveDate(a.length > 0 && a[0] != null ? String.valueOf(a[0]) : null));
        op("regex", a -> {
            if (a.length < 2 || a[1] == null) {
                return false;
            }
            String v = a[0] == null ? "" : String.valueOf(a[0]);
            return Pattern.compile(String.valueOf(a[1])).matcher(v).find();
        });
        op("len", a -> {
            Object v = a.length > 0 ? a[0] : null;
            if (v instanceof Collection<?> c) {
                return (double) c.size();
            }
            if (v instanceof CharSequence s) {
                return (double) s.length();
            }
            return 0.0;
        });
        op("empty", a -> emptyPlain(a.length > 0 ? a[0] : null));
        op("round", a -> {
            double v = num(a.length > 0 ? a[0] : null);
            int digits = a.length > 1 ? (int) num(a[1]) : 0;
            if (Double.isNaN(v)) {
                return null;
            }
            return BigDecimal.valueOf(v).setScale(digits, RoundingMode.HALF_UP).doubleValue();
        });
        op("emi", a -> {
            double p = num(a.length > 0 ? a[0] : null);
            double rate = num(a.length > 1 ? a[1] : null);
            double months = num(a.length > 2 ? a[2] : null);
            if (Double.isNaN(p) || Double.isNaN(months) || p == 0 || months == 0) {
                return 0.0;
            }
            double r = Double.isNaN(rate) ? 0 : rate / 1200;
            if (r == 0) {
                return (double) Math.round(p / months);
            }
            double f = Math.pow(1 + r, months);
            return (double) Math.round((p * r * f) / (f - 1));
        });
    }

    private Rules() {}

    private static void op(String name, Function<Object[], Object> fn) {
        LOGIC.addOperation(name, fn);
    }

    private static boolean emptyPlain(Object v) {
        return v == null
                || (v instanceof CharSequence s && s.length() == 0)
                || Boolean.FALSE.equals(v)
                || (v instanceof Collection<?> c && c.isEmpty());
    }

    private static double num(Object v) {
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        if (v instanceof CharSequence s) {
            try {
                return Double.parseDouble(s.toString().trim());
            } catch (NumberFormatException e) {
                return Double.NaN;
            }
        }
        return Double.NaN;
    }

    /** 'today' | 'today-18y' | 'today+30d' | 'today+3m' | ISO date. */
    public static String resolveDate(String v) {
        if (v == null) {
            return "";
        }
        Matcher m = DATE_EXPR.matcher(v);
        if (!m.matches()) {
            return v;
        }
        LocalDate d = LocalDate.now();
        if (m.group(1) != null) {
            int n = Integer.parseInt(m.group(1));
            switch (m.group(2)) {
                case "d" -> d = d.plusDays(n);
                case "m" -> d = d.plusMonths(n);
                default -> d = d.plusYears(n);
            }
        }
        return d.toString();
    }

    /** Evaluates a rule; throws IllegalStateException when the rule cannot be evaluated. */
    public static Object eval(JsonNode expr, Map<String, Object> data) {
        try {
            return LOGIC.apply(expr.toString(), data);
        } catch (JsonLogicException e) {
            throw new IllegalStateException("Rule evaluation failed: " + e.getMessage(), e);
        }
    }

    /** Boolean rule with the frontend's semantics: missing rule or null result gives the fallback. */
    public static boolean bool(JsonNode expr, Map<String, Object> data, boolean fallback) {
        if (expr == null || expr.isNull() || expr.isMissingNode()) {
            return fallback;
        }
        if (expr.isBoolean()) {
            return expr.booleanValue();
        }
        try {
            Object r = eval(expr, data);
            return r == null ? fallback : JsonLogic.truthy(r);
        } catch (RuntimeException e) {
            log.warn("Rule failed, using fallback {}: {}", fallback, e.getMessage());
            return fallback;
        }
    }

    /** Converts an engine result to JSON (whole numbers become integers). */
    public static JsonNode toNode(Object r) {
        if (r == null) {
            return null;
        }
        if (r instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                return null;
            }
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return LongNode.valueOf((long) d);
            }
            return DoubleNode.valueOf(d);
        }
        if (r instanceof Boolean b) {
            return BooleanNode.valueOf(b);
        }
        if (r instanceof CharSequence s) {
            return TextNode.valueOf(s.toString());
        }
        return Jn.MAPPER.valueToTree(r);
    }
}

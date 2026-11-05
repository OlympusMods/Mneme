package com.github.olympus.mneme.core.macro;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class Expr {
    public static final Expr FALSE = new Expr(env -> Boolean.FALSE);

    private static final Random RANDOM = new Random();

    private interface Node {
        Object eval(Env env);
    }

    private enum Kind {
        NUMBER,
        STRING,
        WORD,
        OP,
        END
    }

    private record Token(Kind kind, String text, double number) {
    }

    private final Node root;

    private Expr(Node root) {
        this.root = root;
    }

    public static Expr parse(String source) {
        return new Expr(new Parser(tokens(source)).parse());
    }

    public Object eval(Env env) {
        return root.eval(env);
    }

    public boolean test(Env env) {
        return truthy(root.eval(env));
    }

    public double number(Env env) {
        Object value = root.eval(env);
        double number = toNumber(value);
        if (Double.isNaN(number)) {
            throw new ExprException(format(value) + " is not a number");
        }
        return number;
    }

    public static boolean truthy(Object value) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Double number) {
            return number != 0;
        }
        String text = value == null ? "" : value.toString().strip().toLowerCase(Locale.ROOT);
        return !(text.isEmpty() || text.equals("false") || text.equals("0"));
    }

    public static double toNumber(Object value) {
        if (value instanceof Double number) {
            return number;
        }
        if (value instanceof Boolean bool) {
            return bool ? 1 : 0;
        }
        if (value == null) {
            return Double.NaN;
        }
        try {
            return Double.parseDouble(value.toString().strip());
        } catch (NumberFormatException exception) {
            return Double.NaN;
        }
    }

    public static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Double number) {
            if (number == Math.rint(number) && Math.abs(number) < 1e15) {
                return Long.toString((long) (double) number);
            }
            String text = String.format(Locale.ROOT, "%.4f", number);
            int end = text.length();
            while (text.charAt(end - 1) == '0') {
                end--;
            }
            return text.substring(0, end);
        }
        return value.toString();
    }

    private static List<Token> tokens(String source) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        int length = source.length();
        while (i < length) {
            char c = source.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (Character.isDigit(c) || c == '.' && i + 1 < length && Character.isDigit(source.charAt(i + 1))) {
                int start = i;
                while (i < length && (Character.isDigit(source.charAt(i)) || source.charAt(i) == '.')) {
                    i++;
                }
                String text = source.substring(start, i);
                try {
                    out.add(new Token(Kind.NUMBER, text, Double.parseDouble(text)));
                } catch (NumberFormatException exception) {
                    throw new ExprException("bad number " + text);
                }
            } else if (c == '"' || c == '\'') {
                StringBuilder text = new StringBuilder();
                i++;
                boolean closed = false;
                while (i < length) {
                    char d = source.charAt(i++);
                    if (d == '\\' && i < length) {
                        text.append(source.charAt(i++));
                    } else if (d == c) {
                        closed = true;
                        break;
                    } else {
                        text.append(d);
                    }
                }
                if (!closed) {
                    throw new ExprException("text is missing its closing quote");
                }
                out.add(new Token(Kind.STRING, text.toString(), 0));
            } else if (c == '{') {
                int close = source.indexOf('}', i);
                if (close < 0) {
                    throw new ExprException("missing }");
                }
                out.add(new Token(Kind.WORD, source.substring(i + 1, close).strip(), 0));
                i = close + 1;
            } else if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < length && (Character.isLetterOrDigit(source.charAt(i)) || "_.:".indexOf(source.charAt(i)) >= 0)) {
                    i++;
                }
                out.add(new Token(Kind.WORD, source.substring(start, i), 0));
            } else {
                String two = i + 1 < length ? source.substring(i, i + 2) : "";
                if (two.equals("==") || two.equals("!=") || two.equals("<=") || two.equals(">=")
                        || two.equals("&&") || two.equals("||")) {
                    out.add(new Token(Kind.OP, two, 0));
                    i += 2;
                } else if ("+-*/%()<>=!,".indexOf(c) >= 0) {
                    out.add(new Token(Kind.OP, String.valueOf(c), 0));
                    i++;
                } else {
                    throw new ExprException("unexpected " + c);
                }
            }
        }
        out.add(new Token(Kind.END, "", 0));
        return out;
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int at;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Node parse() {
            if (peek().kind() == Kind.END) {
                throw new ExprException("nothing to test");
            }
            Node node = or();
            if (peek().kind() != Kind.END) {
                throw new ExprException("unexpected " + peek().text());
            }
            return node;
        }

        private Token peek() {
            return tokens.get(at);
        }

        private boolean op(String text) {
            Token token = peek();
            if (token.kind() == Kind.OP && token.text().equals(text)) {
                at++;
                return true;
            }
            return false;
        }

        private boolean word(String text) {
            Token token = peek();
            if (token.kind() == Kind.WORD && token.text().equalsIgnoreCase(text)) {
                at++;
                return true;
            }
            return false;
        }

        private Node or() {
            Node left = and();
            while (word("or") || op("||")) {
                Node a = left;
                Node b = and();
                left = env -> truthy(a.eval(env)) || truthy(b.eval(env));
            }
            return left;
        }

        private Node and() {
            Node left = not();
            while (word("and") || op("&&")) {
                Node a = left;
                Node b = not();
                left = env -> truthy(a.eval(env)) && truthy(b.eval(env));
            }
            return left;
        }

        private Node not() {
            if (word("not") || op("!")) {
                Node inner = not();
                return env -> !truthy(inner.eval(env));
            }
            return comparison();
        }

        private Node comparison() {
            Node left = sum();
            String[] ops = {"==", "!=", "<=", ">=", "<", ">", "="};
            for (String name : ops) {
                if (op(name)) {
                    Node right = sum();
                    Node a = left;
                    String symbol = name.equals("=") ? "==" : name;
                    return env -> compare(symbol, a.eval(env), right.eval(env));
                }
            }
            if (word("contains")) {
                Node right = sum();
                Node a = left;
                return env -> lower(a.eval(env)).contains(lower(right.eval(env)));
            }
            return left;
        }

        private Node sum() {
            Node left = product();
            while (true) {
                if (op("+")) {
                    Node a = left;
                    Node b = product();
                    left = env -> plus(a.eval(env), b.eval(env));
                } else if (op("-")) {
                    Node a = left;
                    Node b = product();
                    left = env -> arithmetic('-', a.eval(env), b.eval(env));
                } else {
                    return left;
                }
            }
        }

        private Node product() {
            Node left = unary();
            while (true) {
                char symbol = op("*") ? '*' : op("/") ? '/' : op("%") ? '%' : 0;
                if (symbol == 0) {
                    return left;
                }
                Node a = left;
                Node b = unary();
                char used = symbol;
                left = env -> arithmetic(used, a.eval(env), b.eval(env));
            }
        }

        private Node unary() {
            if (op("-")) {
                Node inner = unary();
                return env -> -need(inner.eval(env));
            }
            return primary();
        }

        private Node primary() {
            Token token = peek();
            at++;
            switch (token.kind()) {
                case NUMBER -> {
                    Double value = token.number();
                    return env -> value;
                }
                case STRING -> {
                    String value = token.text();
                    return env -> value;
                }
                case WORD -> {
                    return wordNode(token.text());
                }
                case OP -> {
                    if (token.text().equals("(")) {
                        Node inner = or();
                        if (!op(")")) {
                            throw new ExprException("missing )");
                        }
                        return inner;
                    }
                    throw new ExprException("unexpected " + token.text());
                }
                default -> throw new ExprException("the test ends too early");
            }
        }

        private Node wordNode(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.equals("true")) {
                return env -> Boolean.TRUE;
            }
            if (lower.equals("false")) {
                return env -> Boolean.FALSE;
            }
            if (op("(")) {
                List<Node> args = new ArrayList<>();
                if (!op(")")) {
                    do {
                        args.add(or());
                    } while (op(","));
                    if (!op(")")) {
                        throw new ExprException("missing ) after " + name);
                    }
                }
                return env -> {
                    List<Object> values = new ArrayList<>();
                    for (Node arg : args) {
                        values.add(arg.eval(env));
                    }
                    return call(env, lower, values);
                };
            }
            return env -> {
                Object value = env.lookup(lower);
                return value == null ? name : value;
            };
        }
    }

    private static String lower(Object value) {
        return format(value).toLowerCase(Locale.ROOT);
    }

    private static double need(Object value) {
        double number = toNumber(value);
        if (Double.isNaN(number)) {
            throw new ExprException(format(value) + " is not a number");
        }
        return number;
    }

    private static Object plus(Object a, Object b) {
        double x = toNumber(a);
        double y = toNumber(b);
        if (!Double.isNaN(x) && !Double.isNaN(y)) {
            return x + y;
        }
        return format(a) + format(b);
    }

    private static Object arithmetic(char symbol, Object a, Object b) {
        double x = need(a);
        double y = need(b);
        return switch (symbol) {
            case '-' -> x - y;
            case '*' -> x * y;
            case '/' -> {
                if (y == 0) {
                    throw new ExprException("division by zero");
                }
                yield x / y;
            }
            default -> {
                if (y == 0) {
                    throw new ExprException("division by zero");
                }
                yield x % y;
            }
        };
    }

    private static boolean compare(String symbol, Object a, Object b) {
        double x = toNumber(a);
        double y = toNumber(b);
        int order;
        boolean same;
        if (!Double.isNaN(x) && !Double.isNaN(y)) {
            order = Double.compare(x, y);
            same = x == y;
        } else {
            String left = format(a);
            String right = format(b);
            order = left.compareToIgnoreCase(right);
            same = left.equalsIgnoreCase(right);
        }
        return switch (symbol) {
            case "==" -> same;
            case "!=" -> !same;
            case "<" -> order < 0;
            case "<=" -> order <= 0;
            case ">" -> order > 0;
            default -> order >= 0;
        };
    }

    private static Object call(Env env, String name, List<Object> args) {
        switch (name) {
            case "random" -> {
                if (args.size() == 1) {
                    return (double) (1 + RANDOM.nextInt((int) Math.max(1, need(args.get(0)))));
                }
                int low = (int) need(arg(name, args, 0));
                int high = (int) need(arg(name, args, 1));
                if (high < low) {
                    int swap = low;
                    low = high;
                    high = swap;
                }
                return (double) (low + RANDOM.nextInt(high - low + 1));
            }
            case "min", "max" -> {
                if (args.isEmpty()) {
                    throw new ExprException(name + " needs numbers");
                }
                double best = need(args.get(0));
                for (Object arg : args) {
                    double value = need(arg);
                    best = name.equals("min") ? Math.min(best, value) : Math.max(best, value);
                }
                return best;
            }
            case "abs" -> {
                return Math.abs(need(arg(name, args, 0)));
            }
            case "round" -> {
                return (double) Math.round(need(arg(name, args, 0)));
            }
            case "floor" -> {
                return Math.floor(need(arg(name, args, 0)));
            }
            case "ceil" -> {
                return Math.ceil(need(arg(name, args, 0)));
            }
            case "len" -> {
                return (double) format(arg(name, args, 0)).length();
            }
            case "lower" -> {
                return format(arg(name, args, 0)).toLowerCase(Locale.ROOT);
            }
            case "upper" -> {
                return format(arg(name, args, 0)).toUpperCase(Locale.ROOT);
            }
            case "contains" -> {
                return lower(arg(name, args, 0)).contains(lower(arg(name, args, 1)));
            }
            case "num" -> {
                double value = toNumber(arg(name, args, 0));
                return Double.isNaN(value) ? 0.0 : value;
            }
            default -> {
                Object value = env.call(name, args);
                if (value == null) {
                    throw new ExprException("unknown function " + name);
                }
                return value;
            }
        }
    }

    private static Object arg(String name, List<Object> args, int index) {
        if (index >= args.size()) {
            throw new ExprException(name + " is missing a value");
        }
        return args.get(index);
    }
}

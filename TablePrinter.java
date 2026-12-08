import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Pattern;

/**
 * Everything the console prints: query results as tables (with paging),
 * single records, messages, and the optional colours and box borders.
 *
 * Colours and box borders are on by default. Start with --plain (or type
 * "plain" in the console) for plain ASCII, e.g. on Windows or when copying
 * output into a report.
 */
public class TablePrinter {
    public static final int PAGE_SIZE = 20;
    private static final int MAX_CELL_WIDTH = 50;

    // Columns whose numbers are identifiers or years, so they get no thousands separators.
    private static final Pattern NO_SEPARATOR_HEADING =
            Pattern.compile("(?i).*\\b(id|year|number|version|decade|first|last)\\b.*");

    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";
    private static final String RED = "\u001B[31m";
    private static final String GREEN = "\u001B[32m";
    private static final String YELLOW = "\u001B[33m";
    private static final String CYAN = "\u001B[36m";

    private static boolean colour = true;
    private static boolean unicode = detectUnicode();

    /** One query result: a title, column headings and every row. */
    public static class Result {
        final String title;
        final String[] headings;
        final List<Object[]> rows;
        final long millis;

        public Result(String title, String[] headings, List<Object[]> rows, long millis) {
            this.title = title;
            this.headings = headings;
            this.rows = rows;
            this.millis = millis;
        }
    }

    // ---------------------------------------------------------------- settings

    public static void setPlain(boolean plain) {
        colour = !plain;
        unicode = !plain && detectUnicode();
    }

    public static boolean isPlain() {
        return !colour;
    }

    private static boolean detectUnicode() {
        String encoding = System.getProperty("stdout.encoding");
        if (encoding == null) {
            encoding = System.getProperty("sun.stdout.encoding");
        }
        if (encoding == null) {
            encoding = Charset.defaultCharset().name();
        }
        return encoding.toUpperCase().contains("UTF");
    }

    // ---------------------------------------------------------------- styles

    public static String bold(String text) {
        return style(BOLD, text);
    }

    public static String dim(String text) {
        return style(DIM, text);
    }

    public static String cyan(String text) {
        return style(BOLD + CYAN, text);
    }

    public static String green(String text) {
        return style(GREEN, text);
    }

    private static String style(String code, String text) {
        return colour ? code + text + RESET : text;
    }

    public static void error(String message) {
        System.out.println(style(RED, "Error: ") + message);
    }

    public static void hint(String message) {
        System.out.println(style(YELLOW, "Hint: ") + message);
    }

    public static void info(String message) {
        System.out.println(dim(message));
    }

    // ---------------------------------------------------------------- tables

    /**
     * Prints a result as a table, PAGE_SIZE rows per page. Between pages the user can
     * press Enter for the next page, b to go back, a to show all the rest, or q to stop.
     * With no input (null), every row is printed.
     */
    public static void printTable(Result result, Scanner input, String emptyHint) {
        int total = result.rows.size();
        System.out.println();
        System.out.println(cyan(result.title) + dim("  (" + plural(total, "row") + ", "
                + String.format("%.2f", result.millis / 1000.0) + " s)"));

        if (total == 0) {
            printRows(result.headings, new ArrayList<>(), rightAligned(result));
            System.out.println("No results.");
            if (emptyHint != null) {
                hint(emptyHint);
            }
            return;
        }

        boolean[] right = rightAligned(result);
        int pages = (total + PAGE_SIZE - 1) / PAGE_SIZE;
        int page = 0;
        while (true) {
            int from = page * PAGE_SIZE;
            int to = Math.min(total, from + PAGE_SIZE);
            printRows(result.headings, result.rows.subList(from, to), right);
            if (to == total || input == null) {
                if (input == null && to < total) {
                    page++;
                    continue;
                }
                return;
            }

            System.out.print(dim("Page " + (page + 1) + " of " + pages + ".  Enter = next"
                    + (page > 0 ? ", b = back" : "") + ", a = show all, q = stop: "));
            if (!input.hasNextLine()) {
                System.out.println();
                return;
            }
            String answer = input.nextLine().trim().toLowerCase();
            if (answer.equals("q")) {
                System.out.println(dim("Stopped at row " + String.format("%,d", to) + " of " + String.format("%,d", total) + "."));
                return;
            } else if (answer.equals("b")) {
                page = Math.max(0, page - 1);
            } else if (answer.equals("a")) {
                printRows(result.headings, result.rows.subList(to, total), right);
                return;
            } else {
                page++;
            }
        }
    }

    /** Prints a single row as "Field: value" lines, which reads better than a one-row table. */
    public static void printRecord(Result result, String emptyHint) {
        System.out.println();
        System.out.println(cyan(result.title));
        if (result.rows.isEmpty()) {
            System.out.println("No results.");
            if (emptyHint != null) {
                hint(emptyHint);
            }
            return;
        }
        int width = 0;
        for (String heading : result.headings) {
            width = Math.max(width, heading.length());
        }
        Object[] row = result.rows.get(0);
        for (int c = 0; c < result.headings.length; c++) {
            System.out.println("  " + bold(pad(result.headings[c] + ":", width + 1, false)) + " "
                    + format(row[c], result.headings[c]));
        }
    }

    private static boolean[] rightAligned(Result result) {
        boolean[] right = new boolean[result.headings.length];
        for (int c = 0; c < right.length; c++) {
            right[c] = !result.rows.isEmpty();
            for (Object[] row : result.rows) {
                if (row[c] != null && !(row[c] instanceof Number)) {
                    right[c] = false;
                    break;
                }
            }
        }
        return right;
    }

    private static void printRows(String[] headings, List<Object[]> rows, boolean[] right) {
        int columns = headings.length;
        List<String[]> cells = new ArrayList<>();
        int[] widths = new int[columns];
        for (int c = 0; c < columns; c++) {
            widths[c] = headings[c].length();
        }
        for (Object[] row : rows) {
            String[] text = new String[columns];
            for (int c = 0; c < columns; c++) {
                text[c] = format(row[c], headings[c]);
                widths[c] = Math.max(widths[c], text[c].length());
            }
            cells.add(text);
        }

        String vertical = unicode ? "│" : "|";
        String horizontal = unicode ? "─" : "-";
        System.out.println(dim(rule(widths, horizontal, unicode ? "┌" : "+", unicode ? "┬" : "+", unicode ? "┐" : "+")));

        StringBuilder line = new StringBuilder(dim(vertical));
        for (int c = 0; c < columns; c++) {
            line.append(' ').append(bold(pad(headings[c], widths[c], right[c]))).append(' ').append(dim(vertical));
        }
        System.out.println(line);
        System.out.println(dim(rule(widths, horizontal, unicode ? "├" : "+", unicode ? "┼" : "+", unicode ? "┤" : "+")));

        for (String[] text : cells) {
            line.setLength(0);
            line.append(dim(vertical));
            for (int c = 0; c < columns; c++) {
                line.append(' ').append(pad(text[c], widths[c], right[c])).append(' ').append(dim(vertical));
            }
            System.out.println(line);
        }
        System.out.println(dim(rule(widths, horizontal, unicode ? "└" : "+", unicode ? "┴" : "+", unicode ? "┘" : "+")));
    }

    private static String rule(int[] widths, String horizontal, String left, String middle, String right) {
        StringBuilder rule = new StringBuilder(left);
        for (int c = 0; c < widths.length; c++) {
            rule.append(horizontal.repeat(widths[c] + 2)).append(c < widths.length - 1 ? middle : right);
        }
        return rule.toString();
    }

    /** Formats one value for display: "-" for missing, yes/no, separators for counts. */
    static String format(Object value, String heading) {
        String text;
        if (value == null) {
            text = "-";
        } else if (value instanceof Boolean) {
            text = (Boolean) value ? "yes" : "no";
        } else if (value instanceof Double || value instanceof Float || value instanceof BigDecimal) {
            text = String.format("%,.1f", ((Number) value).doubleValue());
        } else if (value instanceof Number) {
            long number = ((Number) value).longValue();
            text = NO_SEPARATOR_HEADING.matcher(heading).matches() ? Long.toString(number) : String.format("%,d", number);
        } else {
            text = value.toString();
        }
        if (text.length() > MAX_CELL_WIDTH) {
            text = text.substring(0, MAX_CELL_WIDTH - 3) + "...";
        }
        return text;
    }

    private static String pad(String text, int width, boolean right) {
        String spaces = " ".repeat(Math.max(0, width - text.length()));
        return right ? spaces + text : text + spaces;
    }

    public static String plural(long count, String word) {
        return String.format("%,d", count) + " " + word + (count == 1 ? "" : "s");
    }

    /** Turns a column name like set_num into a heading like "Set Num". */
    public static String headingFor(String columnName) {
        StringBuilder heading = new StringBuilder();
        for (String word : columnName.split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (heading.length() > 0) {
                heading.append(' ');
            }
            heading.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return heading.toString();
    }

    // ---------------------------------------------------------------- CSV export

    /** Writes a result as CSV, quoting fields that contain commas, quotes or line breaks. */
    public static void writeCsv(Result result, java.io.Writer out) throws java.io.IOException {
        out.write(csvLine(result.headings));
        for (Object[] row : result.rows) {
            String[] fields = new String[row.length];
            for (int c = 0; c < row.length; c++) {
                fields[c] = row[c] == null ? "" : row[c] instanceof Boolean ? ((Boolean) row[c] ? "1" : "0") : row[c].toString();
            }
            out.write(csvLine(fields));
        }
    }

    private static String csvLine(String[] fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            String field = fields[i];
            if (field.contains(",") || field.contains("\"") || field.contains("\n")) {
                field = "\"" + field.replace("\"", "\"\"") + "\"";
            }
            line.append(i == 0 ? "" : ",").append(field);
        }
        return line.append('\n').toString();
    }
}

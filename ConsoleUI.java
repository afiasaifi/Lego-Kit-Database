import java.io.File;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The command-line interface. Every command is described once in COMMANDS; the
 * menu, help, name lookup, "did you mean" suggestions and input prompts are all
 * built from that list.
 *
 * Run with --plain to turn off colours and box borders.
 */
public class ConsoleUI {

    // ---------------------------------------------------------------- command definitions

    enum ArgType { TEXT, INT, POSITIVE_INT, YEAR, LIMIT }

    /** One argument of a command. Optional arguments are not asked for when left out. */
    static class Arg {
        final String name;
        final ArgType type;
        final String example;
        final String defaultValue;
        final boolean optional;

        Arg(String name, ArgType type, String example, String defaultValue, boolean optional) {
            this.name = name;
            this.type = type;
            this.example = example;
            this.defaultValue = defaultValue;
            this.optional = optional;
        }
    }

    static Arg text(String name, String example) {
        return new Arg(name, ArgType.TEXT, example, null, false);
    }

    static Arg number(String name, ArgType type, String example, String defaultValue) {
        return new Arg(name, type, example, defaultValue, false);
    }

    static Arg optional(String name, ArgType type, String example) {
        return new Arg(name, type, example, null, true);
    }

    interface Action {
        void run(LEGOQueries db, List<String> values);
    }

    static class Command {
        final String code;
        final String name;
        final String category;
        final String summary;
        final String emptyHint;
        final Arg[] args;
        final Action action;

        Command(String code, String name, String category, String summary, String emptyHint, Action action, Arg... args) {
            this.code = code;
            this.name = name;
            this.category = category;
            this.summary = summary;
            this.emptyHint = emptyHint;
            this.action = action;
            this.args = args;
        }

        String usage() {
            StringBuilder usage = new StringBuilder(code);
            for (Arg arg : args) {
                usage.append(arg.optional || arg.defaultValue != null ? " [" + arg.name + "]" : " <" + arg.name + ">");
            }
            return usage.toString();
        }

        String example() {
            StringBuilder example = new StringBuilder(code);
            for (Arg arg : args) {
                if (arg.example != null) {
                    example.append(' ').append(arg.example.contains(" ") ? "\"" + arg.example + "\"" : arg.example);
                }
            }
            return example.toString();
        }
    }

    static final String LOOKUP = "Look up";
    static final String SETS = "Sets";
    static final String THEMES = "Themes";
    static final String PARTS = "Parts";
    static final String MINIFIGS = "Minifigs";
    static final String COLORS = "Colors";
    static final String INVENTORIES = "Elements and inventories";
    static final String BROWSE = "Browse tables";
    static final String DATABASE = "Database";

    static final String[] CATEGORIES = {LOOKUP, SETS, THEMES, PARTS, MINIFIGS, COLORS, INVENTORIES, BROWSE, DATABASE};

    static final List<Command> COMMANDS = new ArrayList<>();

    static void add(Command command) {
        COMMANDS.add(command);
    }

    static int toInt(String value) {
        return Integer.parseInt(value);
    }

    static {
        // Look up
        add(new Command("l1", "set-details", LOOKUP,
                "Everything about one set: theme, size, versions and minifigs",
                "Set numbers look like 75192-1 (the -1 is optional). 'view sets' shows some.",
                (db, v) -> db.setDetails(v.get(0)),
                text("set number", "75192-1")));
        add(new Command("l2", "find-minifig", LOOKUP,
                "Minifigs whose name matches, with how many sets they are in",
                "Try part of a name, like 'Luke' or 'Batman'.",
                (db, v) -> db.minifigSearch(v.get(0)),
                text("minifig name", "Batman")));
        add(new Command("l3", "where-used", LOOKUP,
                "Sets that use a part, newest first",
                "Part numbers look like 3001. 'p1' or 'view parts' shows some.",
                (db, v) -> db.wherePartIsUsed(v.get(0)),
                text("part number", "3001")));
        add(new Command("l4", "part-relations", LOOKUP,
                "Prints, molds, alternates and pairs of a part",
                "Not every part has relationships. Try 3001 or 3626b.",
                (db, v) -> db.partRelationships(v.get(0)),
                text("part number", "3001")));

        // Sets
        add(new Command("s1", "largest-sets", SETS,
                "Largest set in each theme whose name matches",
                "Try part of a theme name, like 'Star' or 'City'. 't5' shows a theme's sub-themes.",
                (db, v) -> db.getLargestSetPerTheme(v.get(0)),
                text("theme name", "Star Wars")));
        add(new Command("s2", "category-no-minifigs", SETS,
                "Sets with a part from a matching category but no minifigs",
                "'view categories' lists the category names.",
                (db, v) -> db.getSetsWithCategoryNoMinifigs(v.get(0)),
                text("category name", "Technic")));
        add(new Command("s3", "most-versions", SETS,
                "Set with the most inventory versions in each theme", null,
                (db, v) -> db.setsWithMostInventoriesPerTheme()));
        add(new Command("s4", "sets-with-minifig", SETS,
                "Sets that include a matching minifig, with year and theme",
                "Try part of a name, like 'Luke'. 'l2' searches minifigs by name.",
                (db, v) -> db.setsWithMinifig(v.get(0)),
                text("minifig name", "Luke")));
        add(new Command("s5", "compare-sets", SETS,
                "Parts two sets share, and parts only one of them has",
                "Check both set numbers with 'l1'.",
                (db, v) -> db.compareSets(v.get(0), v.get(1)),
                text("first set", "6080-1"), text("second set", "10305-1")));
        add(new Command("s6", "sets-by-year", SETS,
                "Sets per year in a range, with average size and the biggest set",
                "The data covers 1949 onwards.",
                (db, v) -> db.setsByYearRange(toInt(v.get(0)), toInt(v.get(1))),
                number("from year", ArgType.YEAR, "1990", null), number("to year", ArgType.YEAR, "1999", null)));

        // Themes
        add(new Command("t1", "colorful-themes", THEMES,
                "Themes that use the widest variety of colors", null,
                (db, v) -> db.themesWithMostColors(toInt(v.get(0))),
                number("how many", ArgType.POSITIVE_INT, "5", "10")));
        add(new Command("t2", "standalone-themes", THEMES,
                "Themes with no parent theme and no sub-themes", null,
                (db, v) -> db.standaloneThemes(toInt(v.get(0))),
                number("how many", ArgType.POSITIVE_INT, "5", "10")));
        add(new Command("t3", "big-themes", THEMES,
                "Themes whose sets are bigger than the average set", null,
                (db, v) -> db.themesAboveAverageSetSize()));
        add(new Command("t4", "popular-themes", THEMES,
                "The theme with the most sets in each year", null,
                (db, v) -> db.mostPopularThemesByYear()));
        add(new Command("t5", "theme-tree", THEMES,
                "A theme and all of its sub-themes, with set counts",
                "Try part of a theme name, like 'Star' or 'Town'.",
                (db, v) -> db.themeTree(v.get(0)),
                text("theme name", "Star Wars")));

        // Parts
        add(new Command("p1", "common-parts", PARTS,
                "Parts that appear in the most sets (spares not counted)", null,
                (db, v) -> db.mostCommonParts(toInt(v.get(0))),
                number("how many", ArgType.POSITIVE_INT, "5", "10")));
        add(new Command("p2", "parent-parts", PARTS,
                "Parts that have variants but are not a variant of another part", null,
                (db, v) -> db.parentPartsButNotChildren()));

        // Minifigs
        add(new Command("m1", "minifigs-after", MINIFIGS,
                "Minifigs that appear in sets released after a year",
                "The newest sets are from the mid 2020s; try an earlier year.",
                (db, v) -> db.minifigsInSetsAfterYear(toInt(v.get(0))),
                number("year", ArgType.YEAR, "2020", null)));

        // Colors
        add(new Command("c1", "theme-colors", COLORS,
                "The most used color in each theme", null,
                (db, v) -> db.mostFrequentlyUsedColorByTheme()));
        add(new Command("c2", "long-lived-colors", COLORS,
                "Colors used over the longest span of years", null,
                (db, v) -> db.getColorLongestSpanofYears(toInt(v.get(0))),
                number("how many", ArgType.POSITIVE_INT, "5", "10")));
        add(new Command("c3", "color-decades", COLORS,
                "Top three colors and new colors in each decade", null,
                (db, v) -> db.colorTrendsByDecade()));

        // Elements and inventories
        add(new Command("e1", "unused-elements", INVENTORIES,
                "Elements (part + color) that are not in any inventory", null,
                (db, v) -> db.getUnusedElements()));
        add(new Command("i1", "element-inventories", INVENTORIES,
                "Inventories with an element that are not packed inside another set",
                "Element ids are numbers like 300121. 'view elements' shows some.",
                (db, v) -> db.getStandaloneInventoryWithoutElement(toInt(v.get(0))),
                number("element id", ArgType.POSITIVE_INT, "300121", null)));
        add(new Command("i2", "two-colors", INVENTORIES,
                "Sets that contain parts in both of two colors",
                "Color names must match exactly. 'vcol' lists them; quote names with spaces.",
                (db, v) -> db.getInventoryWithGivenColours(v.get(0), v.get(1)),
                text("first color", "Red"), text("second color", "Light Bluish Gray")));

        // Browse tables
        add(new Command("view", "view-table", BROWSE,
                "The first " + LEGOQueries.VIEW_LIMIT + " rows of a table (leave out the table to list them)", null,
                (db, v) -> viewTable(db, v.get(0)),
                optional("table", ArgType.TEXT, "sets")));
        add(new Command("vcol", "colors", BROWSE,
                "Every color, or the first n", null,
                (db, v) -> db.viewColors(v.get(0) == null ? 0 : toInt(v.get(0))),
                optional("n", ArgType.LIMIT, "10")));
        add(new Command("vcat", "categories", BROWSE,
                "Every part category, or the first n", null,
                (db, v) -> db.viewCategories(v.get(0) == null ? 0 : toInt(v.get(0))),
                optional("n", ArgType.LIMIT, "10")));

        // Database
        add(new Command("status", "table-counts", DATABASE,
                "Which tables are loaded and how many rows each has", null,
                (db, v) -> printStatus(db)));
        add(new Command("deleteall", "delete-all", DATABASE,
                "Delete all tables and data (asks first)", null,
                (db, v) -> {
                    if (confirm("This deletes ALL tables and data. Continue? (y/n) ")) {
                        db.deleteAll();
                    }
                }));
        add(new Command("repopulate", "reload", DATABASE,
                "Delete everything, recreate the tables and reload all data (asks first)", null,
                (db, v) -> {
                    if (confirm("This deletes everything and reloads all data (about a minute). Continue? (y/n) ")) {
                        db.repopulate();
                    }
                }));
    }

    /** Commands that work anywhere but are not queries, so they are not in the menu. */
    static final Map<String, String> GENERAL_COMMANDS = new LinkedHashMap<>();

    static {
        GENERAL_COMMANDS.put("menu", "Show the menu (or type a menu number)");
        GENERAL_COMMANDS.put("h [command]", "Help: an overview, 'h all' for every command, or 'h s1' for one");
        GENERAL_COMMANDS.put("export <file.csv>", "Save the full result of the last query as a CSV file");
        GENERAL_COMMANDS.put("plain", "Turn colors and box borders off or back on");
        GENERAL_COMMANDS.put("q", "Quit (exit and quit work too)");
    }

    // ---------------------------------------------------------------- program

    private static Scanner console;

    public static void main(String[] args) {
        for (String arg : args) {
            if (arg.equalsIgnoreCase("--plain")) {
                TablePrinter.setPlain(true);
            }
        }

        console = new Scanner(System.in);
        LEGOQueries db;
        try {
            System.out.println(TablePrinter.dim("Connecting to uranium..."));
            db = new LEGOQueries(console);
        } catch (java.io.IOException | SQLException e) {
            TablePrinter.error("Could not connect to the database: " + e.getMessage());
            TablePrinter.hint("Check auth.cfg, and that you are on the University VPN or a campus network.");
            return;
        }

        // Close the connection even when the user presses Ctrl+C.
        AtomicBoolean closed = new AtomicBoolean(false);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (closed.compareAndSet(false, true)) {
                db.shutdown();
                System.out.println();
                System.out.println("Connection closed. Goodbye!");
            }
        }));

        printBanner(db);
        runConsole(db, console);
        if (closed.compareAndSet(false, true)) {
            db.shutdown();
            System.out.println("Goodbye!");
        }
    }

    public static void runConsole(LEGOQueries db, Scanner input) {
        console = input;
        while (true) {
            System.out.print(TablePrinter.bold("db > "));
            if (!console.hasNextLine()) {
                System.out.println();
                return;
            }
            String line = console.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }

            List<String> tokens;
            try {
                tokens = convertToTokens(line);
            } catch (IllegalArgumentException e) {
                TablePrinter.error(e.getMessage());
                continue;
            }
            if (tokens.isEmpty()) {
                continue;
            }

            String word = tokens.get(0).toLowerCase(Locale.ROOT);
            List<String> args = tokens.subList(1, tokens.size());

            if (word.equals("q") || word.equals("quit") || word.equals("exit")) {
                return;
            } else if (word.equals("h") || word.equals("help") || word.equals("?")) {
                help(args);
            } else if (word.equals("menu") || word.equals("m")) {
                menu(db);
            } else if (word.matches("\\d+")) {
                openCategory(db, Integer.parseInt(word));
            } else if (word.equals("export")) {
                export(db, args);
            } else if (word.equals("plain")) {
                TablePrinter.setPlain(!TablePrinter.isPlain());
                System.out.println(TablePrinter.isPlain() ? "Plain output: colors and box borders are off."
                        : TablePrinter.green("Colors and box borders are on."));
            } else {
                Command command = find(word);
                if (command == null) {
                    unknown(word, args);
                } else {
                    run(db, command, args, false);
                }
            }
        }
    }

    // ---------------------------------------------------------------- running commands

    /** Runs a command, asking for any argument that was left out. */
    private static void run(LEGOQueries db, Command command, List<String> given, boolean askForAll) {
        List<String> values = new ArrayList<>();
        Arg[] spec = command.args;

        if (spec.length == 0 && !given.isEmpty()) {
            TablePrinter.error(command.code + " doesn't take any input. Usage: " + command.usage());
            return;
        }
        if (spec.length == 1 && spec[0].type == ArgType.TEXT && !given.isEmpty()) {
            values.add(String.join(" ", given)); // a single text argument may contain spaces
        } else {
            if (given.size() > spec.length) {
                TablePrinter.error("Too many inputs. Usage: " + command.usage()
                        + (spec.length > 1 ? "  (put names with spaces in quotes)" : ""));
                return;
            }
            for (int i = 0; i < given.size(); i++) {
                String problem = check(spec[i], given.get(i));
                if (problem != null) {
                    TablePrinter.error(problem + " Usage: " + command.usage());
                    return;
                }
                values.add(given.get(i).trim());
            }
        }

        for (int i = values.size(); i < spec.length; i++) {
            if (spec[i].optional && !askForAll) {
                values.add(null);
                continue;
            }
            String value = ask(spec[i]);
            if (value == null) {
                System.out.println(TablePrinter.dim("Cancelled."));
                return;
            }
            values.add(value.isEmpty() ? null : value);
        }

        db.clearLastRowCount();
        command.action.run(db, values);
        if (db.lastRowCount() == 0 && command.emptyHint != null) {
            TablePrinter.hint(command.emptyHint);
        }
    }

    /** Asks for one argument until it is valid. Returns null if the user cancels, "" to skip an optional one. */
    private static String ask(Arg arg) {
        while (true) {
            String prompt = "  " + capitalize(arg.name);
            if (arg.defaultValue != null) {
                prompt += " [" + arg.defaultValue + "]";
            } else if (arg.example != null) {
                prompt += TablePrinter.dim(" (e.g. " + arg.example + ")");
            }
            if (arg.optional) {
                prompt += TablePrinter.dim(" (Enter to skip)");
            }
            System.out.print(prompt + ": ");
            if (!console.hasNextLine()) {
                return null;
            }
            String value = console.nextLine().trim();
            if (value.length() > 1 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1);
            }
            if (value.isEmpty()) {
                if (arg.defaultValue != null) {
                    return arg.defaultValue;
                }
                if (arg.optional) {
                    return "";
                }
                return null;
            }
            String problem = check(arg, value);
            if (problem == null) {
                return value;
            }
            TablePrinter.error(problem);
        }
    }

    /** Returns what is wrong with a value, or null if it's fine. */
    private static String check(Arg arg, String value) {
        if (arg.type == ArgType.TEXT) {
            return value.trim().isEmpty() ? capitalize(arg.name) + " can't be empty." : null;
        }
        int number;
        try {
            number = Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return capitalize(arg.name) + " must be a whole number, not '" + value + "'.";
        }
        switch (arg.type) {
            case POSITIVE_INT:
                return number > 0 ? null : capitalize(arg.name) + " must be greater than zero.";
            case LIMIT:
                return number >= 0 ? null : capitalize(arg.name) + " can't be negative.";
            case YEAR:
                return number >= 1900 && number <= 2100 ? null : capitalize(arg.name) + " should be a year like 1999.";
            default:
                return null;
        }
    }

    private static boolean confirm(String question) {
        System.out.print(question);
        if (!console.hasNextLine()) {
            return false;
        }
        String answer = console.nextLine().trim().toLowerCase(Locale.ROOT);
        return answer.equals("y") || answer.equals("yes");
    }

    private static void export(LEGOQueries db, List<String> args) {
        if (args.size() != 1) {
            TablePrinter.error("Usage: export <file.csv>  (saves the last query's full result)");
            return;
        }
        String fileName = args.get(0);
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            fileName += ".csv";
        }
        if (new File(fileName).exists() && !confirm(fileName + " already exists. Replace it? (y/n) ")) {
            return;
        }
        db.exportLast(fileName);
    }

    private static void viewTable(LEGOQueries db, String tableName) {
        if (tableName == null) {
            listTables(db);
            return;
        }
        LEGOQueries.ViewTable table = LEGOQueries.findViewTable(tableName);
        if (table == null) {
            TablePrinter.error("There is no table called '" + tableName + "'.");
            TablePrinter.hint("Type 'view' to list the tables.");
            return;
        }
        db.viewTable(table);
    }

    private static void listTables(LEGOQueries db) {
        Map<String, Long> counts;
        try {
            counts = db.tableCounts();
        } catch (SQLException e) {
            TablePrinter.error("Could not list the tables: " + e.getMessage());
            return;
        }
        System.out.println();
        System.out.println(TablePrinter.cyan("Tables you can view") + TablePrinter.dim("  (type: view <table>)"));
        for (LEGOQueries.ViewTable table : LEGOQueries.VIEW_TABLES.values()) {
            Long count = counts.get(table.table);
            String rows = count == null ? "not loaded" : TablePrinter.plural(count, "row");
            System.out.println("  " + TablePrinter.bold(pad(table.label, 20)) + pad(rows, 18) + TablePrinter.dim(table.description));
        }
    }

    // ---------------------------------------------------------------- finding commands

    private static Command find(String word) {
        for (Command command : COMMANDS) {
            if (command.code.equals(word) || command.name.equals(word)) {
                return command;
            }
        }
        return null;
    }

    /** Explains an unknown command, suggesting the closest match. */
    private static void unknown(String word, List<String> args) {
        // "s 1" is probably s1
        if (!args.isEmpty()) {
            Command joined = find(word + args.get(0).toLowerCase(Locale.ROOT));
            if (joined != null) {
                TablePrinter.error("Unknown command '" + word + "'. Did you mean '" + joined.code + "' (no space)?");
                return;
            }
        }
        Command best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Command command : COMMANDS) {
            for (String candidate : new String[] {command.code, command.name}) {
                int distance = distance(word, candidate);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = command;
                }
            }
        }
        int allowed = word.length() <= 3 ? 1 : 2;
        if (best != null && bestDistance <= allowed) {
            TablePrinter.error("Unknown command '" + word + "'. Did you mean '" + best.code + "' ("
                    + best.name + ": " + best.summary.toLowerCase(Locale.ROOT) + ")?");
        } else {
            TablePrinter.error("Unknown command '" + word + "'.");
            TablePrinter.hint("Type 'menu' to pick from a list, or 'h' for help.");
        }
    }

    /** Edit distance between two words (how many letters to add, remove or change). */
    private static int distance(String a, String b) {
        int[] previous = new int[b.length() + 1];
        int[] current = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int change = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(Math.min(current[j - 1] + 1, previous[j] + 1), previous[j - 1] + change);
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        return previous[b.length()];
    }

    // ---------------------------------------------------------------- menu

    private static void menu(LEGOQueries db) {
        System.out.println();
        System.out.println(TablePrinter.cyan("Menu"));
        for (int i = 0; i < CATEGORIES.length; i++) {
            System.out.println("  " + TablePrinter.bold(String.format("%2d", i + 1)) + "  " + pad(CATEGORIES[i], 26)
                    + TablePrinter.dim(String.join(" ", codesIn(CATEGORIES[i]))));
        }
        System.out.print("Choose 1-" + CATEGORIES.length + TablePrinter.dim(" (Enter to go back)") + ": ");
        if (!console.hasNextLine()) {
            return;
        }
        String choice = console.nextLine().trim();
        if (choice.isEmpty()) {
            return;
        }
        try {
            openCategory(db, Integer.parseInt(choice));
        } catch (NumberFormatException e) {
            TablePrinter.error("Please type a number from 1 to " + CATEGORIES.length + ".");
        }
    }

    private static void openCategory(LEGOQueries db, int number) {
        if (number < 1 || number > CATEGORIES.length) {
            TablePrinter.error("There is no menu item " + number + ". Choose 1-" + CATEGORIES.length + ".");
            return;
        }
        String category = CATEGORIES[number - 1];
        List<Command> commands = commandsIn(category);
        System.out.println();
        System.out.println(TablePrinter.cyan(category));
        for (int i = 0; i < commands.size(); i++) {
            Command command = commands.get(i);
            System.out.println("  " + TablePrinter.bold(String.format("%2d", i + 1)) + "  "
                    + pad(command.summary, 70) + TablePrinter.dim(command.code));
        }
        System.out.print("Choose 1-" + commands.size() + TablePrinter.dim(" (Enter to go back)") + ": ");
        if (!console.hasNextLine()) {
            return;
        }
        String choice = console.nextLine().trim();
        if (choice.isEmpty()) {
            return;
        }
        int index;
        try {
            index = Integer.parseInt(choice);
        } catch (NumberFormatException e) {
            Command typed = find(choice.toLowerCase(Locale.ROOT));
            if (typed != null) {
                run(db, typed, new ArrayList<>(), true);
            } else {
                TablePrinter.error("Please type a number from 1 to " + commands.size() + ".");
            }
            return;
        }
        if (index < 1 || index > commands.size()) {
            TablePrinter.error("Please type a number from 1 to " + commands.size() + ".");
            return;
        }
        run(db, commands.get(index - 1), new ArrayList<>(), true);
        System.out.println(TablePrinter.dim("Tip: next time you can type '" + commands.get(index - 1).example()
                + "' directly. Type 'menu' for the menu."));
    }

    private static List<Command> commandsIn(String category) {
        List<Command> found = new ArrayList<>();
        for (Command command : COMMANDS) {
            if (command.category.equals(category)) {
                found.add(command);
            }
        }
        return found;
    }

    private static List<String> codesIn(String category) {
        List<String> codes = new ArrayList<>();
        for (Command command : commandsIn(category)) {
            codes.add(command.code);
        }
        return codes;
    }

    // ---------------------------------------------------------------- help and banner

    private static void help(List<String> args) {
        if (args.isEmpty()) {
            System.out.println();
            System.out.println(TablePrinter.cyan("LEGO database help"));
            System.out.println("Type a command with its input, like " + TablePrinter.bold("s1 \"Star Wars\"")
                    + ", or type " + TablePrinter.bold("menu") + " to pick from a list.");
            System.out.println("Leave out the input and you will be asked for it.");
            System.out.println();
            for (String category : CATEGORIES) {
                System.out.println("  " + pad(category, 26) + TablePrinter.dim(String.join("  ", codesIn(category))));
            }
            System.out.println();
            printGeneralCommands();
            System.out.println();
            System.out.println("Type " + TablePrinter.bold("h all") + " to list every command, or "
                    + TablePrinter.bold("h <command>") + " (e.g. h s1) for details.");
            return;
        }

        String word = args.get(0).toLowerCase(Locale.ROOT);
        if (word.equals("all")) {
            for (String category : CATEGORIES) {
                System.out.println();
                System.out.println(TablePrinter.cyan(category));
                for (Command command : commandsIn(category)) {
                    System.out.println("  " + TablePrinter.bold(pad(command.usage(), 34)) + command.summary);
                }
            }
            System.out.println();
            System.out.println(TablePrinter.cyan("Other commands"));
            printGeneralCommands();
            return;
        }

        Command command = find(word);
        if (command == null) {
            unknown(word, new ArrayList<>());
            return;
        }
        System.out.println();
        System.out.println(TablePrinter.cyan(command.code + " (" + command.name + ")") + "  " + command.summary);
        System.out.println("  " + pad("Usage:", 10) + TablePrinter.bold(command.usage()));
        for (Arg arg : command.args) {
            String note = arg.defaultValue != null ? "default " + arg.defaultValue
                    : arg.optional ? "optional" : "required";
            System.out.println("  " + pad("", 10) + pad(arg.name, 16) + TablePrinter.dim(describe(arg.type) + ", " + note));
        }
        System.out.println("  " + pad("Example:", 10) + command.example());
        System.out.println("  " + pad("Also:", 10) + command.name + " works the same as " + command.code);
        if (command.emptyHint != null) {
            System.out.println("  " + pad("Tip:", 10) + command.emptyHint);
        }
    }

    private static String describe(ArgType type) {
        switch (type) {
            case TEXT: return "text";
            case YEAR: return "a year";
            case POSITIVE_INT: return "a number above 0";
            case LIMIT: return "a number (0 = all)";
            default: return "a number";
        }
    }

    private static void printGeneralCommands() {
        for (Map.Entry<String, String> entry : GENERAL_COMMANDS.entrySet()) {
            System.out.println("  " + TablePrinter.bold(pad(entry.getKey(), 34)) + entry.getValue());
        }
    }

    private static void printBanner(LEGOQueries db) {
        System.out.println();
        System.out.println(TablePrinter.cyan("LEGO Kit Database"));
        System.out.println("Connected to uranium as " + TablePrinter.bold(db.user()) + " (schema " + db.schema() + ").");
        try {
            Map<String, Long> counts = db.tableCounts();
            long rows = 0;
            for (long count : counts.values()) {
                rows += count;
            }
            int expected = LEGOQueries.VIEW_TABLES.size();
            if (counts.size() == expected) {
                System.out.println(TablePrinter.green("All " + expected + " tables are loaded")
                        + " (" + TablePrinter.plural(rows, "row") + "). Type 'status' for details.");
            } else if (counts.isEmpty()) {
                System.out.println("The tables are not loaded yet.");
                TablePrinter.hint("Type 'repopulate' to load the data (about a minute).");
            } else {
                System.out.println(counts.size() + " of " + expected + " tables are loaded.");
                TablePrinter.hint("Type 'repopulate' to reload everything.");
            }
        } catch (SQLException e) {
            TablePrinter.error("Could not check the tables: " + e.getMessage());
        }
        System.out.println();
        System.out.println("Type " + TablePrinter.bold("menu") + " to pick a query from a list, "
                + TablePrinter.bold("h") + " for help, or " + TablePrinter.bold("q") + " to quit.");
    }

    private static void printStatus(LEGOQueries db) {
        listTables(db);
    }

    // ---------------------------------------------------------------- text helpers

    /** Splits a line into words, keeping "quoted text" together. */
    private static List<String> convertToTokens(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder token = new StringBuilder();
        boolean inQuotes = false;
        boolean tokenStarted = false;

        for (int i = 0; i < line.length(); i++) {
            char current = line.charAt(i);
            if (current == '"') {
                inQuotes = !inQuotes;
                tokenStarted = true;
            } else if (Character.isWhitespace(current) && !inQuotes) {
                if (tokenStarted) {
                    tokens.add(token.toString());
                    token.setLength(0);
                    tokenStarted = false;
                }
            } else {
                token.append(current);
                tokenStarted = true;
            }
        }

        if (inQuotes) {
            throw new IllegalArgumentException("A quotation mark is missing its closing \".");
        }
        if (tokenStarted) {
            tokens.add(token.toString());
        }
        return tokens;
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String pad(String text, int width) {
        return text.length() >= width ? text + " " : text + " ".repeat(width - text.length());
    }
}

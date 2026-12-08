import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class ConsoleUI {

    public static void main(String[] args) {
        try (Scanner console = new Scanner(System.in)) {
            LEGOQueries db;
            try {
                db = new LEGOQueries(console);
            } catch (java.io.IOException | java.sql.SQLException e) {
                System.out.println("Could not connect to the database: " + e.getMessage());
                return;
            }
            runConsole(db, console);
            db.shutdown();
        }
        System.out.println("Exiting...");
    }

    public static void runConsole(LEGOQueries db, Scanner console) {
        System.out.println("Welcome! Type h for help.");
        while (true) {
            System.out.print("db > ");
            if (!console.hasNextLine()) {
                break;
            }

            String line = console.nextLine().trim();
            if (line.isEmpty()) {
                continue;
            }

            List<String> tokens;
            try {
                tokens = convertToTokens(line);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
                continue;
            }

            String command = tokens.get(0);
            List<String> args = tokens.subList(1, tokens.size());

            if (command.equals("q")) {
                break;
            }

            try {
                switch (command) {
                    case "h":
                        requireCount(args, 0, "Usage: h");
                        printHelp();
                        break;
                    case "s1":
                        db.getLargestSetPerTheme(requireText(args, "Usage: s1 <theme name>"));
                        break;
                    case "s2":
                        db.getSetsWithCategoryNoMinifigs(requireText(args, "Usage: s2 <category name>"));
                        break;
                    case "s3":
                        requireCount(args, 0, "Usage: s3");
                        db.setsWithMostInventoriesPerTheme();
                        break;
                    case "s4":
                        db.setsWithMinifig(requireText(args, "Usage: s4 <minifig name>"));
                        break;
                    case "e1":
                        requireCount(args, 0, "Usage: e1");
                        db.getUnusedElements();
                        break;
                    case "t1":
                        db.themesWithMostColors(requirePositiveInt(args, "Usage: t1 <n>"));
                        break;
                    case "t2":
                        db.standaloneThemes(requirePositiveInt(args, "Usage: t2 <n>"));
                        break;
                    case "t3":
                        requireCount(args, 0, "Usage: t3");
                        db.themesAboveAverageSetSize();
                        break;
                    case "t4":
                        requireCount(args, 0, "Usage: t4");
                        db.mostPopularThemesByYear();
                        break;
                    case "m1":
                        db.minifigsInSetsAfterYear(requireInt(args, "Usage: m1 <year>"));
                        break;
                    case "p1":
                        db.mostCommonParts(requirePositiveInt(args, "Usage: p1 <n>"));
                        break;
                    case "p2":
                        requireCount(args, 0, "Usage: p2");
                        db.parentPartsButNotChildren();
                        break;
                    case "c1":
                        requireCount(args, 0, "Usage: c1");
                        db.mostFrequentlyUsedColorByTheme();
                        break;
                    case "c2":
                        db.getColorLongestSpanofYears(requirePositiveInt(args, "Usage: c2 <n>"));
                        break;
                    case "i1":
                        db.getStandaloneInventoryWithoutElement(
                                requirePositiveInt(args, "Usage: i1 <element id>"));
                        break;
                    case "i2":
                        requireCount(args, 2, "Usage: i2 <color 1> <color 2>");
                        db.getInventoryWithGivenColours(args.get(0), args.get(1));
                        break;
                    case "vCol":
                        db.viewColors(requireOptionalLimit(args, "Usage: vCol [n]"));
                        break;
                    case "vCat":
                        db.viewCategories(requireOptionalLimit(args, "Usage: vCat [n]"));
                        break;
                    case "deleteall":
                        requireCount(args, 0, "Usage: deleteall");
                        if (confirm(console, "This deletes ALL tables and data. Continue? (y/n) ")) {
                            db.deleteAll();
                        }
                        break;
                    case "repopulate":
                        requireCount(args, 0, "Usage: repopulate");
                        if (confirm(console, "This deletes everything and reloads all data (several minutes). Continue? (y/n) ")) {
                            db.repopulate();
                        }
                        break;
                    default:
                        System.out.println("Unknown command. Type h for help.");
                }
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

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
            throw new IllegalArgumentException("Unclosed quotation mark.");
        }
        if (tokenStarted) {
            tokens.add(token.toString());
        }
        return tokens;
    }

    private static String requireText(List<String> args, String usage) {
        if (args.isEmpty()) {
            throw new IllegalArgumentException(usage);
        }
        return String.join(" ", args);
    }

    private static int requireInt(List<String> args, String usage) {
        requireCount(args, 1, usage);
        try {
            return Integer.parseInt(args.get(0));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected a whole number. " + usage);
        }
    }

    private static int requirePositiveInt(List<String> args, String usage) {
        int value = requireInt(args, usage);
        if (value <= 0) {
            throw new IllegalArgumentException("Value must be greater than zero. " + usage);
        }
        return value;
    }

    private static int requireOptionalLimit(List<String> args, String usage) {
        if (args.isEmpty()) {
            return 0;
        }
        int value = requireInt(args, usage);
        if (value < 0) {
            throw new IllegalArgumentException("Limit cannot be negative. " + usage);
        }
        return value;
    }

    /** Asks a yes/no question; only "y" or "yes" counts as yes. */
    private static boolean confirm(Scanner console, String question) {
        System.out.print(question);
        if (!console.hasNextLine()) {
            return false;
        }
        String answer = console.nextLine().trim().toLowerCase();
        return answer.equals("y") || answer.equals("yes");
    }

    private static void requireCount(List<String> args, int expected, String usage) {
        if (args.size() != expected) {
            throw new IllegalArgumentException(usage);
        }
    }

    private static void printHelp() {
        System.out.println("LEGO database queries");
        System.out.println("Sets:");
        System.out.println("  s1 <theme name>   Largest sets in each matching theme");
        System.out.println("  s2 <category>     Sets with a matching part category and no minifigs");
        System.out.println("  s3                Sets with the most inventories per theme");
        System.out.println("  s4 <minifig name> Sets containing a matching minifig");
        System.out.println("Elements:");
        System.out.println("  e1                Elements not used in any inventory");
        System.out.println("Themes:");
        System.out.println("  t1 <n>            Top n themes that use the widest variety of colors across their parts");
        System.out.println("  t2 <n>            Standalone themes (no parent or child)");
        System.out.println("  t3                Themes whose average set size (in parts) is larger than the average size of all sets");
        System.out.println("  t4                Most popular theme(s) by year");
        System.out.println("Minifigs:");
        System.out.println("  m1 <year>         Minifigs included in sets after the specified year");
        System.out.println("Parts:");
        System.out.println("  p1 <n>            Top n parts that appear in the most different sets (spare parts are not counted)");
        System.out.println("  p2                Show all parts that are parents but are not children of any parts");
        System.out.println("Colors:");
        System.out.println("  c1                Most frequently used color per theme");
        System.out.println("  c2 <n>            Gets colours that were used for the longest span of years and limits the result based on the user's input");
        System.out.println("Inventories:");
        System.out.println("  i1 <element id>   Inventories that contain an element which has no entries in the set inventory");
        System.out.println("  i2 <color 1> <color 2>  Sets containing both colors (put each color in double quotes if it contains spaces)");
        System.out.println("Lookup tables:");
        System.out.println("  vCol [n]          View colors; omit n or use 0 for all");
        System.out.println("  vCat [n]          View part categories; omit n or use 0 for all");
        System.out.println("Database:");
        System.out.println("  deleteall         Delete all tables and data");
        System.out.println("  repopulate        Delete everything, recreate the tables and reload all data");
        System.out.println("Other:");
        System.out.println("  h                 Show this help");
        System.out.println("  q                 Exit");
        System.out.println("For names containing spaces, use quotes, e.g. s1 \"Star Wars\".");
    }
}

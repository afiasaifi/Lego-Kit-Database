import java.io.IOException;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Every query the console can run. The connection uses the login in auth.cfg
 * (see DatabaseSetup.connect), and every table name is prefixed with the schema
 * that login owns, so the queries read the same tables DatabaseSetup creates.
 *
 * Results are printed as columns with headings, PAGE_SIZE rows at a time.
 */
public class LEGOQueries {
    private static final int PAGE_SIZE = 20;
    private static final int MAX_CELL_WIDTH = 50;

    private final Connection connection;
    private final String schema;
    private final Scanner input; // used to ask "more?" between pages; null means no paging

    public LEGOQueries(Scanner input) throws IOException, SQLException {
        this.input = input;
        this.connection = DatabaseSetup.connect();
        this.schema = DatabaseSetup.schemaOf(connection);
        System.out.println("Connected to the database (schema " + schema + ").");
    }

    public void shutdown() {
        try {
            connection.close();
        } catch (SQLException e) {
            System.out.println("Could not close the connection: " + e.getMessage());
        }
    }

    // ----------------------Database management--------------------------

    /** Drops every table and all data. */
    public void deleteAll() {
        try {
            new DatabaseSetup(connection).deleteAll();
        } catch (SQLException e) {
            System.out.println("Delete failed: " + e.getMessage());
        }
    }

    /** Drops everything, recreates the tables and reloads every CSV in cleaned/. */
    public void repopulate() {
        try {
            new DatabaseSetup(connection).repopulate();
        } catch (SQLException | IOException e) {
            System.out.println("Repopulate failed: " + e.getMessage());
        }
    }

    // ----------------------Queries on Sets--------------------------

    /** Query s1: largest sets in each theme whose name matches the input. Ties are all returned. */
    public void getLargestSetPerTheme(String themeName) {
        String sql = """
                WITH themeSizes AS (
                    SELECT t.id AS themeId, t.name AS themeName, s.set_num, s.name AS setName, s.num_parts
                    FROM sets s
                    JOIN theme t ON t.id = s.theme_id
                    WHERE t.name LIKE ?
                ),
                maxSizes AS (
                    SELECT themeId, MAX(num_parts) AS maxParts
                    FROM themeSizes
                    GROUP BY themeId
                )
                SELECT ts.themeName, ts.set_num, ts.setName, ts.num_parts
                FROM themeSizes ts
                JOIN maxSizes ms ON ts.themeId = ms.themeId AND ts.num_parts = ms.maxParts
                ORDER BY ts.themeName, ts.set_num;
                """;
        run("Largest sets in themes matching '" + themeName + "'", sql, params("%" + themeName + "%"),
                "Theme", "Set Number", "Set Name", "Parts");
    }

    /** Query s2: sets that contain a part from a matching category but have no minifigs. */
    public void getSetsWithCategoryNoMinifigs(String categoryName) {
        String sql = """
                SELECT s.set_num, s.name, s.year
                FROM sets s
                WHERE s.set_num IN (
                    SELECT i.set_num
                    FROM inventories i
                    JOIN inventory_parts ip ON ip.inventory_id = i.id
                    JOIN parts p ON p.part_num = ip.part_num
                    JOIN part_categories pc ON pc.id = p.part_cat_id
                    WHERE pc.name LIKE ?
                )
                AND NOT EXISTS (
                    SELECT 1
                    FROM inventories i
                    JOIN inventory_minifig im ON im.inventory_id = i.id
                    WHERE i.set_num = s.set_num
                )
                ORDER BY s.year, s.set_num;
                """;
        run("Sets with a part from categories matching '" + categoryName + "' and no minifigs", sql,
                params("%" + categoryName + "%"), "Set Number", "Set Name", "Year");
    }

    /** Query s3: the set with the most inventories (versions) in each theme. */
    public void setsWithMostInventoriesPerTheme() {
        String sql = """
                WITH inventoryCountPerSet AS (
                    SELECT sets.set_num, sets.name AS setName, sets.theme_id,
                           COUNT(inventories.id) AS invCount
                    FROM sets
                    LEFT JOIN inventories ON inventories.set_num = sets.set_num
                    GROUP BY sets.set_num, sets.name, sets.theme_id
                ),
                maxCountPerTheme AS (
                    SELECT theme_id, MAX(invCount) AS maxCount
                    FROM inventoryCountPerSet
                    GROUP BY theme_id
                )
                SELECT theme.name AS themeName, theme.parent_id,
                       MIN(i.setName) AS setName, m.maxCount
                FROM theme
                JOIN maxCountPerTheme m ON theme.id = m.theme_id
                JOIN inventoryCountPerSet i ON i.theme_id = m.theme_id AND i.invCount = m.maxCount
                GROUP BY theme.id, theme.name, theme.parent_id, m.maxCount
                ORDER BY m.maxCount DESC, theme.name;
                """;
        run("Set with the most inventories in each theme", sql, params(),
                "Theme", "Parent Theme ID", "Set", "Inventories");
    }

    /** Query s4: sets that include a minifig whose name matches the input, with the set's year and theme. */
    public void setsWithMinifig(String minifigName) {
        String sql = """
                SELECT DISTINCT miniFig.name AS figName, miniFig.fig_num,
                       sets.name AS setName, sets.set_num, sets.year, theme.name AS themeName
                FROM miniFig
                JOIN inventory_minifig ON inventory_minifig.fig_num = miniFig.fig_num
                JOIN inventories ON inventories.id = inventory_minifig.inventory_id
                JOIN sets ON sets.set_num = inventories.set_num
                LEFT JOIN theme ON theme.id = sets.theme_id
                WHERE miniFig.name LIKE ?
                ORDER BY sets.year, sets.set_num;
                """;
        run("Sets that include a minifig matching '" + minifigName + "'", sql, params("%" + minifigName + "%"),
                "Minifig", "Minifig Number", "Set", "Set Number", "Year", "Theme");
    }

    // ----------------------Queries on Elements--------------------------

    /** Query e1: elements (part + color combinations) not used in any inventory. */
    public void getUnusedElements() {
        String sql = """
                SELECT e.element_id, e.part_num, p.name AS partName, c.name AS colorName
                FROM elements e
                LEFT JOIN parts p ON p.part_num = e.part_num
                LEFT JOIN colors c ON c.id = e.color_id
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM inventory_parts ip
                    WHERE ip.part_num = e.part_num AND ip.color_id = e.color_id
                )
                ORDER BY e.element_id;
                """;
        run("Elements not used in any inventory", sql, params(),
                "Element ID", "Part Number", "Part", "Color");
    }

    // ----------------------Queries on Themes--------------------------

    /** Query t1: top n themes that use the widest variety of colors across their parts. */
    public void themesWithMostColors(int limit) {
        String sql = """
                SELECT TOP (?) theme.id, theme.name, theme.parent_id,
                       COUNT(DISTINCT inventory_parts.color_id) AS colorCount
                FROM theme
                LEFT JOIN sets ON theme.id = sets.theme_id
                LEFT JOIN inventories ON sets.set_num = inventories.set_num
                LEFT JOIN inventory_parts ON inventories.id = inventory_parts.inventory_id
                GROUP BY theme.id, theme.name, theme.parent_id
                ORDER BY colorCount DESC, theme.name;
                """;
        run("Top " + limit + " themes with the widest variety of colors", sql, params(limit),
                "Theme ID", "Theme", "Parent Theme ID", "Distinct Colors");
    }

    /** Query t2: standalone themes with no parent and no child. */
    public void standaloneThemes(int limit) {
        String sql = """
                SELECT TOP (?) t1.id, t1.name
                FROM theme t1
                WHERE t1.parent_id IS NULL
                AND NOT EXISTS (
                    SELECT 1
                    FROM theme child
                    WHERE child.parent_id = t1.id
                )
                ORDER BY t1.name;
                """;
        run("Standalone themes (no parent and no child)", sql, params(limit), "Theme ID", "Theme");
    }

    /** Query t3: themes whose average set size (in parts) is larger than the average size of all sets. */
    public void themesAboveAverageSetSize() {
        String sql = """
                WITH themeAverages AS (
                    SELECT theme.id, theme.name AS themeName,
                           COUNT(sets.set_num) AS setCount,
                           AVG(CAST(sets.num_parts AS FLOAT)) AS avgParts
                    FROM theme
                    JOIN sets ON sets.theme_id = theme.id
                    GROUP BY theme.id, theme.name
                )
                SELECT themeName, setCount, avgParts
                FROM themeAverages
                WHERE avgParts > (SELECT AVG(CAST(num_parts AS FLOAT)) FROM sets)
                ORDER BY avgParts DESC;
                """;
        run("Themes with a larger average set size than the overall average", sql, params(),
                "Theme", "Sets", "Average Parts");
    }

    /** Query t4: the theme(s) with the most sets in each year. */
    public void mostPopularThemesByYear() {
        String sql = """
                SELECT s.year, t.name, COUNT(*) AS total_sets
                FROM theme t
                JOIN sets s ON t.id = s.theme_id
                GROUP BY t.name, s.year
                HAVING COUNT(*) = (
                    SELECT MAX(theme_count)
                    FROM (
                        SELECT COUNT(*) AS theme_count
                        FROM sets s2
                        WHERE s2.year = s.year
                        GROUP BY s2.theme_id
                    ) AS yearly_counts
                )
                ORDER BY s.year ASC, total_sets DESC;
                """;
        run("Most popular themes by year", sql, params(), "Year", "Theme", "Sets");
    }

    // ----------------------Queries on Minifigs--------------------------

    /** Query m1: minifigs included in sets released after the given year. */
    public void minifigsInSetsAfterYear(int year) {
        String sql = """
                SELECT miniFig.fig_num, miniFig.name
                FROM miniFig
                WHERE miniFig.fig_num IN (
                    SELECT imf.fig_num
                    FROM inventory_minifig imf
                    JOIN inventories i ON i.id = imf.inventory_id
                    JOIN sets ON sets.set_num = i.set_num
                    WHERE sets.year > ?
                )
                ORDER BY miniFig.name;
                """;
        run("Minifigs included in sets after " + year, sql, params(year), "Minifig Number", "Minifig");
    }

    // ----------------------Queries on Parts--------------------------

    /** Query p1: top n parts that appear in the most different sets (spare parts are not counted). */
    public void mostCommonParts(int limit) {
        String sql = """
                SELECT TOP (?) parts.part_num, parts.name AS partName,
                       part_categories.name AS categoryName,
                       COUNT(DISTINCT inventories.set_num) AS setCount
                FROM parts
                JOIN inventory_parts ON inventory_parts.part_num = parts.part_num
                JOIN inventories ON inventories.id = inventory_parts.inventory_id
                LEFT JOIN part_categories ON part_categories.id = parts.part_cat_id
                WHERE inventory_parts.is_spare = 0
                GROUP BY parts.part_num, parts.name, part_categories.name
                ORDER BY setCount DESC;
                """;
        run("Top " + limit + " parts used in the most sets", sql, params(limit),
                "Part Number", "Part", "Category", "Sets");
    }

    /** Query p2: parts that are parents but are not children of any part. */
    public void parentPartsButNotChildren() {
        String sql = """
                SELECT parts.part_num, parts.name
                FROM parts
                WHERE parts.part_num IN (SELECT parent_part_num FROM part_relationships)
                AND NOT EXISTS (
                    SELECT 1
                    FROM part_relationships pr
                    WHERE pr.child_part_num = parts.part_num
                )
                ORDER BY parts.part_num;
                """;
        run("Parts that are parents but not children of any part", sql, params(), "Part Number", "Part");
    }

    // ----------------------Queries on Colors--------------------------

    /** Query c1: the most frequently used color for each theme. */
    public void mostFrequentlyUsedColorByTheme() {
        String sql = """
                SELECT t.name AS theme_name, c.name AS color_name, SUM(ip.quantity) AS total_quantity
                FROM theme t
                JOIN sets s ON t.id = s.theme_id
                JOIN inventories i ON s.set_num = i.set_num
                JOIN inventory_parts ip ON i.id = ip.inventory_id
                JOIN colors c ON ip.color_id = c.id
                GROUP BY t.id, t.name, c.id, c.name
                HAVING SUM(ip.quantity) = (
                    SELECT MAX(theme_totals.total)
                    FROM (
                        SELECT SUM(ip2.quantity) AS total
                        FROM inventory_parts ip2
                        JOIN inventories i2 ON ip2.inventory_id = i2.id
                        JOIN sets s2 ON i2.set_num = s2.set_num
                        WHERE s2.theme_id = t.id
                        GROUP BY ip2.color_id
                    ) AS theme_totals
                )
                ORDER BY theme_name;
                """;
        run("Most frequently used color in each theme", sql, params(), "Theme", "Color", "Total Pieces");
    }

    /** Query c2: the n colors used over the longest span of years. */
    public void getColorLongestSpanofYears(int numC) {
        String sql = """
                SELECT TOP (?) c.name AS color,
                       MIN(s.year) AS first_year,
                       MAX(s.year) AS last_year,
                       MAX(s.year) - MIN(s.year) AS years_in_use,
                       COUNT(DISTINCT s.set_num) AS sets_using_color
                FROM inventory_parts ip
                JOIN inventories i ON ip.inventory_id = i.id
                JOIN sets s ON i.set_num = s.set_num
                JOIN colors c ON ip.color_id = c.id
                WHERE i.version = 1
                AND c.name NOT IN ('Unknown', '[No Color]')
                GROUP BY c.id, c.name
                ORDER BY years_in_use DESC, sets_using_color DESC;
                """;
        run("The " + numC + " colors used over the longest span of years", sql, params(numC),
                "Color", "First Year", "Last Year", "Years in Use", "Sets");
    }

    // ----------------------Queries on Inventories--------------------------

    /** Query i1: inventories that contain the given element and are not listed in inventory_sets. */
    public void getStandaloneInventoryWithoutElement(int elementId) {
        String sql = """
                SELECT DISTINCT inventories.id, inventories.version, inventories.set_num
                FROM inventories
                JOIN inventory_parts ip ON inventories.id = ip.inventory_id
                JOIN elements ON ip.part_num = elements.part_num AND ip.color_id = elements.color_id
                WHERE elements.element_id = ?
                AND NOT EXISTS (
                    SELECT 1
                    FROM inventory_sets
                    WHERE inventory_sets.inventory_id = inventories.id
                )
                ORDER BY inventories.id;
                """;
        run("Inventories with element " + elementId + " that are not in inventory_sets", sql, params(elementId),
                "Inventory ID", "Version", "Set Number");
    }

    /** Query i2: sets whose inventories contain both given colors. */
    public void getInventoryWithGivenColours(String color1, String color2) {
        String sql = """
                SELECT s.set_num, s.name
                FROM sets s
                JOIN inventories i ON s.set_num = i.set_num
                JOIN inventory_parts ip ON i.id = ip.inventory_id
                JOIN colors c ON ip.color_id = c.id
                WHERE c.name = ?
                INTERSECT
                SELECT s.set_num, s.name
                FROM sets s
                JOIN inventories i ON s.set_num = i.set_num
                JOIN inventory_parts ip ON i.id = ip.inventory_id
                JOIN colors c ON ip.color_id = c.id
                WHERE c.name = ?
                ORDER BY set_num;
                """;
        run("Sets that contain both " + color1 + " and " + color2, sql, params(color1, color2),
                "Set Number", "Set Name");
    }

    // ---------------------Queries for Lookup Tables----------------------------------

    /** View colors. A limit of 0 shows every color. */
    public void viewColors(int limit) {
        String columns = "id, name, rgb, is_trans, num_parts, num_sets FROM colors ORDER BY id";
        String sql = limit == 0 ? "SELECT " + columns : "SELECT TOP (?) " + columns;
        run("Colors", sql, limit == 0 ? params() : params(limit),
                "ID", "Color", "RGB", "Transparent", "Parts", "Sets");
    }

    /** View part categories. A limit of 0 shows every category. */
    public void viewCategories(int limit) {
        String columns = "id, name FROM part_categories ORDER BY id";
        String sql = limit == 0 ? "SELECT " + columns : "SELECT TOP (?) " + columns;
        run("Part categories", sql, limit == 0 ? params() : params(limit), "ID", "Category");
    }

    // ---------------------Running queries and printing results----------------------------------

    private static Object[] params(Object... values) {
        return values;
    }

    /**
     * Runs a query with the given parameters (always through a PreparedStatement,
     * so user input can't change the SQL) and prints the result as a table.
     */
    private void run(String title, String sql, Object[] parameters, String... headings) {
        try (PreparedStatement statement = connection.prepareStatement(DatabaseSetup.qualify(sql, schema))) {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                printTable(title, resultSet, headings);
            }
        } catch (SQLException e) {
            System.out.println("Query failed: " + e.getMessage());
            System.out.println("If the tables were deleted, run 'repopulate' first.");
        }
    }

    /** Prints a result set in columns, PAGE_SIZE rows per page, with the headings above each page. */
    private void printTable(String title, ResultSet resultSet, String... headings) throws SQLException {
        ResultSetMetaData metaData = resultSet.getMetaData();
        int columnCount = metaData.getColumnCount();
        String[] header = new String[columnCount];
        for (int c = 0; c < columnCount; c++) {
            header[c] = c < headings.length ? headings[c] : metaData.getColumnLabel(c + 1);
        }

        System.out.println();
        System.out.println(title);

        List<String[]> page = new ArrayList<>();
        int total = 0;
        boolean hasRow = resultSet.next();
        while (hasRow) {
            String[] row = new String[columnCount];
            for (int c = 0; c < columnCount; c++) {
                row[c] = formatValue(resultSet.getObject(c + 1));
            }
            page.add(row);
            total++;
            hasRow = resultSet.next();

            if (page.size() == PAGE_SIZE && hasRow) {
                printPage(header, page);
                page.clear();
                if (!askForMore(total)) {
                    System.out.println("Stopped after " + total + " rows.");
                    return;
                }
            }
        }
        if (!page.isEmpty() || total == 0) {
            printPage(header, page);
        }
        System.out.println(total == 0 ? "No results." : total + (total == 1 ? " row." : " rows."));
    }

    private static String formatValue(Object value) {
        String text;
        if (value == null) {
            text = "-";
        } else if (value instanceof Boolean) {
            text = (Boolean) value ? "yes" : "no";
        } else if (value instanceof Double || value instanceof Float) {
            text = String.format("%.1f", ((Number) value).doubleValue());
        } else {
            text = value.toString();
        }
        if (text.length() > MAX_CELL_WIDTH) {
            text = text.substring(0, MAX_CELL_WIDTH - 3) + "...";
        }
        return text;
    }

    private static void printPage(String[] header, List<String[]> rows) {
        int[] widths = new int[header.length];
        for (int c = 0; c < header.length; c++) {
            widths[c] = header[c].length();
            for (String[] row : rows) {
                widths[c] = Math.max(widths[c], row[c].length());
            }
        }

        StringBuilder line = new StringBuilder();
        StringBuilder rule = new StringBuilder();
        for (int c = 0; c < header.length; c++) {
            line.append(pad(header[c], widths[c]));
            rule.append("-".repeat(widths[c]));
            if (c < header.length - 1) {
                line.append(" | ");
                rule.append("-+-");
            }
        }
        System.out.println(line.toString().stripTrailing());
        System.out.println(rule);

        for (String[] row : rows) {
            line.setLength(0);
            for (int c = 0; c < row.length; c++) {
                line.append(pad(row[c], widths[c]));
                if (c < row.length - 1) {
                    line.append(" | ");
                }
            }
            System.out.println(line.toString().stripTrailing());
        }
    }

    private static String pad(String text, int width) {
        return text + " ".repeat(width - text.length());
    }

    /** Asks whether to show the next page. Returns false if the user types q or input ends. */
    private boolean askForMore(int shown) {
        if (input == null) {
            return true;
        }
        System.out.print("-- " + shown + " rows shown. Press Enter for more, or q to stop: ");
        if (!input.hasNextLine()) {
            System.out.println();
            return false;
        }
        return !input.nextLine().trim().equalsIgnoreCase("q");
    }
}

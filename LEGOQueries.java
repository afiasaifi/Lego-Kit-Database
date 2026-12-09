import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/**
 * Every query the console can run. The connection uses the login in auth.cfg
 * (see DatabaseSetup.connect), and every table name is prefixed with the schema
 * that login owns, so the queries read the same tables DatabaseSetup creates.
 *
 * Results are printed by TablePrinter as tables with headings, a page at a time.
 */
public class LEGOQueries {
    /** How many rows the "view" lookups show. */
    public static final int VIEW_LIMIT = 15;

    private final Connection connection;
    private final String schema;
    private final String user;
    private final Scanner input; // used for paging; null prints every row

    // The last query that ran, so "export" can save its full result.
    private String lastTitle;
    private String lastSql;
    private Object[] lastParameters;
    private String[] lastHeadings;
    private int lastRowCount = -1;

    public LEGOQueries(Scanner input) throws IOException, SQLException {
        this.input = input;
        this.connection = DatabaseSetup.connect();
        this.schema = DatabaseSetup.schemaOf(connection);
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT USER_NAME()")) {
            result.next();
            this.user = result.getString(1);
        }
    }

    public String user() {
        return user;
    }

    public String schema() {
        return schema;
    }

    /** Rows returned by the last query, or -1 if it failed or none has run. */
    public int lastRowCount() {
        return lastRowCount;
    }

    public void clearLastRowCount() {
        lastRowCount = -1;
    }

    public void shutdown() {
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            TablePrinter.error("Could not close the connection: " + e.getMessage());
        }
    }

    // ----------------------Database management--------------------------

    /** Drops every table and all data. */
    public void deleteAll() {
        try {
            new DatabaseSetup(connection).deleteAll();
        } catch (SQLException e) {
            TablePrinter.error("Delete failed: " + e.getMessage());
        }
    }

    /** Drops everything, recreates the tables and reloads every CSV in cleaned/. */
    public void repopulate() {
        try {
            new DatabaseSetup(connection).repopulate();
        } catch (SQLException | IOException e) {
            TablePrinter.error("Repopulate failed: " + e.getMessage());
        }
    }

    /**
     * Row counts of the LEGO tables in this schema, in load order. A table that
     * doesn't exist is missing from the map.
     */
    public Map<String, Long> tableCounts() throws SQLException {
        Map<String, Long> found = new LinkedHashMap<>();
        String sql = "SELECT t.name, SUM(p.rows) FROM sys.tables t "
                + "JOIN sys.partitions p ON p.object_id = t.object_id AND p.index_id IN (0, 1) "
                + "WHERE t.schema_id = SCHEMA_ID(?) GROUP BY t.name";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    found.put(result.getString(1).toLowerCase(), result.getLong(2));
                }
            }
        }
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ViewTable table : VIEW_TABLES.values()) {
            Long count = found.get(table.table.toLowerCase());
            if (count != null) {
                counts.put(table.table, count);
            }
        }
        return counts;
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


    // ----------------------Lookups--------------------------

    /** Set numbers in the data end in a version suffix like -1; accept "75192" as well as "75192-1". */
    private static Object[] setNumberParams(String setNumber) {
        String trimmed = setNumber.trim();
        return params(trimmed, trimmed.contains("-") ? trimmed : trimmed + "-1");
    }

    /** Query l1: everything about one set: theme path, size, versions and minifigs. */
    public void setDetails(String setNumber) {
        Object[] numbers = setNumberParams(setNumber);
        String sql = """
                WITH themePath AS (
                    SELECT t.id, t.parent_id, CAST(t.name AS VARCHAR(MAX)) AS path
                    FROM theme t
                    JOIN sets s ON s.theme_id = t.id
                    WHERE s.set_num IN (?, ?)
                    UNION ALL
                    SELECT parent.id, parent.parent_id, CAST(parent.name + ' > ' + child.path AS VARCHAR(MAX))
                    FROM theme parent
                    JOIN themePath child ON parent.id = child.parent_id
                )
                SELECT s.set_num, s.name, s.year,
                       (SELECT path FROM themePath WHERE parent_id IS NULL) AS themePath,
                       s.num_parts,
                       (SELECT COUNT(*) FROM inventories i WHERE i.set_num = s.set_num) AS versions,
                       (SELECT COALESCE(SUM(im.quantity), 0)
                        FROM inventories i
                        JOIN inventory_minifig im ON im.inventory_id = i.id
                        WHERE i.set_num = s.set_num AND i.version = 1) AS minifigs
                FROM sets s
                WHERE s.set_num IN (?, ?);
                """;
        Object[] parameters = params(numbers[0], numbers[1], numbers[0], numbers[1]);
        TablePrinter.Result details = fetch("Set " + setNumber, sql, parameters,
                "Set Number", "Name", "Year", "Theme", "Parts", "Versions", "Minifigs");
        if (details == null) {
            return;
        }
        TablePrinter.printRecord(details, null);
        lastRowCount = details.rows.size();
        if (details.rows.isEmpty()) {
            return;
        }

        String minifigSql = """
                SELECT m.fig_num, m.name, SUM(im.quantity) AS quantity
                FROM inventories i
                JOIN inventory_minifig im ON im.inventory_id = i.id
                JOIN miniFig m ON m.fig_num = im.fig_num
                WHERE i.set_num IN (?, ?) AND i.version = 1
                GROUP BY m.fig_num, m.name
                ORDER BY m.name;
                """;
        TablePrinter.Result minifigs = fetch("Minifigs in this set", minifigSql, numbers,
                "Minifig Number", "Minifig", "Quantity");
        if (minifigs != null && !minifigs.rows.isEmpty()) {
            TablePrinter.printTable(minifigs, input, null);
        }
    }

    /** Query l2: minifigs whose name matches, with how many sets they appear in and when. */
    public void minifigSearch(String name) {
        String sql = """
                SELECT m.fig_num, m.name, m.num_parts,
                       COUNT(DISTINCT i.set_num) AS sets,
                       MIN(s.year) AS firstYear, MAX(s.year) AS lastYear
                FROM miniFig m
                LEFT JOIN inventory_minifig im ON im.fig_num = m.fig_num
                LEFT JOIN inventories i ON i.id = im.inventory_id
                LEFT JOIN sets s ON s.set_num = i.set_num
                WHERE m.name LIKE ?
                GROUP BY m.fig_num, m.name, m.num_parts
                ORDER BY sets DESC, m.name;
                """;
        run("Minifigs matching '" + name + "'", sql, params("%" + name + "%"),
                "Minifig Number", "Minifig", "Parts", "Sets", "First Year", "Last Year");
    }

    /** Query l3: the sets a part is used in (not as a spare), newest first. */
    public void wherePartIsUsed(String partNumber) {
        String sql = """
                SELECT s.set_num, s.name, s.year, c.name AS colorName, SUM(ip.quantity) AS quantity
                FROM inventory_parts ip
                JOIN inventories i ON i.id = ip.inventory_id
                JOIN sets s ON s.set_num = i.set_num
                JOIN colors c ON c.id = ip.color_id
                WHERE ip.part_num = ? AND ip.is_spare = 0
                GROUP BY s.set_num, s.name, s.year, c.name
                ORDER BY s.year DESC, s.set_num, c.name;
                """;
        run("Sets that use part " + partNumber, sql, params(partNumber.trim()),
                "Set Number", "Set", "Year", "Color", "Quantity");
    }

    /** Query l4: how a part is related to other parts (prints, molds, alternates and so on). */
    public void partRelationships(String partNumber) {
        String sql = """
                SELECT
                    CASE WHEN pr.parent_part_num = ? THEN 'has ' ELSE 'is ' END
                    + CASE pr.rel_type
                          WHEN 'P' THEN 'print'
                          WHEN 'R' THEN 'pair'
                          WHEN 'B' THEN 'sub-part'
                          WHEN 'M' THEN 'mold variant'
                          WHEN 'T' THEN 'pattern'
                          WHEN 'A' THEN 'alternate'
                          ELSE pr.rel_type END
                    + CASE WHEN pr.parent_part_num = ? THEN '' ELSE ' of' END AS relationship,
                    other.part_num, other.name
                FROM part_relationships pr
                JOIN parts other ON other.part_num =
                    CASE WHEN pr.parent_part_num = ? THEN pr.child_part_num ELSE pr.parent_part_num END
                WHERE pr.parent_part_num = ? OR pr.child_part_num = ?
                ORDER BY relationship, other.part_num;
                """;
        String part = partNumber.trim();
        run("Parts related to " + part, sql, params(part, part, part, part, part),
                "Relationship", "Part Number", "Part");
    }

    // ----------------------More queries--------------------------

    /** Query s5: compare the parts of two sets (first version, spares not counted). */
    public void compareSets(String first, String second) {
        Object[] a = setNumberParams(first);
        Object[] b = setNumberParams(second);
        String sql = """
                WITH a AS (
                    SELECT ip.part_num, ip.color_id, SUM(ip.quantity) AS quantity
                    FROM inventories i
                    JOIN inventory_parts ip ON ip.inventory_id = i.id
                    WHERE i.set_num IN (?, ?) AND i.version = 1 AND ip.is_spare = 0
                    GROUP BY ip.part_num, ip.color_id
                ),
                b AS (
                    SELECT ip.part_num, ip.color_id, SUM(ip.quantity) AS quantity
                    FROM inventories i
                    JOIN inventory_parts ip ON ip.inventory_id = i.id
                    WHERE i.set_num IN (?, ?) AND i.version = 1 AND ip.is_spare = 0
                    GROUP BY ip.part_num, ip.color_id
                )
                SELECT CASE WHEN a.quantity IS NULL THEN 'only in second'
                            WHEN b.quantity IS NULL THEN 'only in first'
                            ELSE 'in both' END AS status,
                       COALESCE(a.part_num, b.part_num) AS part_num,
                       p.name, c.name AS colorName,
                       a.quantity AS firstQuantity, b.quantity AS secondQuantity
                FROM a
                FULL OUTER JOIN b ON a.part_num = b.part_num AND a.color_id = b.color_id
                JOIN parts p ON p.part_num = COALESCE(a.part_num, b.part_num)
                JOIN colors c ON c.id = COALESCE(a.color_id, b.color_id)
                ORDER BY status, p.name, c.name;
                """;
        run("Parts in " + first + " compared with " + second, sql, params(a[0], a[1], b[0], b[1]),
                "Status", "Part Number", "Part", "Color", "In First", "In Second");
    }

    /** Query s6: for each year in a range, how many sets came out, their average size and the biggest one. */
    public void setsByYearRange(int fromYear, int toYear) {
        String sql = """
                WITH ranked AS (
                    SELECT year, name, num_parts,
                           ROW_NUMBER() OVER (PARTITION BY year ORDER BY num_parts DESC, set_num) AS position,
                           COUNT(*) OVER (PARTITION BY year) AS setCount,
                           AVG(CAST(num_parts AS FLOAT)) OVER (PARTITION BY year) AS avgParts
                    FROM sets
                    WHERE year BETWEEN ? AND ?
                )
                SELECT year, setCount, avgParts, name, num_parts
                FROM ranked
                WHERE position = 1
                ORDER BY year;
                """;
        run("Sets released from " + fromYear + " to " + toYear, sql, params(fromYear, toYear),
                "Year", "Sets", "Average Parts", "Biggest Set", "Its Parts");
    }

    /** Query t5: a theme and all of its sub-themes as a tree, with set counts. */
    public void themeTree(String themeName) {
        String sql = """
                WITH tree AS (
                    SELECT t.id, t.name, 0 AS depth, t.parent_id AS rootParent,
                           CAST(t.name + CHAR(1) + RIGHT('00000' + CAST(t.id AS VARCHAR(10)), 6) AS VARCHAR(MAX)) AS sortPath
                    FROM theme t
                    WHERE t.name LIKE ?
                    AND NOT EXISTS (
                        SELECT 1 FROM theme parent
                        WHERE parent.id = t.parent_id AND parent.name LIKE ?
                    )
                    UNION ALL
                    SELECT child.id, child.name, tree.depth + 1, NULL,
                           CAST(tree.sortPath + ' > ' + child.name + CHAR(1) + RIGHT('00000' + CAST(child.id AS VARCHAR(10)), 6) AS VARCHAR(MAX))
                    FROM theme child
                    JOIN tree ON child.parent_id = tree.id
                )
                SELECT REPLICATE('    ', depth) + CASE WHEN depth > 0 THEN '- ' ELSE '' END + name AS themeName,
                       (SELECT parent.name FROM theme parent WHERE parent.id = tree.rootParent) AS partOf,
                       id,
                       (SELECT COUNT(*) FROM sets s WHERE s.theme_id = tree.id) AS setCount
                FROM tree
                ORDER BY sortPath COLLATE Latin1_General_BIN2;
                """;
        String pattern = "%" + themeName + "%";
        run("Theme tree for '" + themeName + "'", sql, params(pattern, pattern), "Theme", "Part Of", "Theme ID", "Sets");
    }

    /** Query c3: for each decade, the three most used colors and how many colors were new. */
    public void colorTrendsByDecade() {
        String sql = """
                WITH colorUse AS (
                    SELECT (s.year / 10) * 10 AS decade, ip.color_id, SUM(ip.quantity) AS pieces
                    FROM inventory_parts ip
                    JOIN inventories i ON i.id = ip.inventory_id
                    JOIN sets s ON s.set_num = i.set_num
                    GROUP BY (s.year / 10) * 10, ip.color_id
                ),
                firstDecade AS (
                    SELECT color_id, MIN(decade) AS decade
                    FROM colorUse
                    GROUP BY color_id
                ),
                ranked AS (
                    SELECT colorUse.*, ROW_NUMBER() OVER (PARTITION BY decade ORDER BY pieces DESC) AS position
                    FROM colorUse
                )
                SELECT CAST(r.decade AS VARCHAR(4)) + 's' AS decadeName,
                       MAX(CASE WHEN r.position = 1 THEN c.name END) AS firstColor,
                       MAX(CASE WHEN r.position = 2 THEN c.name END) AS secondColor,
                       MAX(CASE WHEN r.position = 3 THEN c.name END) AS thirdColor,
                       COUNT(*) AS colorsUsed,
                       (SELECT COUNT(*) FROM firstDecade f WHERE f.decade = r.decade) AS newColors
                FROM ranked r
                JOIN colors c ON c.id = r.color_id
                GROUP BY r.decade
                ORDER BY r.decade;
                """;
        run("Color trends by decade", sql, params(),
                "Decade", "Most Used", "2nd", "3rd", "Colors Used", "New Colors");
    }

    // ----------------------Browse tables--------------------------

    /** A table the "view" command can show, with readable column names and its natural order. */
    static class ViewTable {
        final String table;
        final String label;
        final String columns;
        final String orderBy;
        final String description;

        ViewTable(String table, String label, String columns, String orderBy, String description) {
            this.table = table;
            this.label = label;
            this.columns = columns;
            this.orderBy = orderBy;
            this.description = description;
        }
    }

    /** Every table, keyed by the name the user types. */
    static final Map<String, ViewTable> VIEW_TABLES = new LinkedHashMap<>();

    static {
        addView("themes", "theme", "id, name, parent_id", "id", "LEGO themes; parent_id links a sub-theme to its theme");
        addView("sets", "sets", "set_num, name, year, theme_id, num_parts", "set_num", "Every LEGO set");
        addView("categories", "part_categories", "id, name", "id", "Part categories (Bricks, Plates, ...)");
        addView("colors", "colors", "id, name, rgb, is_trans AS transparent, num_parts, num_sets", "id", "Colors parts come in");
        addView("parts", "parts", "part_num, name, part_cat_id AS category_id, part_material", "part_num", "Every LEGO part");
        addView("minifigs", "miniFig", "fig_num, name, num_parts", "fig_num", "Minifigures");
        addView("elements", "elements", "element_id, part_num, color_id, design_id", "element_id", "A part in one specific color");
        addView("inventories", "inventories", "id, version, set_num", "id", "Each version of a set's contents");
        addView("relationships", "part_relationships", "rel_type, child_part_num, parent_part_num", "parent_part_num, child_part_num",
                "How parts relate (P print, M mold, A alternate, ...)");
        addView("inventory-minifigs", "inventory_minifig", "inventory_id, fig_num, quantity", "inventory_id, fig_num", "Minifigs in each inventory");
        addView("inventory-sets", "inventory_sets", "inventory_id, set_num, quantity", "inventory_id, set_num", "Sets packed inside other sets");
        addView("inventory-parts", "inventory_parts", "inventory_id, part_num, color_id, quantity, is_spare", "inventory_part_id", "Parts in each inventory");
    }

    private static void addView(String key, String table, String columns, String orderBy, String description) {
        VIEW_TABLES.put(key, new ViewTable(table, key, columns, orderBy, description));
    }

    /** Finds a table by what the user typed: "sets", "set", "part_categories", "inventory parts" and so on. */
    public static ViewTable findViewTable(String typed) {
        String key = typed.trim().toLowerCase().replace('_', '-').replace(' ', '-');
        for (ViewTable view : VIEW_TABLES.values()) {
            String table = view.table.toLowerCase().replace('_', '-');
            if (key.equals(view.label) || key.equals(table) || (key + "s").equals(view.label) || (key + "s").equals(table)) {
                return view;
            }
        }
        if (key.equals("theme")) {
            return VIEW_TABLES.get("themes");
        }
        if (key.equals("category")) {
            return VIEW_TABLES.get("categories");
        }
        if (key.equals("minifig") || key.equals("figs")) {
            return VIEW_TABLES.get("minifigs");
        }
        return null;
    }

    /** Shows the first VIEW_LIMIT rows of a table, and how many rows it has in total. */
    public void viewTable(ViewTable view) {
        long total;
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        DatabaseSetup.qualify("SELECT COUNT(*) FROM " + view.table, schema))) {
            result.next();
            total = result.getLong(1);
        } catch (SQLException e) {
            reportFailure(e);
            return;
        }
        String sql = "SELECT TOP (?) " + view.columns + " FROM " + view.table + " ORDER BY " + view.orderBy;
        String title = view.label + ": " + view.description + " (first " + Math.min(VIEW_LIMIT, total)
                + " of " + TablePrinter.plural(total, "row") + ")";
        run(title, sql, params(VIEW_LIMIT));
    }

    // ---------------------Running queries and printing results----------------------------------

    private static Object[] params(Object... values) {
        return values;
    }

    /** Runs a query, prints it as a table and remembers it for "export". */
    private void run(String title, String sql, Object[] parameters, String... headings) {
        TablePrinter.Result result = fetch(title, sql, parameters, headings);
        if (result == null) {
            return;
        }
        lastTitle = title;
        lastSql = sql;
        lastParameters = parameters;
        lastHeadings = headings;
        TablePrinter.printTable(result, input, null);
    }

    /**
     * Returns either a regular statement or a prepared statement depending on
     * whether there are any arguments for the given query. This eliminates unnecessary
     * prepared statement use.
     */
    private Statement createStatement(String sql, Object[] parameters) throws SQLException {
        if (parameters.length == 0) {
            return connection.createStatement();
        }

        PreparedStatement statement = connection.prepareStatement(sql);

        for (int i = 0; i < parameters.length; i++) {
            statement.setObject(i + 1, parameters[i]);
        }

        return statement;
    }

    /**
     * Runs a query and reads every row. Returns null, after printing why, if the query fails.
     */
    private TablePrinter.Result fetch(String title, String sql, Object[] parameters, String... headings) {
        long start = System.currentTimeMillis();
        String qualifiedSql = DatabaseSetup.qualify(sql, schema);

        try (Statement statement = createStatement(qualifiedSql, parameters)) {

            ResultSet resultSet;

            if (parameters.length == 0) {
                resultSet = statement.executeQuery(qualifiedSql);
            } else {
                resultSet = ((PreparedStatement) statement).executeQuery();
            }

            try (resultSet) {

                ResultSetMetaData metaData = resultSet.getMetaData();
                int columns = metaData.getColumnCount();
                String[] header = new String[columns];

                for (int c = 0; c < columns; c++) {
                    header[c] = c < headings.length
                            ? headings[c]
                            : TablePrinter.headingFor(metaData.getColumnLabel(c + 1));
                }

                List<Object[]> rows = new ArrayList<>();

                while (resultSet.next()) {
                    Object[] row = new Object[columns];

                    for (int c = 0; c < columns; c++) {
                        row[c] = resultSet.getObject(c + 1);
                    }

                    rows.add(row);
                }

                lastRowCount = rows.size();

                return new TablePrinter.Result(title, header, rows,
                        System.currentTimeMillis() - start);
            }

        } catch (SQLException e) {
            lastRowCount = -1;
            reportFailure(e);
            return null;
        }
    }

    private void reportFailure(SQLException e) {
        TablePrinter.error("The query failed: " + e.getMessage());
        if (e.getMessage() != null && e.getMessage().contains("Invalid object name")) {
            TablePrinter.hint("The tables aren't loaded. Type 'repopulate' to load them.");
        }
    }

    /** Saves the full result of the last query (all rows, not just one page) as a CSV file. */
    public void exportLast(String fileName) {
        if (lastSql == null) {
            TablePrinter.error("Run a query first, then export it.");
            return;
        }
        TablePrinter.Result result = fetch(lastTitle, lastSql, lastParameters, lastHeadings);
        if (result == null) {
            return;
        }
        try (Writer out = new FileWriter(fileName)) {
            TablePrinter.writeCsv(result, out);
        } catch (IOException e) {
            TablePrinter.error("Could not write " + fileName + ": " + e.getMessage());
            return;
        }
        System.out.println(TablePrinter.green("Saved " + TablePrinter.plural(result.rows.size(), "row")
                + " of \"" + lastTitle + "\" to " + fileName));
    }
}

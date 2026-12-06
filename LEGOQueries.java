import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.sql.*;
import java.util.Properties;

public class LEGOQueries {
    private Connection connection;

    public LEGOQueries() {
        connection = null;

        // Read username and password from auth.cfg
        Properties prop = new Properties();
        String fileName = "auth.cfg";
        try {
            FileInputStream configFile = new FileInputStream(fileName);
            prop.load(configFile);
            configFile.close();
        } catch (FileNotFoundException ex) {
            System.out.println("Could not find config file.");
            System.exit(1);
        } catch (IOException ex) {
            System.out.println("Error reading config file.");
            System.exit(1);
        }

        String username = prop.getProperty("username");
        String password = prop.getProperty("password");
        if (username == null || password == null) {
            System.out.println("Username or password not provided.");
            System.exit(1);
        }

        String url = "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;"
                + "database=cs3380;"
                + "user=" + username + ";"
                + "password=" + password + ";"
                + "encrypt=false;"
                + "trustServerCertificate=false;"
                + "loginTimeout=30;";

        try {
            connection = DriverManager.getConnection(url);
            System.out.println("Connection to the database has been established.");
        } catch (SQLException e) {
            System.out.println(e.getMessage());
            System.exit(1);
        }
    }

    public void shutdown() {
        try {
            connection.close();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // ----------------------Queries on Sets--------------------------
    /**
     * Query s1: largest sets in each theme whose name matches the input.
     * Ties are all returned.
     */
    public void getLargestSetPerTheme(String themeName) {
        try {
            String sql = "WITH themeSizes AS ( "
                    + "  SELECT t.id AS themeId, t.name AS themeName, s.name AS setName, s.num_parts "
                    + "  FROM sets s JOIN theme t ON t.id = s.theme_id "
                    + "  WHERE t.name LIKE ?), "
                    + "maxSizes AS ( "
                    + "  SELECT themeId, MAX(num_parts) AS maxParts FROM themeSizes GROUP BY themeId) "
                    + "SELECT ts.themeName, ts.setName, ts.num_parts "
                    + "FROM themeSizes ts JOIN maxSizes ms "
                    + "  ON ts.themeId = ms.themeId AND ts.num_parts = ms.maxParts";

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setString(1, "%" + themeName + "%");
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Largest sets for themes matching '" + themeName + "'");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("themeName") + " - "
                        + resultSet.getString("setName") + ", "
                        + resultSet.getInt("num_parts") + " parts");
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * Query s2: sets that contain a part from a matching category but have no
     * minifigs.
     */
    public void getSetsWithCategoryNoMinifigs(String categoryName) {
        try {
            String sql = "SELECT s.set_num, s.name FROM sets s "
                    + "WHERE s.set_num IN ( "
                    + "  SELECT i.set_num FROM inventory i "
                    + "  JOIN inventory_parts ip ON ip.inventory_id = i.id "
                    + "  JOIN parts p ON p.part_num = ip.part_num "
                    + "  JOIN part_categories pc ON pc.id = p.part_cat_id "
                    + "  WHERE pc.name LIKE ?) "
                    + "AND s.set_num NOT IN ( "
                    + "  SELECT i.set_num FROM inventory i "
                    + "  JOIN inventory_minifig im ON im.inventory_id = i.id)";

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setString(1, "%" + categoryName + "%");
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Sets with part category '" + categoryName + "' and no minifigs");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("set_num") + " - " + resultSet.getString("name"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * Query s3: Sets with the largest number of inventories in each theme.
     */
    public void setsWithMostInventoriesPerTheme() {
        try {
            String sql = """
                            WITH inventoryCountPerSet AS ( 
                                SELECT 
                                    sets.set_num,
                                    sets.name AS setName,
                                    sets.theme_id,
                                    COUNT(inventory_sets.inventory_id) AS invCount
                                FROM sets
                                LEFT JOIN inventory_sets 
                                    ON sets.set_num = inventory_sets.set_num
                                GROUP BY sets.set_num, setName, sets.theme_id
                            ),
                            maxCountPerTheme AS (
                                SELECT 
                                    theme_id,
                                    max(i.invCount) AS maxCount
                                FROM   inventoryCountPerSet i 
                                GROUP BY theme_id
                            )
                            SELECT 
                                themes.name AS themeName,
                                themes.parent_id,
                                MIN(i.setName) AS setName, 
                                m.maxCount AS maxInventoryCount
                            FROM themes 
                            LEFT JOIN maxCountPerTheme m 
                                ON themes.id = m.theme_id
                            LEFT JOIN inventoryCountPerSet i 
                                ON m.maxCount = i.invCount 
                                AND m.theme_id = i.theme_id
                            GROUP BY themes.id, themes.name, themes.parent_id, m.maxCount
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Sets with the largest number of inventories in each theme.");
            while(resultSet.next()) {
                System.out.println(resultSet.getString("themeName") 
                                + "(" + resultSet.getInt("parent_id") + ") - "
                                + resultSet.getString("setName") + " " 
                                + resultSet.getInt("maxInventoryCount"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * Query s4: Sets that include a minifig whose name matches the input,
     * with the set's year and theme.
     */
    public void setsWithMinifig(String minifigName) {
        try {
            String sql = """
                            SELECT DISTINCT
                                miniFig.fig_num,
                                miniFig.name AS figName,
                                sets.set_num,
                                sets.name AS setName,
                                sets.year,
                                theme.name AS themeName
                            FROM miniFig
                            JOIN inventory_minifig
                                ON inventory_minifig.fig_num = miniFig.fig_num
                            JOIN inventories
                                ON inventories.id = inventory_minifig.inventory_id
                            JOIN sets
                                ON sets.set_num = inventories.set_num
                            LEFT JOIN theme
                                ON theme.id = sets.theme_id
                            WHERE miniFig.name LIKE ?
                            ORDER BY sets.year, sets.set_num;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setString(1, "%" + minifigName + "%");
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Sets that include a minifig matching '" + minifigName + "'");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("figName") + " (" + resultSet.getString("fig_num") + ") - "
                                + resultSet.getString("setName") + " (" + resultSet.getString("set_num") + "), "
                                + resultSet.getInt("year") + ", "
                                + resultSet.getString("themeName"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }


    // ----------------------Queries on Elements--------------------------

    /**
     * Query e1: elements (part + color combinations) not used in any set.
     */
    public void getUnusedElements() {
        try {
            String sql = "SELECT e.element_id, e.part_num, e.color_id FROM element e "
                    + "WHERE NOT EXISTS ( "
                    + "  SELECT 1 FROM inventory_parts ip "
                    + "  WHERE ip.part_num = e.part_num AND ip.color_id = e.color_id)";

            Statement statement = connection.createStatement();
            ResultSet resultSet = statement.executeQuery(sql);

            System.out.println("Elements not used in any set");
            while (resultSet.next()) {
                System.out.println(resultSet.getInt("element_id") + " - "
                        + resultSet.getString("part_num") + ", "
                        + resultSet.getInt("color_id"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    // ----------------------Queries on Themes--------------------------
    /**
     * Query t1: Top n themes that use the widest variety of colors across their parts.
     */
    public void themesWithMostColors(int limit) {
        try {
            String sql = """
                            SELECT 
                                themes.id AS theme_id,
                                themes.name AS themeName,
                                themes.parent_id,
                                COUNT(DISTINCT inventory_parts.color_id) AS colorCount
                            FROM themes
                            LEFT JOIN sets ON themes.id = sets.theme_id
                            LEFT JOIN inventories ON sets.set_num = inventories.set_num
                            LEFT JOIN inventory_parts ON inventories.id = inventory_parts.inventory_id
                            GROUP BY themes.id, themes.parent_id, themes.name
                            ORDER BY colorCount DESC
                            LIMIT ?;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, limit);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Themes with with widest variety of colors");
            while (resultSet.next()) {
                System.out.println(resultSet.getInt("theme_id") + " "
                                + resultSet.getString("themeName") + " - "
                                + resultSet.getInt("parent_id") + " "
                                + resultSet.getInt("colorCount"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * Query t2: Standalone themes with no parent and no child.
     */
    public void standaloneThemes(int limit) {
        try {
            String sql = """
                            SELECT id, name
                            FROM themes t1
                            WHERE NOT EXISTS (
                                SELECT *
                                FROM themes child
                                WHERE child.parent_id = t1.id
                            )
                            AND NOT EXISTS (
                                SELECT *
                                FROM themes t2
                                WHERE t2.id = t1.parent_id
                            ) LIMIT ?;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, limit);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Standalone themes");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("id") + " "
                                + resultSet.getString("name"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * Query t3: Themes whose average set size (in parts) is larger than the
     * average size of all sets.
     */
    public void themesAboveAverageSetSize() {
        try {
            String sql = """
                            WITH themeAverages AS (
                                SELECT
                                    theme.id,
                                    theme.name AS themeName,
                                    COUNT(sets.set_num) AS setCount,
                                    AVG(CAST(sets.num_parts AS FLOAT)) AS avgParts
                                FROM theme
                                JOIN sets
                                    ON sets.theme_id = theme.id
                                GROUP BY theme.id, theme.name
                            )
                            SELECT themeName, setCount, avgParts
                            FROM themeAverages
                            WHERE avgParts > (
                                SELECT AVG(CAST(num_parts AS FLOAT))
                                FROM sets
                            )
                            ORDER BY avgParts DESC;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Themes with a larger average set size than the overall average");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("themeName") + " - "
                                + resultSet.getInt("setCount") + " sets, "
                                + String.format("%.1f", resultSet.getDouble("avgParts")) + " parts on average");
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /*
     * Query t4: most popular themes by year
     */
    public void mostPopularThemesByYear() {
        try {
            String sql = """
                SELECT t.name, s.year, COUNT(*) AS total_sets
                FROM themes t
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

            PreparedStatement statement = connection.prepareStatement(sql);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Most popular themes by year");

            while (resultSet.next()) {
                System.out.println(
                        resultSet.getString("name") + " " +
                                resultSet.getInt("year") + " " +
                                resultSet.getInt("total_sets")
                );
            }

            resultSet.close();
            statement.close();

        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    // ----------------------Queries on Minifigs--------------------------
    /**
     * Query m1: Minifigs included in sets after the specified year.
     */
    public void minifigsInSetsAfterYear(int year) {
        try {
            String sql = """
                            SELECT fig_num, name
                            FROM minifigs
                            WHERE minifigs.fig_num IN (
                                SELECT DISTINCT imf.fig_num
                                FROM inventory_minifigs imf
                                JOIN inventory_sets iset 
                                    ON iset.inventory_id = imf.inventory_id
                                JOIN sets
                                    ON sets.set_num = iset.set_num
                                WHERE sets.year > ?
                            );
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, year);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Minifigs included in sets after " + year);
            while (resultSet.next()) {
                System.out.println(resultSet.getString("fig_num") + " "
                                + resultSet.getString("name"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    // ----------------------Queries on Parts--------------------------

    /**
     * Query p1: Top n parts that appear in the most different sets
     * (spare parts are not counted).
     */
    public void mostCommonParts(int limit) {
        try {
            String sql = """
                            SELECT TOP (?)
                                parts.part_num,
                                parts.name AS partName,
                                part_categories.name AS categoryName,
                                COUNT(DISTINCT inventories.set_num) AS setCount
                            FROM parts
                            JOIN inventory_parts
                                ON inventory_parts.part_num = parts.part_num
                            JOIN inventories
                                ON inventories.id = inventory_parts.inventory_id
                            LEFT JOIN part_categories
                                ON part_categories.id = parts.part_cat_id
                            WHERE inventory_parts.is_spare = 0
                            GROUP BY parts.part_num, parts.name, part_categories.name
                            ORDER BY setCount DESC;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, limit);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Top " + limit + " parts used in the most sets");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("part_num") + " "
                                + resultSet.getString("partName") + " ("
                                + resultSet.getString("categoryName") + ") - "
                                + resultSet.getInt("setCount") + " sets");
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /*
     * Query p2: show all parts that are parents but are not children of any parts.
     */
    public void parentPartsButNotChildren() {
        try {
            String sql = """
                SELECT parts.name
                FROM parts
                WHERE parts.part_num IN (
                    SELECT parent_part_num
                    FROM part_relationships
                )
                AND parts.part_num NOT IN (
                    SELECT child_part_num
                    FROM part_relationships
                );
                """;

            PreparedStatement statement = connection.prepareStatement(sql);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Parent parts that are not children");

            while (resultSet.next()) {
                System.out.println(resultSet.getString("name"));
            }

            resultSet.close();
            statement.close();

        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    // ----------------------Queries on Colors--------------------------

    /*
     * Query c1: the most frequently used color for each theme
     */
    public void mostFrequentlyUsedColorByTheme() {
        try {
            String sql = """
                SELECT
                    t.name AS theme_name,
                    c.name AS color_name,
                    SUM(ip.quantity) AS total_quantity
                FROM themes t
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

            PreparedStatement statement = connection.prepareStatement(sql);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Most frequently used color by theme");

            while (resultSet.next()) {
                System.out.println(
                        resultSet.getString("theme_name") + " " +
                                resultSet.getString("color_name") + " " +
                                resultSet.getInt("total_quantity")
                );
            }

            resultSet.close();
            statement.close();

        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

      /*
    * Query c2: Gets colours that were used for the longest span of years 
    * and limits the result based on the user's input
    */
    public void getColorLongestSpanofYears(int numC) {
        try {
            String sql = """
                SELECT c.name AS color,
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
         ORDER BY years_in_use DESC, sets_using_color DESC
         LIMIT ?;
            """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, numC);
            ResultSet resultSet = statement.executeQuery();

            System.out.println(numC+ "colours used the longests are: ");
            while (resultSet.next()) {
                System.out.println("Color " + resultSet.getString("color") + " used first in " +resultSet.getString("first_year")+" and used most recently in"+
                resultSet.getString("last_year")+". It was used  for " + resultSet.getString("years_in_use")+" years. The number of sets using the colour is "+ resultSet.getString("sets_using_color"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    // ----------------------Queries on Inventories--------------------------

    /*
    * Query i1: Inventories that contain an element which has no entries in the set inventory
    */
    public void getStandaloneInventoryWithoutElement(int n) {
        try {
            String sql = """
                SELECT inventory.id  i from inventory 
                JOIN inventory_parts ip on   inventory.inventory_id = inventory_parts.inventory_id
                JOIN elements ON inventory_parts.part_num = element.part_num 
                AND ip.colorid = element.colorid 
                WHERE element.id = ? 
                AND NOT EXISTS (
                    SELECT inventory_set.inventory_id from inventory_set 
                    WHERE inventory_set.inventory_id = inventory.inventory_id )
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, n);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Inventories that contain an element of id: "+ n + " not in set inventry  ");
            while (resultSet.next()) {
                System.out.println(resultSet.getString("i.id"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * Finds  inventories set that contain colours given by the user
     */
    public void getInventoryWithGivenColours(String color1, String color2) {
        try {
            String sql = """
                SELECT DISTINCT s.set_num, s.name
                FROM sets s
                JOIN inventories i
                    ON s.set_num = i.set_num
                JOIN inventory_parts ip
                    ON i.id = ip.inventory_id
                JOIN colors c
                    ON ip.color_id = c.id
                WHERE c.name = ?

                INTERSECT

                SELECT DISTINCT s.set_num, s.name
                FROM sets s
                JOIN inventories i
                    ON s.set_num = i.set_num
                JOIN inventory_parts ip
                    ON i.id = ip.inventory_id
                JOIN colors c
                    ON ip.color_id = c.id
                WHERE c.name = ?

                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setString(1, color1);
            statement.setString(1, color2);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Inventories that contain color " + color1 + " and color"+color2);
            while (resultSet.next()) {
                System.out.println(
                        resultSet.getString("set_num") + " " +
                                resultSet.getString("name")
                );
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    // ---------------------Queries for Lookup Tables----------------------------------

    /**
     * View records of colors.
     * @param limit 0 to select all records in colors, else specify the number of rows to select
     */
    public void viewColors(int limit) {
        try {
            String sql = "";

            if (limit == 0) {
                sql = "SELECT id, name, rgb, is_trans, num_parts, num_sets, y1, y2 FROM tent.colors";
            } else {
                sql = "SELECT id, name, rgb, is_trans, num_parts, num_sets, y1, y2 FROM tent.colors LIMIT ?";
            }

            PreparedStatement statement = connection.prepareStatement(sql);
            if (limit != 0) {
                statement.setInt(1, limit);
            }
            ResultSet resultSet = statement.executeQuery();

            System.out.println("View colors");
            while (resultSet.next()) {
                System.out.println(resultSet.getInt("id") + " "
                                + resultSet.getString("name") + " "
                                + resultSet.getString("rgb") + " "
                                + resultSet.getBoolean("is_trans") + " "
                                + resultSet.getInt("num_parts") + " "
                                + resultSet.getString("y1") + " "
                                + resultSet.getString("y2"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }

    /**
     * View records of part categories.
     * @param limit 0 to select all records in part categories, else specify the number of rows to select
     */
    public void viewCategories(int limit) {{
        try {
            String sql = "";

            if (limit == 0) {
                sql = "SELECT id, name FROM tent.part_categories";
            } else {
                sql = "SELECT id, name FROM tent.part_categories LIMIT ?";
            }

            PreparedStatement statement = connection.prepareStatement(sql);
            if (limit != 0) {
                statement.setInt(1, limit);
            }
            ResultSet resultSet = statement.executeQuery();

            System.out.println("View colors");
            while (resultSet.next()) {
                System.out.println(resultSet.getInt("id") + " "
                                + resultSet.getString("name"));
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }}
}

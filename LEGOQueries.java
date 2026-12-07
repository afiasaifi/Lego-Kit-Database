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

        String url = "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;"
                + "database=cs3380;"
                + "user=tent;"
                + "password=7995798;"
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
                    + "  FROM tent.sets s JOIN tent.theme t ON t.id = s.theme_id "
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
            String sql = "SELECT s.set_num, s.name FROM tent.sets s "
                    + "WHERE s.set_num IN ( "
                    + "  SELECT i.set_num FROM tent.inventories i "
                    + "  JOIN tent.inventory_parts ip ON ip.inventory_id = i.id "
                    + "  JOIN tent.parts p ON p.part_num = ip.part_num "
                    + "  JOIN tent.part_categories pc ON pc.id = p.part_cat_id "
                    + "  WHERE pc.name LIKE ?) "
                    + "AND s.set_num NOT IN ( "
                    + "  SELECT i.set_num FROM tent.inventories i "
                    + "  JOIN tent.inventory_minifig im ON im.inventory_id = i.id)";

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
                                FROM tent.sets
                                LEFT JOIN tent.inventory_sets 
                                    ON sets.set_num = inventory_sets.set_num
                                GROUP BY sets.set_num, sets.name, sets.theme_id
                            ),
                            maxCountPerTheme AS (
                                SELECT 
                                    theme_id,
                                    max(i.invCount) AS maxCount
                                FROM   inventoryCountPerSet i 
                                GROUP BY theme_id
                            )
                            SELECT 
                                theme.name AS themeName,
                                theme.parent_id,
                                MIN(i.setName) AS setName, 
                                m.maxCount AS maxInventoryCount
                            FROM tent.theme 
                            LEFT JOIN maxCountPerTheme m 
                                ON theme.id = m.theme_id
                            LEFT JOIN inventoryCountPerSet i 
                                ON m.maxCount = i.invCount 
                                AND m.theme_id = i.theme_id
                            GROUP BY theme.id, theme.name, theme.parent_id, m.maxCount
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Sets with the largest number of inventories in each theme.");
            while (resultSet.next()) {
                System.out.println(
                        "Theme: " + resultSet.getString("themeName")
                                + " | Parent Theme ID: " + resultSet.getInt("parent_id")
                                + " | Set: " + resultSet.getString("setName")
                                + " | Maximum Inventory Count: " + resultSet.getInt("maxInventoryCount")
                );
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
                            FROM tent.miniFig
                            JOIN tent.inventory_minifig
                                ON inventory_minifig.fig_num = miniFig.fig_num
                            JOIN tent.inventories
                                ON inventories.id = inventory_minifig.inventory_id
                            JOIN tent.sets
                                ON sets.set_num = inventories.set_num
                            LEFT JOIN tent.theme
                                ON theme.id = sets.theme_id
                            WHERE miniFig.name LIKE ?
                            ORDER BY sets.year, sets.set_num;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setString(1, "%" + minifigName + "%");
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Sets that include a minifig matching '" + minifigName + "'");
            while (resultSet.next()) {
                System.out.println(
                        "Minifigure: " + resultSet.getString("figName")
                                + " | Minifigure Number: " + resultSet.getString("fig_num")
                                + " | Set: " + resultSet.getString("setName")
                                + " | Set Number: " + resultSet.getString("set_num")
                                + " | Release Year: " + resultSet.getInt("year")
                                + " | Theme: " + resultSet.getString("themeName")
                );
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
            String sql = "SELECT e.element_id, e.part_num, e.color_id FROM tent.elements e "
                    + "WHERE NOT EXISTS ( "
                    + "  SELECT 1 FROM tent.inventory_parts ip "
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
                                theme.id AS theme_id,
                                theme.name AS themeName,
                                theme.parent_id,
                                COUNT(DISTINCT inventory_parts.color_id) AS colorCount
                            FROM tent.theme
                            LEFT JOIN tent.sets ON theme.id = sets.theme_id
                            LEFT JOIN tent.inventories ON sets.set_num = inventories.set_num
                            LEFT JOIN tent.inventory_parts ON inventories.id = inventory_parts.inventory_id
                            GROUP BY theme.id, theme.parent_id, theme.name
                            ORDER BY colorCount DESC
                            OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, limit);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Themes with with widest variety of colors");
            while (resultSet.next()) {
                System.out.println(
                        "Theme ID: " + resultSet.getInt("theme_id")
                                + " | Theme: " + resultSet.getString("themeName")
                                + " | Parent Theme ID: " + resultSet.getInt("parent_id")
                                + " | Number of Distinct Colors: " + resultSet.getInt("colorCount")
                );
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
                            FROM tent.theme t1
                            WHERE NOT EXISTS (
                                SELECT *
                                FROM tent.theme child
                                WHERE child.parent_id = t1.id
                            )
                            AND NOT EXISTS (
                                SELECT *
                                FROM tent.theme t2
                                WHERE t2.id = t1.parent_id
                            )
                            ORDER BY name
                            OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY;
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, limit);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Standalone themes (no parent and no child)");
            while (resultSet.next()) {
                System.out.println(
                        "Theme ID: " + resultSet.getInt("id")
                                + " | Theme Name: " + resultSet.getString("name")
                );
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
                                FROM tent.theme
                                JOIN tent.sets
                                    ON sets.theme_id = theme.id
                                GROUP BY theme.id, theme.name
                            )
                            SELECT themeName, setCount, avgParts
                            FROM themeAverages
                            WHERE avgParts > (
                                SELECT AVG(CAST(num_parts AS FLOAT))
                                FROM tent.sets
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
                FROM tent.theme t
                JOIN tent.sets s ON t.id = s.theme_id
                GROUP BY t.name, s.year
                HAVING COUNT(*) = (
                    SELECT MAX(theme_count)
                    FROM (
                        SELECT COUNT(*) AS theme_count
                        FROM tent.sets s2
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
                        "Theme Name: " + resultSet.getString("name")
                                + " | Year: " + resultSet.getInt("year")
                                + " | Total Number of Sets: " + resultSet.getInt("total_sets")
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
                            FROM tent.miniFig
                            WHERE miniFig.fig_num IN (
                                SELECT DISTINCT imf.fig_num
                                FROM tent.inventory_minifig imf
                                JOIN tent.inventory_sets iset 
                                    ON iset.inventory_id = imf.inventory_id
                                JOIN tent.sets
                                    ON sets.set_num = iset.set_num
                                WHERE sets.year > ?
                            );
                        """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, year);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Minifigs included in sets after year " + year);
            while (resultSet.next()) {
                System.out.println(
                        "Minifigure Number: " + resultSet.getString("fig_num")
                                + " | Minifigure Name: " + resultSet.getString("name")
                );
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
                            FROM tent.parts
                            JOIN tent.inventory_parts
                                ON inventory_parts.part_num = parts.part_num
                            JOIN tent.inventories
                                ON inventories.id = inventory_parts.inventory_id
                            LEFT JOIN tent.part_categories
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
                System.out.println(
                        "Part Number: " + resultSet.getString("part_num")
                                + " | Part Name: " + resultSet.getString("partName")
                                + " | Category: " + resultSet.getString("categoryName")
                                + " | Number of Sets: " + resultSet.getInt("setCount")
                );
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
                FROM tent.parts
                WHERE parts.part_num IN (
                    SELECT parent_part_num
                    FROM tent.part_relationships
                )
                AND parts.part_num NOT IN (
                    SELECT child_part_num
                    FROM tent.part_relationships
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
                FROM tent.theme t
                JOIN tent.sets s ON t.id = s.theme_id
                JOIN tent.inventories i ON s.set_num = i.set_num
                JOIN tent.inventory_parts ip ON i.id = ip.inventory_id
                JOIN tent.colors c ON ip.color_id = c.id
                GROUP BY t.id, t.name, c.id, c.name
                HAVING SUM(ip.quantity) = (
                    SELECT MAX(theme_totals.total)
                    FROM (
                        SELECT SUM(ip2.quantity) AS total
                        FROM tent.inventory_parts ip2
                        JOIN tent.inventories i2 ON ip2.inventory_id = i2.id
                        JOIN tent.sets s2 ON i2.set_num = s2.set_num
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
                        "Theme Name: " + resultSet.getString("theme_name")
                                + " | Color Name: " + resultSet.getString("color_name")
                                + " | Total Quantity: " + resultSet.getInt("total_quantity")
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
         FROM tent.inventory_parts ip
         JOIN tent.inventories i ON ip.inventory_id = i.id
         JOIN tent.sets s ON i.set_num = s.set_num
         JOIN tent.colors c ON ip.color_id = c.id
         WHERE i.version = 1
           AND c.name NOT IN ('Unknown', '[No Color]')
         GROUP BY c.id, c.name
         ORDER BY years_in_use DESC, sets_using_color DESC
         OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY;;
            """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, numC);
            ResultSet resultSet = statement.executeQuery();

            System.out.println(numC+ "colours used the longests are: ");
            while (resultSet.next()) {
                System.out.println(
                        "Color: " + resultSet.getString("color")
                                + " | First Used: " + resultSet.getInt("first_year")
                                + " | Most Recently Used: " + resultSet.getInt("last_year")
                                + " | Years in Use: " + resultSet.getInt("years_in_use")
                                + " | Number of Sets Using Color: " + resultSet.getInt("sets_using_color")
                );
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
                SELECT inventories.id  i from tent.inventories
                JOIN tent.inventory_parts ip on inventories.id = ip.inventory_id
                JOIN tent.elements ON ip.part_num = elements.part_num 
                AND ip.color_id = elements.color_id 
                WHERE elements.element_id = ? 
                AND NOT EXISTS (
                           SELECT inventory_sets.inventory_id
                           FROM tent.inventory_sets
                           WHERE inventory_sets.inventory_id = inventories.id
                       ) """;

            PreparedStatement statement = connection.prepareStatement(sql);
            statement.setInt(1, n);
            ResultSet resultSet = statement.executeQuery();

            System.out.println("Inventories that contain an element of id: "+ n + " not in set inventry  ");
            while (resultSet.next()) {
                System.out.println(
                        "Inventory ID: " + resultSet.getInt("id")
                );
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
                FROM tent.sets s
                JOIN tent.inventories i
                    ON s.set_num = i.set_num
                JOIN tent.inventory_parts ip
                    ON i.id = ip.inventory_id
                JOIN tent.colors c
                    ON ip.color_id = c.id
                WHERE c.name = ?

                INTERSECT

                SELECT DISTINCT s.set_num, s.name
                FROM tent.sets s
                JOIN tent.inventories i
                    ON s.set_num = i.set_num
                JOIN tent.inventory_parts ip
                    ON i.id = ip.inventory_id
                JOIN tent.colors c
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
                        "Set Number: " + resultSet.getString("set_num")
                                + " | Set Name: " + resultSet.getString("name")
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
                sql = "SELECT id, name, rgb, is_trans, num_parts, num_sets FROM tent.colors";
            } else {
                sql = "SELECT id, name, rgb, is_trans, num_parts, num_sets FROM tent.colors ORDER BY id OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY";
            }

            PreparedStatement statement = connection.prepareStatement(sql);
            if (limit != 0) {
                statement.setInt(1, limit);
            }
            ResultSet resultSet = statement.executeQuery();

            System.out.println("View colors");
            while (resultSet.next()) {
                System.out.println(
                        "Color ID: " + resultSet.getInt("id")
                                + " | Color Name: " + resultSet.getString("name")
                                + " | RGB Value: " + resultSet.getString("rgb")
                                + " | Is Transparent: " + resultSet.getBoolean("is_trans")
                                + " | Number of Parts: " + resultSet.getInt("num_parts")
                );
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
                sql = "SELECT id, name FROM tent.part_categories ORDER BY id OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY";
            }

            PreparedStatement statement = connection.prepareStatement(sql);
            if (limit != 0) {
                statement.setInt(1, limit);
            }
            ResultSet resultSet = statement.executeQuery();

            System.out.println("View colors");
            while (resultSet.next()) {
                System.out.println(
                        "ID: " + resultSet.getInt("id")
                                + " | Name: " + resultSet.getString("name")
                );
            }
            resultSet.close();
            statement.close();
        } catch (SQLException e) {
            e.printStackTrace(System.out);
        }
    }}
}


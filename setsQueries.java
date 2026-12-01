import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.sql.*;
import java.util.Properties;

public class setsQueries {
    private Connection connection;

    public setsQueries() {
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

    /**
     * Query 1: largest sets in each theme whose name matches the input.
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
     * Query 2: sets that contain a part from a matching category but have no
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
     * Query 3: elements (part + color combinations) not used in any set.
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
}
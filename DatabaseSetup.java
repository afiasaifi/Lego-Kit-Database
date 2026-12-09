import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Creates, deletes and repopulates the LEGO database on uranium.
 *
 * Run on its own:
 *   java -cp .:mssql-jdbc-11.2.0.jre11.jar DatabaseSetup             (delete + create + populate)
 *   java -cp .:mssql-jdbc-11.2.0.jre11.jar DatabaseSetup delete      (drop all tables)
 *
 * Or from the console with the deleteall / repopulate commands.
 *
 * Every table lives in the schema owned by the login in auth.cfg (on uranium each
 * student has a schema named after their username), so the SQL below is written
 * without a schema and qualify() adds it before it is sent.
 */
public class DatabaseSetup {

    private static final String DATA_FOLDER = "./cleaned/";
    private static final int BATCH_SIZE = 1000;
    private static final int PROGRESS_EVERY = 100000;

    // Children before parents, so foreign keys never block a drop.
    private static final String[] DROP_ORDER = {
            "inventory_minifig", "inventory_sets", "inventory_parts", "part_relationships",
            "inventories", "elements", "miniFig", "parts", "colors", "part_categories", "sets", "theme"
    };

    // Matches a table name right after a keyword that names a table, e.g. "FROM sets" or "REFERENCES theme(".
    private static final Pattern TABLE_REFERENCE = Pattern.compile(
            "\\b(TABLE|REFERENCES|INSERT INTO|UPDATE|FROM|JOIN)\\s+(" + String.join("|", DROP_ORDER) + ")\\b");

    // Parents before children, so every foreign key has something to point to.
    private static final String[] CREATE_TABLES = {
            "CREATE TABLE theme ("
                    + " id INTEGER PRIMARY KEY,"
                    + " name VARCHAR(100),"
                    + " parent_id INTEGER REFERENCES theme(id))",
            "CREATE TABLE sets ("
                    + " set_num VARCHAR(100) PRIMARY KEY,"
                    + " name VARCHAR(200),"
                    + " year INTEGER,"
                    + " theme_id INTEGER REFERENCES theme(id),"
                    + " num_parts INTEGER)",
            "CREATE TABLE part_categories ("
                    + " id INTEGER PRIMARY KEY,"
                    + " name VARCHAR(100))",
            "CREATE TABLE colors ("
                    + " id INTEGER PRIMARY KEY,"
                    + " name VARCHAR(100),"
                    + " rgb VARCHAR(10),"
                    + " is_trans BIT,"
                    + " num_parts INTEGER,"
                    + " num_sets INTEGER,"
                    + " y1 VARCHAR(100),"
                    + " y2 VARCHAR(100))",
            "CREATE TABLE parts ("
                    + " part_num VARCHAR(20) PRIMARY KEY,"
                    + " name VARCHAR(300),"
                    + " part_cat_id INTEGER REFERENCES part_categories(id),"
                    + " part_material VARCHAR(400))",
            "CREATE TABLE miniFig ("
                    + " fig_num VARCHAR(10) PRIMARY KEY,"
                    + " name VARCHAR(200),"
                    + " num_parts INTEGER)",
            "CREATE TABLE elements ("
                    + " element_id INTEGER PRIMARY KEY,"
                    + " part_num VARCHAR(20) REFERENCES parts(part_num),"
                    + " color_id INTEGER REFERENCES colors(id),"
                    + " design_id VARCHAR(100))",
            "CREATE TABLE inventories ("
                    + " id INTEGER PRIMARY KEY,"
                    + " version INTEGER,"
                    + " set_num VARCHAR(100) REFERENCES sets(set_num))",
            "CREATE TABLE part_relationships ("
                    + " part_rel_id INTEGER PRIMARY KEY IDENTITY(1,1),"
                    + " rel_type VARCHAR(1),"
                    + " child_part_num VARCHAR(20) REFERENCES parts(part_num),"
                    + " parent_part_num VARCHAR(20) REFERENCES parts(part_num))",
            "CREATE TABLE inventory_parts ("
                    + " inventory_part_id INTEGER PRIMARY KEY IDENTITY(1,1),"
                    + " inventory_id INTEGER REFERENCES inventories(id),"
                    + " part_num VARCHAR(20) REFERENCES parts(part_num),"
                    + " color_id INTEGER REFERENCES colors(id),"
                    + " quantity INTEGER,"
                    + " is_spare BIT)",
            "CREATE TABLE inventory_sets ("
                    + " inventory_set_id INTEGER PRIMARY KEY IDENTITY(1,1),"
                    + " inventory_id INTEGER REFERENCES inventories(id),"
                    + " set_num VARCHAR(100) REFERENCES sets(set_num),"
                    + " quantity INTEGER)",
            "CREATE TABLE inventory_minifig ("
                    + " inventory_minifig_id INTEGER PRIMARY KEY IDENTITY(1,1),"
                    + " inventory_id INTEGER REFERENCES inventories(id),"
                    + " fig_num VARCHAR(10) REFERENCES miniFig(fig_num),"
                    + " quantity INTEGER)"
    };

    /** How one CSV value is sent to the database. Blank values become NULL. */
    enum Kind { INT, TEXT, BOOL }

    /** One CSV column: its position in the file and its type. */
    static class Column {
        final int index;
        final Kind kind;

        Column(int index, Kind kind) {
            this.index = index;
            this.kind = kind;
        }
    }

    /** One CSV file loaded with one parameterized statement. */
    static class Load {
        final String table;
        final String file;
        final String sql;
        final Column[] columns;

        Load(String table, String file, String sql, Column... columns) {
            this.table = table;
            this.file = file;
            this.sql = sql;
            this.columns = columns;
        }
    }

    private static Column intCol(int index) { return new Column(index, Kind.INT); }
    private static Column textCol(int index) { return new Column(index, Kind.TEXT); }
    private static Column boolCol(int index) { return new Column(index, Kind.BOOL); }

    // Same order as CREATE_TABLES. Themes are inserted without parents first,
    // then the UPDATE fills in parent_id, because some themes appear in the
    // CSV before their parent theme.
    static final Load[] LOADS = {
            new Load("theme", "themes.csv",
                    "INSERT INTO theme (id, name, parent_id) VALUES (?, ?, NULL)",
                    intCol(0), textCol(1)),
            new Load("theme (parent ids)", "themes.csv",
                    "UPDATE theme SET parent_id = ? WHERE id = ?",
                    intCol(2), intCol(0)),
            new Load("sets", "sets.csv",
                    "INSERT INTO sets (set_num, name, year, theme_id, num_parts) VALUES (?, ?, ?, ?, ?)",
                    textCol(0), textCol(1), intCol(2), intCol(3), intCol(4)),
            new Load("part_categories", "part_categories.csv",
                    "INSERT INTO part_categories (id, name) VALUES (?, ?)",
                    intCol(0), textCol(1)),
            new Load("colors", "colors.csv",
                    "INSERT INTO colors (id, name, rgb, is_trans, num_parts, num_sets, y1, y2) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    intCol(0), textCol(1), textCol(2), boolCol(3), intCol(4), intCol(5), textCol(6), textCol(7)),
            new Load("parts", "parts.csv",
                    "INSERT INTO parts (part_num, name, part_cat_id, part_material) VALUES (?, ?, ?, ?)",
                    textCol(0), textCol(1), intCol(2), textCol(3)),
            new Load("miniFig", "minifigs.csv",
                    "INSERT INTO miniFig (fig_num, name, num_parts) VALUES (?, ?, ?)",
                    textCol(0), textCol(1), intCol(2)),
            new Load("elements", "elements.csv",
                    "INSERT INTO elements (element_id, part_num, color_id, design_id) VALUES (?, ?, ?, ?)",
                    intCol(0), textCol(1), intCol(2), textCol(3)),
            new Load("inventories", "inventories.csv",
                    "INSERT INTO inventories (id, version, set_num) VALUES (?, ?, ?)",
                    intCol(0), intCol(1), textCol(2)),
            new Load("part_relationships", "part_relationships.csv",
                    "INSERT INTO part_relationships (rel_type, child_part_num, parent_part_num) VALUES (?, ?, ?)",
                    textCol(0), textCol(1), textCol(2)),
            new Load("inventory_minifig", "inventory_minifigs.csv",
                    "INSERT INTO inventory_minifig (inventory_id, fig_num, quantity) VALUES (?, ?, ?)",
                    intCol(0), textCol(1), intCol(2)),
            new Load("inventory_sets", "inventory_sets.csv",
                    "INSERT INTO inventory_sets (inventory_id, set_num, quantity) VALUES (?, ?, ?)",
                    intCol(0), textCol(1), intCol(2)),
            new Load("inventory_parts", "inventory_parts.csv",
                    "INSERT INTO inventory_parts (inventory_id, part_num, color_id, quantity, is_spare) VALUES (?, ?, ?, ?, ?)",
                    intCol(0), textCol(1), intCol(2), intCol(3), boolCol(4))
    };

    private final Connection connection;
    private final String schema;

    public DatabaseSetup(Connection connection) throws SQLException {
        this.connection = connection;
        this.schema = schemaOf(connection);
    }

    public static void main(String[] args) {
        boolean deleteOnly = args.length > 0 && args[0].equalsIgnoreCase("delete");
        try (Connection connection = connect()) {
            DatabaseSetup setup = new DatabaseSetup(connection);
            if (deleteOnly) {
                setup.deleteAll();
            } else {
                setup.repopulate();
            }
        } catch (SQLException | IOException e) {
            System.out.println("Setup failed: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * Opens a connection to uranium with the username and password in auth.cfg,
     * the same way as the course's demo project.
     */
    public static Connection connect() throws IOException, SQLException {
        Properties prop = new Properties();
        try (FileInputStream configFile = new FileInputStream("auth.cfg")) {
            prop.load(configFile);
        } catch (IOException e) {
            throw new IOException("Could not read auth.cfg (it needs username= and password= lines).");
        }

        String username = prop.getProperty("username");
        String password = prop.getProperty("password");
        if (username == null || password == null) {
            throw new IOException("Username or password missing from auth.cfg.");
        }

        String url = "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;"
                + "database=cs3380;"
                + "user=" + username + ";"
                + "password=" + password + ";"
                + "encrypt=false;"
                + "trustServerCertificate=false;"
                + "loginTimeout=30;";
        return DriverManager.getConnection(url);
    }

    /**
     * The schema this login owns (on uranium, the one named after the username).
     * Falls back to the login's default schema if it owns none.
     */
    public static String schemaOf(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        "SELECT COALESCE((SELECT TOP 1 name FROM sys.schemas WHERE principal_id = USER_ID() ORDER BY name),"
                                + " SCHEMA_NAME())")) {
            result.next();
            return result.getString(1);
        }
    }

    /** Puts the schema in front of every table name in the SQL, e.g. FROM sets becomes FROM [ariguzcd].sets. */
    public static String qualify(String sql, String schema) {
        String prefix = "[" + schema.replace("]", "]]") + "].";
        Matcher matcher = TABLE_REFERENCE.matcher(sql);
        return matcher.replaceAll(match -> Matcher.quoteReplacement(match.group(1) + " " + prefix + match.group(2)));
    }

    /** Drops every table, so the database is empty. */
    public void deleteAll() throws SQLException {
        System.out.println("Deleting all tables in schema " + schema + "...");
        try (Statement statement = connection.createStatement()) {
            for (String table : DROP_ORDER) {
                String name = "[" + schema.replace("]", "]]") + "]." + table;
                // OBJECT_ID works on every SQL Server version, unlike DROP TABLE IF EXISTS.
                statement.executeUpdate("IF OBJECT_ID('" + name.replace("'", "''") + "', 'U') IS NOT NULL DROP TABLE " + name);
            }
        }
        System.out.println("All tables deleted.");
    }

    /** Deletes everything, recreates the tables and loads every CSV in the cleaned folder. */
    public void repopulate() throws SQLException, IOException {
        checkDataFiles();
        long start = System.currentTimeMillis();

        deleteAll();
        createTables();
        for (Load load : LOADS) {
            loadTable(load);
        }

        long seconds = (System.currentTimeMillis() - start) / 1000;
        System.out.println("Database repopulated in " + seconds + " seconds.");
    }

    private void createTables() throws SQLException {
        System.out.println("Creating tables...");
        try (Statement statement = connection.createStatement()) {
            for (String sql : CREATE_TABLES) {
                statement.executeUpdate(qualify(sql, schema));
            }
        }
        System.out.println("Tables created.");
    }

    /**
     * Checks that every CSV exists and is real data, before anything is deleted.
     * Files stored with Git LFS are only small pointer files until "git lfs pull" runs.
     */
    static void checkDataFiles() throws IOException {
        for (Load load : LOADS) {
            String path = DATA_FOLDER + load.file;
            try (BufferedReader reader = new BufferedReader(new FileReader(path))) {
                String header = reader.readLine();
                if (header == null) {
                    throw new IOException(path + " is empty.");
                }
                if (header.startsWith("version https://git-lfs")) {
                    throw new IOException(path + " has not been downloaded yet. Run: git lfs pull");
                }
            } catch (java.io.FileNotFoundException e) {
                throw new IOException("Missing data file: " + path);
            }
        }
    }

    /** Reads one CSV and sends its rows to the database in batches. */
    private void loadTable(Load load) throws SQLException, IOException {
        String path = DATA_FOLDER + load.file;
        System.out.print("Loading " + load.table + "...");
        System.out.flush();

        boolean oldAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        int rows = 0;
        int lineNumber = 1;

        try (BufferedReader reader = new BufferedReader(new FileReader(path));
                PreparedStatement statement = connection.prepareStatement(qualify(load.sql, schema))) {
            reader.readLine(); // header
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = parseCsvLine(line);

                // UPDATE theme parent: skip themes that have no parent.
                if (load.sql.startsWith("UPDATE") && valueAt(fields, load.columns[0].index).isEmpty()) {
                    continue;
                }

                try {
                    bindRow(statement, fields, load.columns);
                } catch (NumberFormatException e) {
                    throw new IOException(path + " line " + lineNumber + ": not a number (" + e.getMessage() + ")");
                }
                statement.addBatch();
                rows++;

                if (rows % BATCH_SIZE == 0) {
                    statement.executeBatch();
                    connection.commit();
                }
                if (rows % PROGRESS_EVERY == 0) {
                    System.out.print(" " + rows);
                    System.out.flush();
                }
            }
            statement.executeBatch();
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            System.out.println();
            throw new SQLException("Loading " + load.table + " failed near " + path + " line " + lineNumber
                    + ": " + e.getMessage(), e);
        } catch (IOException e) {
            connection.rollback();
            System.out.println();
            throw e;
        } finally {
            connection.setAutoCommit(oldAutoCommit);
        }

        System.out.println(" done (" + rows + " rows)");
    }

    /** Sets each ? in the statement from the matching CSV field. */
    static void bindRow(PreparedStatement statement, String[] fields, Column[] columns) throws SQLException {
        for (int i = 0; i < columns.length; i++) {
            String value = valueAt(fields, columns[i].index);
            int parameter = i + 1;
            switch (columns[i].kind) {
                case INT:
                    if (value.isEmpty()) {
                        statement.setNull(parameter, Types.INTEGER);
                    } else {
                        // Some ids were saved as "12.0" during cleaning.
                        statement.setInt(parameter, (int) Double.parseDouble(value));
                    }
                    break;
                case BOOL:
                    if (value.isEmpty()) {
                        statement.setNull(parameter, Types.BIT);
                    } else if (value.equalsIgnoreCase("true") || value.equals("1")) {
                        statement.setBoolean(parameter, true);
                    } else if (value.equalsIgnoreCase("false") || value.equals("0")) {
                        statement.setBoolean(parameter, false);
                    } else {
                        throw new NumberFormatException("expected True or False but found \"" + value + "\"");
                    }
                    break;
                case TEXT:
                    if (value.isEmpty()) {
                        statement.setNull(parameter, Types.VARCHAR);
                    } else {
                        statement.setString(parameter, value);
                    }
                    break;
            }
        }
    }

    private static String valueAt(String[] fields, int index) {
        return index < fields.length ? fields[index].trim() : "";
    }

    /** Splits one CSV line, keeping commas and "" escapes inside quoted fields (same rules as parse.java). */
    static String[] parseCsvLine(String line) throws IOException {
        ArrayList<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char current = line.charAt(i);
            if (current == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (current == ',' && !inQuotes) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(current);
            }
        }

        if (inQuotes) {
            throw new IOException("Malformed CSV row (unmatched quote): " + line);
        }
        fields.add(field.toString());
        return fields.toArray(new String[0]);
    }
}

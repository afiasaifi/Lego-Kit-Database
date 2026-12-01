import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.sql.PreparedStatement;

import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.Scanner;
import java.sql.Types;

public class parse {
    private static String[] parseCsvLine(String line) throws IOException {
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
            throw new IOException("Malformed CSV row: unmatched quote.");
        }
        fields.add(field.toString());
        return fields.toArray(new String[0]);
    }

    // try{
    // static String url =
    // "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;databaseName=YOUR_DB_NAME;encrypt=true;trustServerCertificate=true;";
    // static Connection connection = DriverManager.getConnection(url, "YOUR_USER",
    // "YOUR_PASSWORD");

    // }catch(SQLException e){

    // }

    public static void main(String[] args) throws Exception {
        String OUTPUT = "Create.sql";

        // MyDatabase db = new MyDatabase();
        try (FileWriter fw = new FileWriter(OUTPUT, false)) {
            createTables(fw, OUTPUT);
            populateTables(fw, OUTPUT);
            fw.close();
        } catch (IOException e) {
            System.out.print(e.getMessage());
        }
        /*
         * try{
         * FileReader fr = new FileReader(filename);
         * BufferedReader trainManageReader = new BufferedReader(frr);
         * 
         * }catch(IOException e){
         * System.out.print(e.getMessage());
         * }
         */

    }

    /**
     * Returns the sql query to create a theme
     */
    public static String createThemes() {
        String createTheme = "CREATE TABLE theme(\n" +
                "id integer PRIMARY KEY,\n" +
                "name varchar(100),\n" +
                "parent_id integer REFERENCES theme(id) \n" +
                ");\n";
        return createTheme;
    }

    /**
     * Returns the sql query to create a set
     */
    private static String createSets() {
        String createSet = "CREATE TABLE sets( \n" +
                "set_num varchar(100) PRIMARY KEY ,\n" +
                "name varchar(200),\n" +
                "year integer,\n" +
                "theme_id integer REFERENCES theme(id),\n" +
                "num_parts integer \n" +
                ");\n";
        return createSet;
    }

    /**
     * Returns the sql query to create parts
     */
    private static String createParts() {
        String createPart = "CREATE TABLE parts(\n" +
                "part_num varchar(20) PRIMARY KEY,\n" +
                "name varchar(300),\n" +
                "part_cat_id integer REFERENCES part_categories(id),\n" +
                "part_material varchar(400) \n" +
                ");\n";
        return createPart;
    }

    /**
     * Returns the sql query to create a part category
     */
    private static String createPartCategories() {
        String createPartCategory = "CREATE TABLE part_categories(\n" +
                "id integer PRIMARY KEY,\n" +
                "name varchar(100) \n" +
                ");\n";
        return createPartCategory;
    }

    /**
     * Returns the sql query to create relation between part and itself
     */
    private static String createPartRelationships() {
        String createPartRelationship = "CREATE TABLE part_relationships(\n" +
                "part_rel_id integer PRIMARY KEY IDENTITY(1,1),\n" +
                "rel_type varchar(1), \n" +
                "child_part_num varchar(20) REFERENCES parts(part_num), \n" +
                "parent_part_num varchar(20) REFERENCES parts(part_num) \n" +
                ");\n";
        return createPartRelationship;
    }

    /**
     * Returns the sql query to create a mini fig
     */
    private static String createMiniFigs() {
        String createSet = "CREATE TABLE miniFig(\n" +
                "fig_num varchar(10) PRIMARY KEY,\n" +
                "name varchar(200), \n" +
                "num_parts integer \n" +
                ");\n";
        return createSet;
    }

    // /**
    //  * Returns the sql query to create a color
    //  */
    // private static String createColors() {
    //     String createColour = "CREATE TABLE color(\n" +
    //             "id integer PRIMARY KEY,\n" +
    //             "name varchar(100),\n" +
    //             "rgb varchar(10),\n" +
    //             "num_parts integer ,\n" +
    //             "num_sets integer,\n" +
    //             "is_trans bit,\n" +
    //             "y1 varchar(100),\n" +
    //             "y2 varchar(100) \n" +
    //             ");\n";
    //     return createColour;
    // }

    /**
     * Returns the sql query to create a Colors table.
     */
    private static String createColors() {
        String createColors = "CREATE TABLE colors(\n"+
                            "\tid integer PRIMARY KEY,\n"+
                            "\tname varchar(100),\n"+
                            "\trgb varchar(10),\n"+
                            "\tis_trans bit,\n"+
                            "\tnum_parts integer,\n"+
                            "\tnum_sets integer,\n"+
                            "\ty1 varchar(100),\n"+
                            "\ty2 varchar(100) \n"+
                            ");\n";

        return createColors;
    }

    /**
     * Returns the sql query to create an Elements table.
     */
    private static String createElements() {
        String createElement = "CREATE TABLE elements(\n" +
                          "\telement_id integer PRIMARY KEY,\n"+
                          "\tpart_num varchar(20) REFERENCES parts(part_num),\n"+
                          "\tcolor_id integer REFERENCES colors(id),\n"+
                          "\tdesign_id varchar(100)\n"+
                          ");\n";
        return createElement;
    }

    /**
     * Returns the sql query to create an Inventories table.
     */
    private static String createInventories() {
        String createInventories = "CREATE TABLE inventories(\n"+
                            "\tid integer PRIMARY KEY,\n"+
                            "\tversion integer,\n"+
                            "\tset_num varchar(100) REFERENCES sets(set_num) \n"+
                            ");\n";
        return createInventories;
    }

    /**
     * Returns the sql query to create a inventory of mini fig in a set
     */
    private static String createInventoryMinifigs() {

        String createInventoryMini = "CREATE TABLE inventory_minifig(\n" +
                "inventory_minifig_id integer PRIMARY KEY IDENTITY(1,1),\n" +
                "inventory_id integer REFERENCES inventories(id),\n" +
                "fig_num varchar(10)  REFERENCES miniFig(fig_num), \n" +
                "quantity integer \n" +
                ");\n";
        return createInventoryMini;
    }

    /**
     * Returns the sql query to create a inventory for part
     */
    private static String createInventoryParts() {
        String createInventoryPart = "CREATE TABLE inventory_parts(\n" +
                "inventory_part_id integer PRIMARY KEY IDENTITY(1,1),\n" +
                "inventory_id integer REFERENCES inventories(id),\n" +
                "part_num varchar(20) REFERENCES parts(part_num), \n" +
                "color_id integer REFERENCES colors(id), \n" +
                "quantity integer," +
                "is_spare bit  \n" +
                ");\n";
        return createInventoryPart;
    }

    /**
     * Returns the sql query to create a inventory for set
     */
    private static String createInventorySets() {

        String createInventorySet = "CREATE TABLE inventory_sets(\n" +
                "inventory_set_id integer PRIMARY KEY IDENTITY(1,1),\n" +
                "inventory_id integer REFERENCES inventories(id),\n" +
                "set_num varchar(100) REFERENCES sets(set_num),\n" +
                "quantity integer" +
                ");\n";
        return createInventorySet;
    }

    /**
     * Makes a sql file containing the tables
     */
    public static void createTables(FileWriter fr, String filename) throws IOException {
        String toConcatenate = "\n" + createThemes() + "\n" + createSets()
                            + "\n" + createPartCategories() + "\n" + createColors()
                            + "\n" + createParts() + "\n" + createMiniFigs()
                            + "\n" + createElements() + "\n" + createInventories()
                            + "\n" + createPartRelationships()
                            + "\n" + createInventoryParts() + "\n" + createInventorySets()
                            + "\n" + createInventoryMinifigs() + "\n";
        try {
            fr.write(toConcatenate);
        } catch (IOException e) {
            throw new IOException("Error writing to Create.sql: " + e.getMessage() + "].");
        }
    }

    /**
     * Writes all the SQL inserts for the different tables
     */
    public static void populateTables(FileWriter fw, String OUTPUT) throws IOException {
        try {
            insertThemes(fw, OUTPUT);
            insertSets(fw, OUTPUT);
            insertPartCat(fw, OUTPUT);
            insertColors(fw, OUTPUT);
            insertParts(fw, OUTPUT);
            insertMinifig(fw, OUTPUT);
            insertElements(fw, OUTPUT);
            insertInventories(fw, OUTPUT);
            insertPartRel(fw, OUTPUT);
            insertInventoryMinifigs(fw, OUTPUT);
            insertInventorySets(fw, OUTPUT);
            insertInventoryParts(fw, OUTPUT);
        } catch (IOException e) {
            throw new IOException("Error writing to Create.sql: " + e.getMessage() + "].");
        }
    }

    /**
     * Takes a filewriter and the file ouput name
     * Writes all the SQL inserts for theme into the Output name
     */
    public static void insertThemes(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/themes.csv";
        try {
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- Theme inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String cols[] = parseCsvLine(line);

                    int id = Integer.parseInt(cols[0].trim());
                    String name = cols[1].trim().replace("'", "''");
                    String parent = "";
                    if (cols.length > 2) {
                        parent = cols[2].trim();
                    }
                    String parentSql;
                    if (parent.isBlank()) {
                        parentSql = "NULL";
                    } else {
                        int parentId = (int) Double.parseDouble(parent);
                        parentSql = Integer.toString(parentId);

                    }

                    fw.write(
                            "INSERT INTO theme (id, name, parent_id) VALUES (" +
                                    id + ", '" + name + "', " + parentSql + ");\n");

                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Takes a filewriter and the file ouput name
     * Writes all the SQL inserts for sets into the Output name
     */
    public static void insertSets(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/sets.csv";
        long count = 1;

        try {
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- set inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String cols[] = parseCsvLine(line);

                    String setNum = cols[0].trim().replace("'", "''");
                    String name = cols[1].trim().replace("'", "''");
                    int year = Integer.parseInt(cols[2].trim());
                    int themeId = Integer.parseInt(cols[3].trim());
                    int numParts = Integer.parseInt(cols[4].trim());
                    count++;

                    fw.write(
                            "INSERT INTO sets (set_num, name,year,theme_id,num_parts) VALUES (" +
                                    "'" + setNum + "', '" + name + "', " + year + ", " + themeId + ", " + numParts
                                    + ");\n");

                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Takes a filewriter and the file ouput name
     * Writes all the SQL inserts for minifig into the Output name
     */
    public static void insertMinifig(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/minifigs.csv";

        long count = 1;
        try {
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- minifig inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String cols[] = parseCsvLine(line);

                    String figNum = cols[0].trim().replace("'", "''");
                    String name = cols[1].trim().replace("'", "''");
                    int numParts = Integer.parseInt(cols[2].trim());
                    count++;

                    fw.write(
                            "INSERT INTO miniFig (fig_num, name,num_parts) VALUES (" + "'" +
                                    figNum + "', '" + name + "', " + numParts + ");\n");
                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Takes a filewriter and the file ouput name
     * Writes all the SQL inserts for parts into the Output name
     */
    public static void insertParts(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/parts.csv";
        long count = 1;
        try {
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- parts inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String cols[] = parseCsvLine(line);

                    String partNum = cols[0].trim().replace("'", "''");
                    String name = cols[1].trim().replace("'", "''");
                    int partCatId = Integer.parseInt(cols[2].trim());
                    String partMaterial = cols[3].trim().replace("'", "''");
                    String materialSQL = null;
                    if (!partMaterial.isEmpty()) {
                        fw.write(
                                "INSERT INTO parts (part_num, name,part_cat_id, part_material) VALUES (" + "'" +
                                        partNum + "', '" + name + "', " + partCatId + ", '" + partMaterial + "');\n");
                    } else {
                        fw.write(
                                "INSERT INTO parts (part_num, name,part_cat_id, part_material) VALUES (" + "'" +
                                        partNum + "', '" + name + "', " + partCatId + ", " + materialSQL + ");\n");
                    }

                    count++;

                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Takes a filewriter and the file ouput name
     * Writes all the SQL inserts for part relationship into the Output name
     */
    public static void insertPartRel(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/part_relationships.csv";
        long count = 1;
        try {
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- part relationship inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String cols[] = parseCsvLine(line);

                    String relType = cols[0].trim().replace("'", "''");
                    String childPartNum = cols[1].trim().replace("'", "''");
                    String parentPartNum = cols[2].trim().replace("'", "''");

                    count++;
                   
                    fw.write(
                            "INSERT INTO part_relationships (rel_type,child_part_num, parent_part_num) VALUES (" +
                                    "'" + relType + "', '" + childPartNum + "', '" + parentPartNum + "');\n");
                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Takes a filewriter and the file ouput name
     * Writes all the SQL inserts for part categories into the Output name
     */
    public static void insertPartCat(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/part_categories.csv";
        long count = 1;
        try {
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- part categories inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String cols[] = parseCsvLine(line);
                    int Id = Integer.parseInt(cols[0].trim());
                    String name = cols[1].trim().replace("'", "''");

                    count++;
                   
                    fw.write(
                            "INSERT INTO part_categories (id,name) VALUES (" +
                                    Id + ", '" + name + "');\n");
                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Writes SQL inserts for inventory minifigs 
     */
    public static void insertInventoryMinifigs(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/inventory_minifigs.csv";
        try (BufferedReader br = new BufferedReader(new FileReader(tableFile))) {
            fw.write("\n-- inventory minifig inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String[] cols = parseCsvLine(line);
                    String figNum = cols[1].trim().replace("'", "''");
                    int inventoryId = Integer.parseInt(cols[0].trim());
                    int quantity = Integer.parseInt(cols[2].trim());

                    fw.write("INSERT INTO inventory_minifig (inventory_id, fig_num, quantity) VALUES (" +
                            inventoryId + ", '" + figNum + "', " + quantity + ");\n");
                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Writes SQL inserts for inventory parts 
     */
    public static void insertInventoryParts(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/inventory_parts.csv";
        try (BufferedReader br = new BufferedReader(new FileReader(tableFile))) {
            fw.write("\n-- inventory part inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String[] cols = parseCsvLine(line);
                    int inventoryId = Integer.parseInt(cols[0].trim());
                    String partNum = cols[1].trim().replace("'", "''");
                    int colorId = Integer.parseInt(cols[2].trim());
                    int quantity = Integer.parseInt(cols[3].trim());
                    String spareValue = cols[4].trim();
                    if (!spareValue.equalsIgnoreCase("true") && !spareValue.equalsIgnoreCase("false")) {
                        throw new IOException("Invalid is_spare value: " + spareValue);
                    }
                    int isSpare = Boolean.parseBoolean(spareValue) ? 1 : 0;

                    fw.write("INSERT INTO inventory_parts " +
                            "(inventory_id, part_num, color_id, quantity, is_spare) VALUES (" +
                            inventoryId + ", '" + partNum + "', " + colorId + ", " + quantity + ", " +
                            isSpare + ");\n");
                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Writes SQL inserts for inventory sets
     */
    public static void insertInventorySets(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/inventory_sets.csv";
        try (BufferedReader br = new BufferedReader(new FileReader(tableFile))) {
            fw.write("\n-- inventory set inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isBlank()) {
                    String[] cols = parseCsvLine(line);
                    int inventoryId = Integer.parseInt(cols[0].trim());
                    String setNum = cols[1].trim().replace("'", "''");
                    int quantity = Integer.parseInt(cols[2].trim());

                    fw.write("INSERT INTO inventory_sets (inventory_id, set_num, quantity) VALUES (" +
                            inventoryId + ", '" + setNum + "', " + quantity + ");\n");
                }
            }
        } catch (IOException e) {
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Writes SQL inserts for colors.
     */
    public static void insertColors(FileWriter fw, String OUTPUT) throws IOException {
        String tableFile = "./cleaned/colors.csv";
        // long count = 1;

        try{
        fw.write("\n--color inserts\n");

        BufferedReader br = new BufferedReader(new FileReader(tableFile));
        br.readLine();

        String line;
        while ((line = br.readLine()) != null) {

            if( !line.isBlank()){
                String cols[] = parseCsvLine(line);

                int id = Integer.parseInt(cols[0].trim());
                String name = cols[1].trim().replace("'", "''");
                String rgb = cols[2].trim().replace("'", "''");
                int is_trans = Boolean.parseBoolean(cols[3].trim()) ? 1 : 0;
                int num_parts = Integer.parseInt(cols[4].trim());
                int num_sets = Integer.parseInt(cols[5].trim());
                String y1 = cols[6].trim().replace("'", "''");
                String y2 = cols[7].trim().replace("'", "''");

                fw.write(
                    "INSERT INTO colors (id, name, rgb, is_trans, num_parts, num_sets, y1, y2) VALUES (" +
                    id + ", '" + name + "', '" + rgb + "', "+ is_trans + ", " + num_parts + ", " + num_sets + ", '" + y1 + "', '" + y2 + "');\n"
                );
            }
        }
        br.close();
        } catch(IOException e){
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Writes SQL inserts for elements.
     */
    public static void insertElements(FileWriter fw, String OUTPUT) throws IOException{
        String tableFile = "./cleaned/elements.csv";
        // long count = 1;

        try{
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n--Element inserts\n");
            br.readLine();

            String line;
            while ((line = br.readLine()) != null) {
            if( !line.isBlank()){
                String cols[] = parseCsvLine(line);

                int element_id = Integer.parseInt(cols[0].trim());
                String part_num = cols[1].trim();
                int color_id = Integer.parseInt(cols[2].trim());

                String designId = cols[3].trim().replace("'", "''");
                String designIdSql = designId.isEmpty() ? "NULL" : "'" + designId + "'";


                fw.write(
                    "INSERT INTO elements (element_id, part_num, color_id, design_id) VALUES (" +
                    element_id + ", '" + part_num + "', " + color_id + ", " + designIdSql + ");\n"
                );
            }
            }
            br.close();
        }
        catch(IOException e){
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

    /**
     * Writes SQL inserts for inventories.
     */
    public static void insertInventories(FileWriter fw, String OUTPUT) throws IOException{
        String tableFile = "./cleaned/inventories.csv";
        // long count = 1;

        try{

        BufferedReader br = new BufferedReader(new FileReader(tableFile));
        fw.write("\n--inserts inventories\n");
        br.readLine();

        String line;
        while ((line = br.readLine()) != null) {

            if( !line.isBlank()){
            String cols[] = parseCsvLine(line);

            int id = Integer.parseInt(cols[0].trim());
            int version = Integer.parseInt(cols[1].trim());
            String setNum = cols[2].trim().replace("'", "''");
            String setNumSql = setNum.isEmpty() ? "NULL" : "'" + setNum + "'";

        
            fw.write(
                "INSERT INTO inventories (id,version,set_num) VALUES (" +
                id + ", " + version + ", " + setNumSql + ");\n"
            );
            }
        }
        br.close();
        }
        catch(IOException e){
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }
}

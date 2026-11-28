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
import java.util.Scanner;
import java.sql.Types;


public class parse {
    // try{
    //     static String url = "jdbc:sqlserver://uranium.cs.umanitoba.ca:1433;databaseName=YOUR_DB_NAME;encrypt=true;trustServerCertificate=true;";
    //     static Connection connection = DriverManager.getConnection(url, "YOUR_USER", "YOUR_PASSWORD");
    
    // }catch(SQLException e){

    // }
    
    
    public static void main(String[] args) throws Exception {
        String OUTPUT = "Create.sql";
        FileWriter fw = new FileWriter(OUTPUT,true);
        //MyDatabase db = new MyDatabase();
        try{
            createTables(fw,OUTPUT);
            populateTables(fw,OUTPUT);
            fw.close();
        }catch(IOException e){
            System.out.print(e.getMessage());
        }
        /*try{
        FileReader fr = new FileReader(filename);
        BufferedReader trainManageReader = new BufferedReader(frr);

    }catch(IOException e){
        System.out.print(e.getMessage());
    } */
		
	}
    /**
     * Returns the sql query to create a theme 
     */
    public static  String createThemes(){
        String createTheme = "CREATE TABLE theme(\n"+
        "id integer PRIMARY KEY,\n"+
        "name varchar(100),\n"+
        "parent_id integer REFERENCES theme(id) \n"+ 
        ");\n";
        return createTheme;
    }
    /**
     * Returns the sql query to create a set 
     */
    private static String createSets(){
        String createSet = "CREATE TABLE sets( \n"+
        "set_num varchar(100) PRIMARY KEY ,\n"+
        "name varchar(200),\n"+
        "year integer,\n"+
        "theme_id integer REFERENCES theme(id),\n"+
        "num_parts integer \n"+ 
        ");\n";
        return createSet;
    }
    /**
     * Returns the sql query to create parts 
     */
    private static String createParts(){
        String createPart = "CREATE TABLE parts(\n"+
        "part_num varchar(20) PRIMARY KEY,\n"+
        "name varchar(300),\n"+
        "part_cat_id integer REFERENCES part_categories(id),\n"+
        "part_material varchar(400) \n"+
        ");\n";
        return createPart;
    }
    /**
     * Returns the sql query to create a part category 
     */
    private static String createPartCategories(){
        String createPartCategory = "CREATE TABLE part_categories(\n"+
        "id integer PRIMARY KEY,\n"+
        "name varchar(100) \n"+
        ");\n";
        return createPartCategory;
    }

    /**
     * Returns the sql query to create relation between part and itself
     */
    private static String createPartRelationships(){
        String createPartRelationship = "CREATE TABLE part_relationships(\n"+
        "part_rel_id integer PRIMARY KEY IDENTITY(1,1),\n"+
        "rel_type varchar(1), \n"+
        "child_part_num varchar(20) REFERENCES parts(part_num), \n"+
        "parent_part_num varchar(20) REFERENCES parts(part_num) \n"+
        ");\n";
        return createPartRelationship;
    }
    /**
     * Returns the sql query to create a mini fig 
     */
    private static String createMiniFigs(){
        String createSet = "CREATE TABLE miniFig(\n"+
        "fig_num varchar(10) PRIMARY KEY,\n"+
        "name varchar(200), \n"+
        "num_parts integer \n"+ 
        ");\n";
        return createSet;
    }
    /**
     * Returns the sql query to create a color 
     */
    private static String createColors(){
        String createColour = "CREATE TABLE color(\n"+
        "id integer PRIMARY KEY,\n"+
        "name varchar(100),\n"+
        "rgb varchar(10),\n"+
        "num_parts integer ,\n"+
        "num_sets integer,\n"+
        "is_trans bit,\n"+
        "y1 varchar(100),\n"+
        "y2 varchar(100) \n"+
        ");\n";
        return createColour;
    }
    /**
     * Returns the sql query to create an inventory 
     */
    private static String createInventories(){
        String createInventory = "CREATE TABLE inventory(\n"+
        "id integer PRIMARY KEY,\n"+
        "version integer,\n"+
        "set_num varchar(100) REFERENCES sets(set_num) \n"+
        ");\n";
        return createInventory;
    }
    /**
     * Returns the sql query to create a inventory of mini fig in a set 
     */
    private static String createInventoryMinifigs(){
   
        String createInventoryMini = "CREATE TABLE inventory_minifig(\n"+
        "inventory_minifig_id integer PRIMARY KEY,\n"+
        "inventory_id integer REFERENCES inventory(id),\n"+
        "fig_num varchar(10)  REFERENCES miniFig(fig_num), \n"+
        "quantity integer \n"+
        ");\n";
        return createInventoryMini;
    }
    /**
     * Returns the sql query to create a inventory for part 
     */
    private static String createInventoryParts(){
        String createInventoryPart = "CREATE TABLE inventory_parts(\n"+
        "inventory_part_id integer PRIMARY KEY,\n"+
        "inventory_id integer REFERENCES inventory(id),\n"+
        "part_num varchar(20) REFERENCES parts(part_num), \n"+
        "color_id integer REFERENCES color(id), \n"+
        "quantity integer,"+
        "is_spare bit  \n"+
        ");\n";
        return createInventoryPart;
    }
    /**
     * Returns the sql query to create a inventory for set 
     */
    private static String createInventorySets(){
        
        String createInventorySet = "CREATE TABLE inventory_sets(\n"+
        "inventory_set_id integer PRIMARY KEY IDENTITY(1,1),\n"+
        "inventory_id integer REFERENCES inventory(id),\n"+
        "set_num varchar(100) REFERENCES sets(set_num),\n"+
        "quantity integer"+
        ");\n";
        return createInventorySet;
    }

    /**
     * Returns the sql query to create an element 
     */
    private static String createElements(){
        String createElement = "CREATE TABLE element(\n"+
        "element_id integer PRIMARY KEY,\n"+
        "part_num varchar(20) REFERENCES parts(part_num) ,\n"+
        "color_id integer REFERENCES color(id) ,\n"+
        "design_id integer \n"+
        ");\n";
        return createElement;
    }

    /**
     * Makes a sql file containing the tables 
     */
    public static void createTables(FileWriter fr,String filename) throws IOException{
            String toConcatenate = "\n"+ createThemes()+ "\n"+ createSets()+"\n"+createPartCategories()+"\n"+createColors()+"\n"+createParts()+"\n"+ createMiniFigs()
            + "\n"+createElements()+"\n"+"\n"+createInventories()+"\n"+ createPartRelationships()+"\n"+ createInventoryParts()
            + "\n"+ createInventorySets()+"\n"+ createInventoryMinifigs()+"\n";
        try {
            fr.write(toConcatenate);
        } catch (IOException e) {
            //fr.close();
            throw new IOException("Error writing to Create.sql: " + e.getMessage() + "].");
        }
    } 
    public static void populateTables(FileWriter fw,String OUTPUT) throws IOException{
        try{
            InsertThemes(fw,OUTPUT);
            InsertSets(fw,OUTPUT);
            // populateThemes(connection,"themes.csv",OUTPUT);
        }catch(IOException e){
            
            throw new IOException("Error writing to Create.sql: " + e.getMessage() + "].");
        }
        // }catch(SQLException e){
        //     System.out.println(e.getMessage());
        // }
        
        //String setTable ="sets.csv";
    }

    public static void populateSet(String filename) throws IOException{
        try{
            BufferedReader br = new BufferedReader(new FileReader(filename));
            //PreparedStatement ps = con.prepareStatement(sql);
            //FileWriter fw = new FileWriter(OUTPUT);
        } catch (IOException e) {
            throw new IOException("Error reading"+ filename + "+ " + e.getMessage() + ".");
        }
    }
    public static void InsertThemes(FileWriter fw, String OUTPUT)throws IOException{
        String tableFile="themes.csv";
        try{
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- Theme inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if( !line.isBlank()){
                    String cols[]= line.split(",",-1);

                    int id = Integer.parseInt(cols[0].trim());
                    String name = cols[1].trim().replace("'", "''");
                    String parent ="";
                    if(cols.length>2){
                        parent = cols[2].trim();
                    }
                    String parentSql;
                    if(parent.isBlank()){
                        parentSql="NULL";
                    }else{
                        int parentId = (int) Double.parseDouble(parent);
                        parentSql = Integer.toString(parentId);
            
                    }

                    fw.write(
                        "INSERT INTO theme (id, name, parent_id) VALUES (" +
                        id + ", '" + name + "', " + parentSql + ");\n"
                    );

                }
            }
        }
        catch(IOException e){
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }
    public static void InsertSets(FileWriter fw, String OUTPUT)throws IOException{
        String tableFile="sets.csv";
        long count=1;
        try{
            BufferedReader br = new BufferedReader(new FileReader(tableFile));
            fw.write("\n-- set inserts\n");
            br.readLine();
            String line;
            while ((line = br.readLine()) != null) {
                if( !line.isBlank()){
                    String cols[]= line.split(",",-1);

                    String setNum = cols[0].trim().replace("'", "''");
                    String name = cols[1].trim().replace("'", "''");
                    int themeId = Integer.parseInt(cols[2].trim());
                    int numParts = Integer.parseInt(cols[3].trim());
                   count++;
                 System.out.println("nO ERROR AT "+ (count+1));

                    fw.write(
                        "INSERT INTO set (set_num, name,theme_id,num_parts) VALUES (" +
                        setNum + ", '" + name + "', " + themeId + "', "+ numParts + ");\n"
                    );

                }
            }
        }
        catch(IOException e){
            throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
        }
    }

}
//     public static void populateThemes(FileWriter fw,Connection connect,String filename, String OUTPUT)throws IOException, SQLException{
//         String sql = "INSERT INTO theme (id, name, parent_id) VALUES (?, ?, ?)";
//         int batchSize = 500;
//         int count = 0;

//         boolean previousAutoCommit = connect.getAutoCommit();
//         connect.setAutoCommit(false);

//         try{
//             BufferedReader br = new BufferedReader(new FileReader(filename));
//             PreparedStatement ps = connect.prepareStatement(sql);

//             String line = br.readLine(); // skip header: id,name,parent_id
//             while ((line = br.readLine()) != null) {
//                 if(!line.isBlank()){
//                     String cols[] = line.split(",");

//                     int id = Integer.parseInt(cols[0].trim());
//                     String name = cols[1].trim();
//                     String parent ="";
//                     if(cols.length > 2){
//                         parent = cols[2].trim();
//                     } 

//                     ps.setInt(1, id);
//                     ps.setString(2, name);

//                     if (parent.isEmpty()) {
//                         ps.setNull(3, Types.INTEGER);
//                     } else {
//                         // Handle float-like strings such as "1.0" if present
//                         int parentId = (int) Double.parseDouble(parent);
//                         ps.setInt(3, parentId);
//                     }
//                     ps.addBatch();
//                     count++;

//                     if (count % batchSize == 0) {
//                         ps.executeBatch();
//                         connection.commit();
//                     }
//                     fw.write(sql);
//                 }else{
                   
//                 }
               
//             }
//             ps.executeBatch();
//             connection.commit();

//             //con.setAutoCommit(true);

//         } catch (SQLException e) {
//             connect.rollback();
//             throw e;
//         }catch(IOException m){
//             throw m;
//         }finally {
//             connection.setAutoCommit(previousAutoCommit);
//         }
//     }
// }
/*
try {
            FileReader frr = new FileReader(filename);
            BufferedReader trainManageReader = new BufferedReader(frr);
            String line = trainManageReader.readLine().trim();
            int i = 0;
            while (line != null) {
                if (validate(line)) {// if the length is correct
                    String[] lineSplit = line.split(";");
                    // then extract
                    try {
                        String trainName = lineSplit[0].trim();// name is in the first part
                        Schedule schedule = new Schedule(lineSplit[1].trim());// schedule second

                        trains[i] = new Train(trainName, schedule);// add the train at that position
                    } catch (IllegalArgumentException e) {
                        System.out.println("Error: constructor input invalid " + e.getMessage());
                    } catch (BadScheduleException e) {
                        throw new IOException(
                                "Error reading schedule train: (" + trains[i].getName() + "): " + e.getMessage() + ".");
                    } catch (BadTrainException e) {
                        System.out.println("Error with train details (" + trains[i].getName() + "): " + e.getMessage());
                    } catch (ArrayIndexOutOfBoundsException e) {
                        // why is this happening
                    }
                    i++;

                }
                line = trainManageReader.readLine();// takin in next line
                if (line != null) {// if the line isnt null then trim ends
                    line = line.trim();
                }
                trainManageReader.close();
            }
            trainManageReader.close();
        } catch (IOException e) {
            throw new IOException("Error reading schedule file: [" + e.getMessage() + ".");
        } */
        /*theme (themes.csv — 496 rows; note parent_id can be NULL for top-level themes, so insert rows or handle nullable parent_id cleanly)
part_categories (part_categories.csv — 76 rows)
sets (sets.csv — 28,444 rows; depends on theme)
parts (parts.csv — 64,826 rows; depends on part_categories)
minifigs (minifigs.csv — 17,276 rows)
inventories (inventories.csv — 47,671 rows; depends on sets)
part_relationships (part_relationships.csv — 37,525 rows; depends on parts)
inventory_sets (inventory_sets.csv — 5,212 rows; depends on inventories and sets)
inventory_minifigs (inventory_minifigs.csv — 25,884 rows; depends on inventories and minifigs) */


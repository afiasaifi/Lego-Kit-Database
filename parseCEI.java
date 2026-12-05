import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.BufferedReader;


public class parseCEI {    
  public static void main(String[] args) throws Exception {

    convertColors("./cleaned/colors.csv", "./sql/colors.sql");
    convertElements("./cleaned/elements.csv", "./sql/elements.sql");
    convertInventories("./cleaned/inventories.csv", "./sql/inventories.sql");

	}


// -------------- CONVERTING COLORS --------------------
  public static void convertColors(String readFile, String writeFile) {
    try{
      FileWriter fw = new FileWriter(writeFile,true);

      createColors(fw);
      insertColors(readFile, fw);

      fw.close();

    } catch(IOException e){
      System.out.print(e.getMessage());
    }
  }

  /**
   * Returns the sql query to create a color 
   */
  private static void createColors(FileWriter fw) throws IOException {
    fw.write("--create colors table\n");

    String statement = "CREATE TABLE colors(\n"+
                          "\tid integer PRIMARY KEY,\n"+
                          "\tame varchar(100),\n"+
                          "\trgb varchar(10),\n"+
                          "\tnum_parts integer ,\n"+
                          "\tnum_sets integer,\n"+
                          "\tis_trans bit,\n"+
                          "\ty1 varchar(100),\n"+
                          "\ty2 varchar(100) \n"+
                          ");\n";

    fw.write(statement);
  }

  public static void insertColors(String readFile, FileWriter fw) throws IOException{
      long count = 1;

      try{
          fw.write("\n-- colors inserts\n");

          BufferedReader br = new BufferedReader(new FileReader(readFile));
          br.readLine();

          String line;
          while ((line = br.readLine()) != null) {
              
              if( !line.isBlank()){
                  String cols[]= line.split(",",-1);

                  int id = Integer.parseInt(cols[0].trim());
                  String name = cols[1].trim();
                  String rgb = cols[2].trim();
                  String is_trans = cols[3].trim();
                  int num_parts = Integer.parseInt(cols[4].trim());
                  int num_sets = Integer.parseInt(cols[5].trim());
                  String y1 = cols[6].trim();
                  String y2 = cols[7].trim();

                  count++;

                  System.out.println("NO ERROR AT "+ (count+1));

                  fw.write(
                      "INSERT INTO colors (id,name,rgb,is_trans,num_parts,num_sets,y1,y2) VALUES (" +
                      id + ", '" + name + "', " + rgb + "', "+ is_trans + "," + num_parts + "," + num_sets + "," + y1 + "," + y2 + ");\n"
                  );
              }
          }
      }
      catch(IOException e){
        throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
      }
  }


// -------------- CONVERTING ELEMENTS --------------------


  public static void convertElements(String readFile, String writeFile) {
    try{
      FileWriter fw = new FileWriter(writeFile,true);

      createElements(fw);
      insertElements(readFile, fw);

      fw.close();

    } catch(IOException e){
      System.out.print(e.getMessage());
    }
  }

  /**
   * Returns the sql query to create an element 
  */
  private static void createElements(FileWriter fw) throws IOException {
    fw.write("--create elements table\n");

    String statement = "CREATE TABLE elements(\n" +
                          "\telement_id integer PRIMARY KEY,\n"+
                          "\tpart_num varchar(20) REFERENCES parts(part_num) ,\n"+
                          "\tcolor_id integer REFERENCES color(id),\n"+
                          "\tdesign_id varchar(100)\n"+
                          ");\n";

    fw.write(statement);
  }

  public static void insertElements(String readFile, FileWriter fw) throws IOException{
      long count = 1;

      try{
        BufferedReader br = new BufferedReader(new FileReader(readFile));
        fw.write("\n-- elements inserts\n");
        br.readLine();

        String line;
        while ((line = br.readLine()) != null) {
          if( !line.isBlank()){
            String cols[]= line.split(",",-1);

            int element_id = Integer.parseInt(cols[0].trim());
            String part_num = cols[1].trim();
            int color_id = Integer.parseInt(cols[2].trim());
            
            String design_id = cols[3].trim();
            if (cols[3].trim() == "") {
              design_id = "null";
            }

            count++;

            System.out.println("NO ERROR AT "+ (count+1));

            fw.write(
                "INSERT INTO elements (element_id,part_num,color_id,design_id) VALUES (" +
                element_id + ", '" + part_num + "', " + color_id + ", "+ design_id + ");\n"
            );
          }
        }
        br.close();
      }
      catch(IOException e){
          throw new IOException("Error reading or writing file: [" + e.getMessage() + ".");
      }
  }


// -------------- CONVERTING INVENTORIES --------------------
  public static void convertInventories(String readFile, String writeFile) {
    try{
      FileWriter fw = new FileWriter(writeFile,true);

      createInventories(fw);
      insertInventories(readFile, fw);

      fw.close();

    } catch(IOException e){
      System.out.print(e.getMessage());
    }
  }

  /**
   * Returns the sql query to create an inventory 
   */
  private static void createInventories(FileWriter fw) throws IOException {

    fw.write("--create inventories table\n");

    String statement = "CREATE TABLE inventories(\n"+
                            "\tid integer PRIMARY KEY,\n"+
                            "\tversion integer,\n"+
                            "\tset_num varchar(100) REFERENCES sets(set_num) \n"+
                            ");\n";

    fw.write(statement);
  }

  public static void insertInventories(String readFile, FileWriter fw)throws IOException{
    long count = 1;

    try{

        BufferedReader br = new BufferedReader(new FileReader(readFile));
        fw.write("\n-- inventories inserts\n");
        br.readLine();

        String line;
        while ((line = br.readLine()) != null) {
            
            if( !line.isBlank()){
                String cols[]= line.split(",",-1);

                int id = Integer.parseInt(cols[0].trim());
                int version = Integer.parseInt(cols[1].trim());
                String set_num = cols[2].trim();

                count++;

                System.out.println("NO ERROR AT "+ (count+1));

                fw.write(
                    "INSERT INTO inventories (id,version,set_num) VALUES (" +
                    id + ", " + version + ", '" + set_num + "');\n"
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

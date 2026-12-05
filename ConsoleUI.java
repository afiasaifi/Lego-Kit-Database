import java.util.Scanner;

public class ConsoleUI {

  public static void main(String[] args) throws Exception {

		System.out.println("hi");
		// startup sequence
		LEGOQueries db = new LEGOQueries();
		runConsole(db);

		System.out.println("Exiting...");
	}
  
  public static void runConsole(LEGOQueries db) {

		Scanner console = new Scanner(System.in);
		System.out.print("Welcome! Type h for help.");
		System.out.print("db > ");
		String line = console.nextLine();
		String[] parts;
		String arg = "";

		while (line != null && !line.equals("q")) {
			parts = line.split("\\s+");
			if (line.indexOf(" ") > 0)
				arg = line.substring(line.indexOf(" ")).trim();

			if (parts[0].equals("h"))
				printHelp();

			else if (parts[0].equals("s3")) {
				db.setsWithMostInventoriesPerTheme();
			}

			else if (parts[0].equals("t1")) {
				if (parts.length >= 2) {
					try {
						int limit = Integer.parseInt(arg);
						db.themesWithMostColors(limit);

					} catch (NumberFormatException e) {
						System.out.println("Invalid input. Please enter a number as an argument");
					}

				} else {
					System.out.println("Require an argument for this command");
				}
			}

			else if (parts[0].equals("t2")) {
				if (parts.length >= 2) {
					try {

						int limit = Integer.parseInt(arg);
						db.standaloneThemes(limit);

					} catch (NumberFormatException e) {
						System.out.println("Invalid input. Please enter a number as an argument");
					}

				} else {
					System.out.println("Require an argument for this command");
				}
			}

			else if (parts[0].equals("m1")) {
				if (parts.length >= 2) {
					try {

						int year = Integer.parseInt(arg);
						db.minifigsInSetsAfterYear(year);

					} catch (NumberFormatException e) {
						System.out.println("Invalid input. Please enter a number as an argument");
					}

				} else {
					System.out.println("Require an argument for this command");
				}
			}

			else if (parts[0].equals("deleteall")) {
				if (confirm(console, "This deletes ALL tables and data from the database. Continue? (y/n) ")) {
					runSetup(false);
				}
			}

			else if (parts[0].equals("repopulate")) {
				if (confirm(console, "This deletes everything and reloads all data (several minutes). Continue? (y/n) ")) {
					runSetup(true);
				}
			}

			else
				System.out.println("Read the help with h.");

			System.out.print("db > ");
			line = console.nextLine();
		}

		console.close();
	}

  /** Asks a yes/no question; only "y" or "yes" counts as yes. */
  private static boolean confirm(Scanner console, String question) {
		System.out.print(question);
		if (!console.hasNextLine())
			return false;
		String answer = console.nextLine().trim().toLowerCase();
		return answer.equals("y") || answer.equals("yes");
	}

  /** Deletes all tables, or deletes and reloads everything, using its own connection. */
  private static void runSetup(boolean repopulate) {
		try (java.sql.Connection connection = DatabaseSetup.connect()) {
			DatabaseSetup setup = new DatabaseSetup(connection);
			if (repopulate)
				setup.repopulate();
			else
				setup.deleteAll();
		} catch (java.sql.SQLException | java.io.IOException e) {
			System.out.println("Database setup failed: " + e.getMessage());
		}
	}

  private static void printHelp() {
		System.out.println("LEGO database");

		System.out.println("Queries on sets");
		System.out.println("s1 <theme name> - Largest sets in each theme whose name matches the input");
		System.out.println("s2 <category name> - Sets that contain a part from a matching category but have no minifigs");
		System.out.println("s3 - Set with the largest number of inventories per theme");
		System.out.println("s4 <minifig name> - Sets that include a minifig whose name matches the arg, with the set's year and theme.");

		System.out.println("Queries on Elements");
		System.out.println("e1 - Elements (part + color combinations) not used in any set");

		System.out.println("Queries on Themes");
    System.out.println("t1 <n> - Top n themes that use the widest variety of colors across their parts");
    System.out.println("t2 <n> - Standalone themes (no parent or child)");
		System.out.println("t3 - Themes whose average set size (in parts) is larger than the average size of all sets.");
		System.out.println("t4 - Most popular themes by year");

		System.out.println("Queries on Minifigs");
		System.out.println("m1 <year> - Minifigs included in sets after the specified year");

		System.out.println("Queries on Parts");
		System.out.println("p1 <n> - Query 10: Top n parts that appear in the most different sets (spare parts are not counted)");
		System.out.println("p2 - Parts that are parents but are not children of any parts.");
		
		System.out.println("Queries on Colors");
		System.out.println("c1 - The most frequently used color for each theme");

		System.out.println("Queries on Inventories");
		System.out.println("i1 <element id> - Inventories that contain an element which has no entries in the set inventory");

		System.out.println("Queries on Lookup Tables");
		System.out.println("vCol <optional n> - View colors");
		System.out.println("vCat <optional n> - View part categories");

		System.out.println("Database management");
		System.out.println("deleteall - Delete all tables and data");
		System.out.println("repopulate - Delete everything, recreate the tables and reload all data");

		// System.out.println("Commands:");
		System.out.println("h - Get help");
		System.out.println("s <name> - Search for a name");
		System.out.println("l <id> - Search for a user by id");
		System.out.println("sell <author id> - Search for a stores that sell books by this id");
		System.out.println("notread - Books not read by its own author");
		System.out.println("all - Authors that have read all their own books");
		System.out.println("notsell <author id>  - list of stores that do not sell this author");
		System.out.println("mp - Authors with the most publishers");
		System.out.println("mc - Authors with books in the most cities");
		System.out.println("mr - Most read book by country");

		System.out.println("q - Exit the program");

		System.out.println("---- end help ----- ");
	}
}

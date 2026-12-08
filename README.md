# Lego-Kit-Database
<img width="1774" height="887" alt="lego-kit" src="https://github.com/user-attachments/assets/6141a9ac-4c81-4e40-a56c-edfcd757767c" />

## Running the project

The database lives on the department's SQL Server, `uranium.cs.umanitoba.ca`. The Java program connects to it over the network, so the steps below are the same on your own computer and on aviary.

### Project files

| File | What it does |
|------|--------------|
| `ConsoleUI.java` | The command-line interface (`db >` prompt): menu, help and every command. Start here. |
| `LEGOQueries.java` | The connection to uranium and every query the console runs. |
| `TablePrinter.java` | How results look: tables with headings, paging, colors and CSV export. |
| `DatabaseSetup.java` | Deletes all tables, recreates them and loads every CSV in `cleaned/`. |
| `Makefile` | Shortcuts for building and running (see the table below). |
| `mssql-jdbc-11.2.0.jre11.jar` | The SQL Server driver, so nothing has to be installed. |
| `cleaned/` | The cleaned CSV data that gets loaded into the database. |
| `parse.java` | Older script that writes all the inserts into `Create.sql`. Not needed to load the database. |

### What you need

- **Java 15 or newer.** Check with `java -version`. (The queries use text blocks, which need Java 15.)
- **A connection to uranium:** be on campus or connected to the University VPN.
- **Your uranium login:** your umnetid, and your password (it starts as your student number).
- **Git LFS,** for the large `cleaned/inventory_parts.csv` file.

### 1. Get the code and the data

**GitHub Desktop:** clone the repository (or switch to `main` and click **Pull origin**). GitHub Desktop downloads Git LFS files on its own.

**Command line:** install Git LFS once, then download the large file:

- Mac: `brew install git-lfs`
- Windows: Git LFS comes with Git for Windows.

```
git lfs install
git lfs pull
```

To check it worked, `cleaned/inventory_parts.csv` should be about 132 MB. If it's only a few hundred bytes and starts with `version https://git-lfs...`, it's still the placeholder and `git lfs pull` hasn't run.

### 2. Add your login

Create a file named `auth.cfg` in this folder (next to `Makefile`) with two lines:

```
username=your_umnetid
password=your_password
```

`auth.cfg` is listed in `.gitignore`, so it won't be committed. Never commit it by hand. Everything you load goes into your own schema on uranium, which is named after your username (for example `yourid.sets`). The program finds that schema by itself, so each group member gets their own copy of the tables.

### 3. Load the database

Mac or Linux (including aviary):

```
make setup
```

Windows (PowerShell or Command Prompt, from this folder):

```
javac -cp ".;mssql-jdbc-11.2.0.jre11.jar" DatabaseSetup.java
java -cp ".;mssql-jdbc-11.2.0.jre11.jar" DatabaseSetup
```

This deletes any existing LEGO tables in your account, recreates them and loads every CSV. Progress is printed as it goes. Most tables take seconds, but `inventory_parts` has a few million rows, so the whole load takes several minutes. If anything fails, the message names the table and the CSV line.

When it finishes, the tables should have these row counts:

| Table | Rows |
|-------|------|
| `theme` | 496 (346 of them have a parent theme) |
| `sets` | 28,444 |
| `part_categories` | 76 |
| `colors` | 275 |
| `parts` | 64,826 |
| `miniFig` | 17,276 |
| `elements` | 114,601 |
| `inventories` | 47,671 |
| `part_relationships` | 37,525 |
| `inventory_minifig` | 25,884 |
| `inventory_sets` | 5,212 |
| `inventory_parts` | the number printed when loading finishes |

You can check any of them in a SQL client (for example the VS Code SQL Server extension) with `SELECT COUNT(*) FROM sets;`.

### 4. Run the console

Mac or Linux:

```
make run
```

Windows:

```
javac -cp ".;mssql-jdbc-11.2.0.jre11.jar" ConsoleUI.java LEGOQueries.java DatabaseSetup.java TablePrinter.java
java -cp ".;mssql-jdbc-11.2.0.jre11.jar" ConsoleUI
```

If the output shows odd symbols like `[1m` or `â”€`, your terminal doesn't support colors or box borders. Start it with `make plain` (Windows: add `--plain` to the end of the `java` command), or type `plain` in the console.

### Using the console

When it starts, the console shows who you're connected as and whether all the tables are loaded.

- **Not sure what to run?** Type `menu`, or a number from the menu straight away (`1` for Look up, `2` for Sets...). Pick a query by number and it asks for anything it needs.
- **Know the command?** Type it with its input, like `s1 "Star Wars"` or `t1 5`. Commands also have readable names (`largest-sets "Star Wars"` is the same as `s1 "Star Wars"`), and capital letters don't matter.
- **Left out the input?** You'll be asked for it. Inputs with a default, like "how many", show it in brackets: press Enter to use it.
- **Help:** `h` gives an overview, `h all` lists every command and `h s1` explains one command with an example.
- **Typo?** The console suggests the closest command, e.g. `Did you mean 's1'?`.
- **Results** show 20 rows per page. Press Enter for the next page, `b` to go back, `a` to show the rest, or `q` to stop.
- **Save a result:** `export result.csv` saves every row of the last query to a CSV file in this folder.
- **See what's in the tables:** `view` lists the tables, and `view sets` (or `view parts`, `view minifigs`, ...) shows the first 15 rows of one.
- **Quit** with `q`, `quit`, `exit` or Ctrl+C.

| Menu | Commands |
|------|----------|
| 1. Look up | `l1` set details, `l2` find a minifig, `l3` where a part is used, `l4` part relationships |
| 2. Sets | `s1` largest set per theme, `s2` category but no minifigs, `s3` most versions, `s4` sets with a minifig, `s5` compare two sets, `s6` sets by year range |
| 3. Themes | `t1` most colorful, `t2` standalone, `t3` above-average size, `t4` most popular by year, `t5` theme tree |
| 4. Parts | `p1` most common, `p2` parents that aren't children |
| 5. Minifigs | `m1` minifigs after a year |
| 6. Colors | `c1` top color per theme, `c2` longest-lived, `c3` trends by decade |
| 7. Elements and inventories | `e1` unused elements, `i1` inventories with an element, `i2` sets with two colors |
| 8. Browse tables | `view [table]`, `vcol [n]`, `vcat [n]` |
| 9. Database | `status`, `deleteall`, `repopulate` |

### 5. What to test

- **Every command,** with the example from `h <command>`, for example `l1 75192`, `s5 6080-1 10305-1`, `t5 "Star Wars"` or `i2 Red "Light Bluish Gray"`. Results should have headings and a reasonable number of rows.
- **The menu:** type `menu`, pick a category and a query, and answer the questions.
- **Missing or wrong input:** `t1` with no number (it should ask, with 10 as the default), `t1 abc`, `m1 -5`, `s 1` and a made-up command. Each should print a message or ask again, never crash.
- **SQL injection:** give a command that takes text (such as `s1` or `s4`) an argument like `' OR 1=1 --`, for example `s1 ' OR 1=1 --`. It should be searched for as plain text (and usually find nothing), not change the query.
- **Delete and reload:** run `deleteall` (answer `y`), check that a query now prints an error with a hint instead of crashing, then run `repopulate` and check that queries work again.

### Make commands

| Command | What it does |
|---------|--------------|
| `make run` | Compile everything and start the console. |
| `make plain` | The same, without colors or box borders. |
| `make setup` | Delete all tables, recreate them and load all the data. |
| `make delete` | Delete all tables and data. |
| `make clean` | Remove compiled `.class` files. |

### Troubleshooting

| Message | Fix |
|---------|-----|
| `Could not read auth.cfg` | Run the command from this folder, and check `auth.cfg` exists here. |
| `The TCP/IP connection to the host uranium.cs.umanitoba.ca ... has failed` | Connect to the VPN (or use a campus network). |
| `Login failed for user` | Check the username and password in `auth.cfg`. |
| `The specified schema name "dbo" either does not exist ...` | You're running an old copy of the code. Pull the latest version; it now creates the tables in your own schema. |
| `... has not been downloaded yet. Run: git lfs pull` | Do step 1 again; the large CSV is still a placeholder. |
| `make: command not found` (Windows) | Use the Windows commands above. |
| `The query failed: Invalid object name ...` | The tables don't exist in your account yet. Run `make setup`, or `repopulate` in the console. |

## Data validation

The cleaned CSV tables are in the `cleaned` folder. 
The raw data files were cleaned using the Python pandas scripts to remove empty spaces, replace references missing in the parent table and replace them with nulls, finding duplicate rows and keys. 

```
python scripts/check.py
```



Python and Pandas Installation steps:
For Windows:

```
python -m pip install --upgrade pip
python -m pip install pandas
```

For MacOS:
```
python3 -m venv .venv
source .venv/bin/activate

python -m pip install --upgrade pip
python -m pip install pandas
```

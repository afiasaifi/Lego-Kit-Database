# LEGO database project
# Needs auth.cfg (username=... and password=...) in this folder,
# and the VPN or a campus connection to reach uranium.

JAR = mssql-jdbc-11.2.0.jre11.jar
CP = .:$(JAR)

.PHONY: build run plain setup delete clean

# Compile the console and everything it uses.
build:
	javac -cp $(CP) ConsoleUI.java LEGOQueries.java DatabaseSetup.java TablePrinter.java

# Start the command-line interface.
run: build
	java -cp $(CP) ConsoleUI

# Same, without colours or box borders.
plain: build
	java -cp $(CP) ConsoleUI --plain

# Delete all tables, recreate them and load every CSV in cleaned/.
setup:
	javac -cp $(CP) DatabaseSetup.java
	java -cp $(CP) DatabaseSetup

# Delete all tables and data.
delete:
	javac -cp $(CP) DatabaseSetup.java
	java -cp $(CP) DatabaseSetup delete

clean:
	rm -f *.class

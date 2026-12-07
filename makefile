
build: ConsoleUI.class LEGOQueries.class

ConsoleUI.class LEGOQueries.class: ConsoleUI.java
        javac -cp .:mssql-jdbc-11.2.0.jre11.jar  ConsoleUI.java LEGOQueries.java

run: build
        java -cp .:mssql-jdbc-11.2.0.jre11.jar ConsoleUI

clean:
        rm -f *.class


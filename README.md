# Lego-Kit-Database
<img width="1774" height="887" alt="lego-kit" src="https://github.com/user-attachments/assets/6141a9ac-4c81-4e40-a56c-edfcd757767c" />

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
Running the code on Aviary
- use the make command
- type out java -cp .:mssql-jdbc-11.2.0.jre11.jar ConsoleUI

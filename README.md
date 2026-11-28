# Lego-Kit-Database
<img width="1774" height="887" alt="lego-kit" src="https://github.com/user-attachments/assets/6141a9ac-4c81-4e40-a56c-edfcd757767c" />

## Data validation

The cleaned CSV tables are in the `cleaned` folder. 
The raw data files were cleaned using the python pandas scripts to remove empty spaces, references missing in parent table and replacing them with nulls, finding duplicate rows and keys. 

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

# Lego-Kit-Database
<img width="1774" height="887" alt="lego-kit" src="https://github.com/user-attachments/assets/6141a9ac-4c81-4e40-a56c-edfcd757767c" />

## Data validation

The cleaned CSV tables are in the `cleaned` folder. Run the checker to validate them:

```
python scripts/check.py
```

The checker uses `cleaned` by default. To check a different folder, pass its path as an argument.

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

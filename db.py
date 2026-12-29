import sqlite3
from pathlib import Path

SCHEMA = '''
CREATE TABLE IF NOT EXISTS admins(name TEXT PRIMARY KEY,password TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS members(id INTEGER PRIMARY KEY,number TEXT UNIQUE NOT NULL,name TEXT NOT NULL,phone TEXT UNIQUE NOT NULL,gender TEXT NOT NULL DEFAULT '',note TEXT NOT NULL DEFAULT '',active INTEGER NOT NULL DEFAULT 1,created TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS plans(id INTEGER PRIMARY KEY,name TEXT NOT NULL,kind TEXT CHECK(kind IN ('期限卡','次卡')),price INTEGER CHECK(price>=0),days INTEGER CHECK(days>0),uses INTEGER,active INTEGER DEFAULT 1);
CREATE TABLE IF NOT EXISTS cards(id INTEGER PRIMARY KEY,number TEXT UNIQUE,member_id INTEGER REFERENCES members(id),plan_name TEXT,kind TEXT,price INTEGER,days INTEGER,uses INTEGER,remaining INTEGER,start TEXT,end TEXT);
CREATE TABLE IF NOT EXISTS sales(id INTEGER PRIMARY KEY,number TEXT UNIQUE,card_id INTEGER UNIQUE REFERENCES cards(id),amount INTEGER CHECK(amount>=0),method TEXT,note TEXT,created TEXT,token TEXT UNIQUE);
CREATE TABLE IF NOT EXISTS visits(id INTEGER PRIMARY KEY,card_id INTEGER REFERENCES cards(id),member_id INTEGER REFERENCES members(id),created TEXT,day_key TEXT UNIQUE,token TEXT UNIQUE);
CREATE INDEX IF NOT EXISTS cards_member ON cards(member_id);
CREATE INDEX IF NOT EXISTS visits_created ON visits(created);
CREATE INDEX IF NOT EXISTS sales_created ON sales(created);
'''

class Connection(sqlite3.Connection):
    def __exit__(self, *args):
        try: return super().__exit__(*args)
        finally: self.close()

def connect(path):
    db=sqlite3.connect(path,timeout=15,factory=Connection)
    db.row_factory=sqlite3.Row
    db.execute('PRAGMA foreign_keys=ON')
    return db

def initialize(path):
    Path(path).parent.mkdir(parents=True,exist_ok=True)
    with connect(path) as db:
        version = db.execute('PRAGMA user_version').fetchone()[0]
        if version > 1: raise ValueError('数据库版本较新，请升级程序后再打开')
        db.executescript(SCHEMA)
        db.execute('PRAGMA user_version=1')
        if not db.execute('SELECT 1 FROM plans').fetchone():
            db.executemany('INSERT INTO plans(name,kind,price,days,uses) VALUES(?,?,?,?,?)', [('月卡','期限卡',19900,30,None),('季卡','期限卡',49900,90,None),('年卡','期限卡',169900,365,None),('十次卡','次卡',29900,90,10)])

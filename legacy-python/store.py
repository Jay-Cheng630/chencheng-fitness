from contextlib import closing
import csv
import re
import sqlite3
from pathlib import Path
from datetime import date, timedelta
from werkzeug.security import generate_password_hash, check_password_hash
from db import connect, initialize
from business import today, stamp, uid, available, purchase, checkin, money

class Store:
    def __init__(self, path):
        self.path = Path(path)
        initialize(self.path)

    def query(self, sql, args=()):
        with connect(self.path) as db:
            return [dict(row) for row in db.execute(sql, args)]

    def has_admin(self):
        return bool(self.query('SELECT 1 FROM admins'))

    def register(self, name, password):
        if not name.strip() or len(password) < 8:
            raise ValueError('用户名不能为空，密码至少8位')
        with connect(self.path) as db:
            db.execute('BEGIN IMMEDIATE')
            if db.execute('SELECT 1 FROM admins').fetchone():
                raise ValueError('管理员已存在，请登录')
            db.execute('INSERT INTO admins VALUES(?,?)', (name.strip(), generate_password_hash(password)))

    def login(self, name, password):
        rows = self.query('SELECT * FROM admins WHERE name=?', (name.strip(),))
        if not rows or not check_password_hash(rows[0]['password'], password):
            raise ValueError('用户名或密码不正确')

    def members(self, search='', state='全部'):
        sql = 'SELECT * FROM members WHERE (name LIKE ? OR phone LIKE ? OR number LIKE ?)'
        args = ['%'+search+'%']*3
        if state != '全部':
            sql += ' AND active=?'
            args.append(int(state == '启用'))
        return self.query(sql+' ORDER BY id DESC', args)

    def save_member(self, name, phone, gender, note, id=None):
        if not name.strip(): raise ValueError('请填写会员姓名')
        if not re.fullmatch(r'1[3-9]\d{9}', phone): raise ValueError('请输入有效的11位大陆手机号')
        if gender not in ('', '男', '女'): raise ValueError('性别不正确')
        try:
            with connect(self.path) as db:
                values = (name.strip(), phone, gender, note)
                if id:
                    db.execute('UPDATE members SET name=?,phone=?,gender=?,note=? WHERE id=?', values+(id,))
                else:
                    db.execute('INSERT INTO members(name,phone,gender,note,number,created) VALUES(?,?,?,?,?,?)', values+(uid('M'), stamp()))
        except sqlite3.IntegrityError: raise ValueError('该手机号已登记，请搜索已有会员')

    def plans(self):
        return self.query('SELECT * FROM plans ORDER BY id')

    def save_plan(self, name, kind, price, days, uses, id=None):
        price = money(str(price))
        if not name.strip() or kind not in ('期限卡', '次卡') or days < 1 or (kind == '次卡' and uses < 1):
            raise ValueError('套餐名称必填，天数和次卡次数须为正整数')
        values = (name.strip(), kind, price, days, uses if kind == '次卡' else None)
        with connect(self.path) as db:
            if id: db.execute('UPDATE plans SET name=?,kind=?,price=?,days=?,uses=? WHERE id=?', values+(id,))
            else: db.execute('INSERT INTO plans(name,kind,price,days,uses) VALUES(?,?,?,?,?)', values)

    def toggle(self, table, id):
        if table not in ('members','plans'): raise ValueError('无效操作')
        with connect(self.path) as db:
            db.execute(f'UPDATE {table} SET active=1-active WHERE id=?', (id,))

    def cards(self, member=None):
        sql = 'SELECT c.*,m.name,m.active,m.phone FROM cards c JOIN members m ON m.id=c.member_id'
        return self.query(sql+(' WHERE member_id=?' if member else '')+' ORDER BY c.id DESC', (member,) if member else ())

    def suggested_start(self, member, kind):
        if kind == '次卡': return today()
        rows = self.query("SELECT MAX(end) AS last FROM cards WHERE member_id=? AND kind='期限卡'", (member,))
        return max(today(), date.fromisoformat(rows[0]['last'])+timedelta(days=1)) if rows[0]['last'] else today()

    def buy(self, member, plan, start, amount, method, note, token, confirmed=False):
        amount = money(str(amount))
        if method not in ('现金','微信','支付宝','银行卡'): raise ValueError('请选择线下支付方式')
        with connect(self.path) as db:
            p = db.execute('SELECT * FROM plans WHERE id=?', (plan,)).fetchone()
            if not p: raise ValueError('套餐不存在')
            end = start+timedelta(days=p['days']-1)
            overlap = db.execute('SELECT 1 FROM cards WHERE member_id=? AND start<=? AND end>=?', (member,str(end),str(start))).fetchone()
            if not confirmed and (amount != p['price'] or overlap):
                raise ValueError('实收金额与标准价不同或卡有效期重叠，请勾选核对后再提交')
            purchase(db, member, plan, start, amount, method, note, token)
        return '办卡成功，已创建独立会员卡和交易'

    def visit(self, card, token):
        with connect(self.path) as db: return checkin(db, card, token)

    def records(self, kind, search='', start=None, end=None):
        choices = {
            'sales': ('sales r JOIN cards c ON c.id=r.card_id', 'c.member_id', 'r.created', 'c.number AS card_number,c.plan_name,'),
            'visits': ('visits r JOIN cards c ON c.id=r.card_id', 'r.member_id', 'r.created', 'c.number AS card_number,c.plan_name,'),
        }
        table, member, day, extra = choices[kind]
        sql = f'SELECT {extra}r.*,m.name,m.number AS member_number FROM {table} JOIN members m ON m.id={member} WHERE (m.name LIKE ? OR m.phone LIKE ? OR m.number LIKE ?)'
        args = ['%'+search+'%']*3
        if start: sql += f' AND substr({day},1,10)>=?'; args.append(str(start))
        if end: sql += f' AND substr({day},1,10)<=?'; args.append(str(end))
        return self.query(sql+' ORDER BY r.id DESC', args)

    def dashboard(self):
        cards = self.cards()
        return dict(total=self.query('SELECT COUNT(*) AS n FROM members')[0]['n'],
                    valid=len({c['member_id'] for c in cards if c['active'] and available(c)}),
                    visits=self.query('SELECT COUNT(DISTINCT member_id) AS n FROM visits WHERE substr(created,1,10)=?', (str(today()),))[0]['n'],
                    amount=self.query('SELECT COALESCE(SUM(amount),0) AS n FROM sales WHERE substr(created,1,7)=?', (str(today())[:7],))[0]['n'],
                    expiring=[c for c in cards if c['active'] and available(c) and str(today()) <= c['end'] <= str(today()+timedelta(days=7))])

    def backup(self, target):
        if Path(target).resolve() == self.path.resolve(): raise ValueError('备份文件不能是当前数据库')
        with connect(self.path) as source, connect(target) as dest: source.backup(dest)

    def restore(self, source, backup_dir):
        source = Path(source)
        if source.resolve() == self.path.resolve(): raise ValueError('不能从当前数据库恢复')
        # 先在独立连接中验证，再备份当前库；SQLite backup 保持目标文件事务一致。
        with closing(sqlite3.connect(f'{source.resolve().as_uri()}?mode=ro', uri=True)) as check:
            if check.execute('PRAGMA integrity_check').fetchone()[0] != 'ok': raise ValueError('备份文件完整性检查失败')
            for table, columns in {'admins':['name','password'],'members':['number','name','phone','active'],'plans':['kind','price','days'],'cards':['member_id','remaining','start','end'],'sales':['card_id','amount','token'],'visits':['card_id','day_key','token']}.items():
                existing = {r[1] for r in check.execute(f'PRAGMA table_info({table})')}
                if not set(columns) <= existing: raise ValueError('不是兼容的陈程健身数据库')
            if check.execute('PRAGMA foreign_key_check').fetchone(): raise ValueError('备份存在关联错误')
        backup_dir = Path(backup_dir); backup_dir.mkdir(parents=True, exist_ok=True)
        self.backup(backup_dir/(uid('恢复前-')+'.db'))
        with closing(sqlite3.connect(source)) as src, connect(self.path) as dst: src.backup(dst)
        initialize(self.path)


def export_csv(path, rows, columns):
    with open(path, 'w', encoding='utf-8-sig', newline='') as output:
        writer = csv.writer(output); writer.writerow([title for key,title in columns])
        for row in rows:
            values = []
            for key,title in columns:
                text = str(row.get(key) if row.get(key) is not None else '')
                values.append("'"+text if text.lstrip().startswith(('=','+','-','@')) or text.startswith(('\t','\r','\n')) else text)
            writer.writerow(values)


def seed_demo(store):
    if store.members(): return
    for i in range(12):
        store.save_member(f'演示会员{i+1:02}', f'1390000{i:04}', '', '虚构演示资料')
    members = sorted(store.members(), key=lambda m:m['id'])
    for i,m in enumerate(members):
        plan = 4 if i in (3,4) else 1
        offset = -40 if i == 1 else 5 if i == 2 else -27 if i == 5 else -2
        store.buy(m['id'],plan,today()+timedelta(days=offset),299 if plan==4 else 199,'现金','演示数据',uid('D'),True)
    store.buy(members[0]['id'],4,today(),299,'微信','演示多卡',uid('D'),True)
    with connect(store.path) as db:
        db.execute('UPDATE cards SET remaining=0 WHERE member_id=?',(members[4]['id'],))
        db.execute('UPDATE members SET active=0 WHERE id=?',(members[7]['id'],))
    for m in (members[0],members[3],members[5]):
        card=store.cards(m['id'])[-1]; store.visit(card['id'],uid('V'))


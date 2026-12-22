from datetime import datetime,timedelta,timezone,date
from decimal import Decimal,InvalidOperation
import uuid

TZ=timezone(timedelta(hours=8),'Asia/Shanghai')
def now(): return datetime.now(TZ)
def today(): return now().date()
def stamp(): return now().isoformat(timespec='seconds')
def uid(prefix): return prefix+uuid.uuid4().hex[:16].upper()
def money(value):
    try:
        n=Decimal(value)
        if not n.is_finite() or n<0 or n>Decimal('99999999') or n*100 != (n*100).to_integral_value(): raise ValueError()
        return int(n*100)
    except (InvalidOperation,TypeError): raise ValueError('金额格式不正确')
def available(card,day=None):
    d=str(day or today())
    return card['start']<=d<=card['end'] and (card['kind']=='期限卡' or card['remaining']>0)
def purchase(db,member,plan,start,amount,method,note,token):
    db.execute('BEGIN IMMEDIATE')
    try:
        if db.execute('SELECT 1 FROM sales WHERE token=?',(token,)).fetchone(): db.rollback(); return
        m=db.execute('SELECT * FROM members WHERE id=?',(member,)).fetchone()
        p=db.execute('SELECT * FROM plans WHERE id=? AND active=1',(plan,)).fetchone()
        if not m or not m['active'] or not p: raise ValueError('会员或套餐已停用')
        end=start+timedelta(days=p['days']-1)
        c=db.execute('INSERT INTO cards(number,member_id,plan_name,kind,price,days,uses,remaining,start,end) VALUES(?,?,?,?,?,?,?,?,?,?)',(uid('C'),member,p['name'],p['kind'],p['price'],p['days'],p['uses'],p['uses'],str(start),str(end)))
        db.execute('INSERT INTO sales(number,card_id,amount,method,note,created,token) VALUES(?,?,?,?,?,?,?)',(uid('T'),c.lastrowid,amount,method,note,stamp(),token))
        db.commit()
    except: db.rollback(); raise

def checkin(db,card_id,token):
    db.execute('BEGIN IMMEDIATE')
    try:
        if db.execute('SELECT 1 FROM visits WHERE token=?',(token,)).fetchone(): db.rollback(); return '该请求已处理'
        c=db.execute('SELECT c.*,m.active,m.name FROM cards c JOIN members m ON m.id=c.member_id WHERE c.id=?',(card_id,)).fetchone()
        if not c or not c['active'] or not available(c): raise ValueError('会员停用、卡未生效、已过期或次数耗尽')
        last=db.execute('SELECT created FROM visits WHERE card_id=? ORDER BY id DESC LIMIT 1',(card_id,)).fetchone()
        if last and (now()-datetime.fromisoformat(last['created'])).total_seconds()<60: raise ValueError('60秒内请勿重复打卡')
        key=f'{card_id}:{today()}' if c['kind']=='期限卡' else None
        if key and db.execute('SELECT 1 FROM visits WHERE day_key=?',(key,)).fetchone(): raise ValueError('该期限卡今天已打卡')
        if c['kind']=='次卡':
            if db.execute('UPDATE cards SET remaining=remaining-1 WHERE id=? AND remaining>0',(card_id,)).rowcount!=1: raise ValueError('次数不足')
        db.execute('INSERT INTO visits(card_id,member_id,created,day_key,token) VALUES(?,?,?,?,?)',(card_id,c['member_id'],stamp(),key,token))
        db.commit()
        return f"{c['name']} · {c['number']} · {stamp()} 打卡成功"+(f"，剩余{c['remaining']-1}次" if c['kind']=='次卡' else '')
    except: db.rollback(); raise

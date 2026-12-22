import csv,io,secrets,re,sqlite3
from pathlib import Path
from datetime import date,timedelta
from flask import Flask,request,session,redirect,url_for,render_template,flash,abort,Response
from werkzeug.security import check_password_hash
from db import connect,initialize
from business import *

ROOT=Path(__file__).resolve().parent

def create_app(database=None):
    app=Flask(__name__)
    folder=ROOT/'instance'; folder.mkdir(exist_ok=True)
    key=folder/'secret';
    if not key.exists(): key.write_text(secrets.token_hex(32))
    app.secret_key=key.read_text()
    app.config.update(SESSION_COOKIE_HTTPONLY=True,SESSION_COOKIE_SAMESITE='Lax',MAX_CONTENT_LENGTH=1024*1024)
    path=database or folder/'fitness.db'; initialize(path)
    def db(): return connect(path)
    @app.before_request
    def protect():
        if 'csrf' not in session: session['csrf']=secrets.token_hex(32)
        if request.method=='POST' and not secrets.compare_digest(session['csrf'],request.form.get('csrf','')): abort(400,'表单已失效，请刷新后重试')
        if request.endpoint not in ('login','static') and not session.get('user'): return redirect(url_for('login'))
    @app.context_processor
    def context(): return dict(today=today(),token=secrets.token_hex(24),available=available)
    @app.route('/login',methods=['GET','POST'])
    def login():
        if request.method=='POST':
            with db() as d: user=d.execute('SELECT * FROM admins WHERE name=?',(request.form.get('name'),)).fetchone()
            if user and check_password_hash(user['password'],request.form.get('password','')):
                session.clear(); session['user']=user['name']; session['csrf']=secrets.token_hex(32); return redirect('/')
            flash('用户名或密码不正确')
        return render_template('login.html')
    @app.post('/logout')
    def logout(): session.clear(); return redirect('/login')
    @app.get('/')
    def home():
        with db() as d:
            members=d.execute('SELECT * FROM members').fetchall(); cards=d.execute('SELECT c.*,m.name,m.active FROM cards c JOIN members m ON m.id=c.member_id').fetchall()
            count=d.execute('SELECT COUNT(DISTINCT member_id) FROM visits WHERE substr(created,1,10)=?',(str(today()),)).fetchone()[0]
            amount=d.execute('SELECT COALESCE(SUM(amount),0) FROM sales WHERE substr(created,1,7)=?',(str(today())[:7],)).fetchone()[0]
        return render_template('home.html',total=len(members),valid=len({c['member_id'] for c in cards if c['active'] and available(c)}),count=count,amount=amount,expiring=[c for c in cards if str(today())<=c['end']<=str(today()+timedelta(days=7))])
    @app.route('/members',methods=['GET','POST'])
    def members():
        if request.method=='POST':
            f=request.form
            try:
                if not f.get('name','').strip(): raise ValueError('请填写姓名')
                if not re.fullmatch(r'1[3-9]\d{9}',f.get('phone','')): raise ValueError('请输入有效的11位大陆手机号')
                if f.get('gender','') not in ('','男','女'): raise ValueError('性别不正确')
                with db() as d:
                    values=(f['name'].strip(),f['phone'],f.get('gender',''),f.get('note',''))
                    if f.get('id'): d.execute('UPDATE members SET name=?,phone=?,gender=?,note=? WHERE id=?',values+(f['id'],))
                    else: d.execute('INSERT INTO members(name,phone,gender,note,number,created) VALUES(?,?,?,?,?,?)',values+(uid('M'),stamp()))
                flash('会员已保存'); return redirect('/members')
            except (ValueError,sqlite3.IntegrityError) as e: flash('手机号已存在' if isinstance(e,sqlite3.IntegrityError) else str(e))
        q=request.args.get('q',''); state=request.args.get('state',''); where=' WHERE (name LIKE ? OR phone LIKE ? OR number LIKE ?)'; args=['%'+q+'%']*3
        if state in ('0','1'): where+=' AND active=?'; args.append(int(state))
        with db() as d:
            rows=d.execute('SELECT * FROM members'+where+' ORDER BY id DESC',args).fetchall()
            edit=d.execute('SELECT * FROM members WHERE id=?',(request.args.get('edit'),)).fetchone()
        if request.args.get('export'): return export(rows,['number','name','phone','gender','note','active','created'])
        page=max(1,request.args.get('page',1,type=int)); return render_template('members.html',rows=rows[(page-1)*15:page*15],page=page,more=len(rows)>page*15,edit=request.form if request.method=='POST' else edit)
    @app.post('/disable/<kind>/<int:id>')
    def disable(kind,id):
        if kind not in ('members','plans'): abort(404)
        with db() as d: d.execute(f'UPDATE {kind} SET active=1-active WHERE id=?',(id,))
        flash('状态已更新；停用不会延长卡有效期'); return redirect('/'+kind)
    @app.route('/plans',methods=['GET','POST'])
    def plans():
        if request.method=='POST':
            f=request.form
            try:
                days=int(f.get('days','0')); uses=int(f.get('uses') or '0'); price=money(f.get('price')); kind=f.get('kind')
                if not f.get('name','').strip() or days<=0 or kind not in ('期限卡','次卡') or (kind=='次卡' and uses<=0): raise ValueError('请核对名称、类型、有效天数和次数')
                with db() as d:
                    v=(f['name'].strip(),kind,price,days,uses if kind=='次卡' else None)
                    if f.get('id'): d.execute('UPDATE plans SET name=?,kind=?,price=?,days=?,uses=? WHERE id=?',v+(f['id'],))
                    else: d.execute('INSERT INTO plans(name,kind,price,days,uses) VALUES(?,?,?,?,?)',v)
                flash('套餐已保存'); return redirect('/plans')
            except (ValueError,TypeError): flash('请核对金额、有效天数和次数，天数和次卡次数必须为正整数')
        with db() as d:
            rows=d.execute('SELECT * FROM plans').fetchall(); edit=d.execute('SELECT * FROM plans WHERE id=?',(request.args.get('edit'),)).fetchone()
        return render_template('plans.html',rows=rows,edit=request.form if request.method=='POST' else edit)
    @app.route('/purchase',methods=['GET','POST'])
    def buy():
        with db() as d:
            members=d.execute('SELECT * FROM members WHERE active=1').fetchall(); plans=d.execute('SELECT * FROM plans WHERE active=1').fetchall()
            member=request.values.get('member',''); old=d.execute("SELECT MAX(end) FROM cards WHERE member_id=? AND kind='期限卡'",(member,)).fetchone()[0]
        default=max(today(),date.fromisoformat(old)+timedelta(days=1)) if old else today()
        if request.method=='POST':
            try:
                f=request.form; start=date.fromisoformat(f['start']); amount=money(f['amount'])
                if f['method'] not in ('现金','微信','支付宝','银行卡'): raise ValueError('请选择支付方式')
                with db() as d:
                    p=d.execute('SELECT * FROM plans WHERE id=?',(f['plan'],)).fetchone()
                    if not p: raise ValueError('套餐不存在')
                    overlap=d.execute('SELECT 1 FROM cards WHERE member_id=? AND start<=? AND end>=?',(member,str(start+timedelta(days=p['days']-1)),str(start))).fetchone()
                    if (amount!=p['price'] or overlap) and not f.get('confirm'): raise ValueError('实收与标准价不同或有效期重叠，请勾选核对后提交')
                    purchase(d,member,f['plan'],start,amount,f['method'],f.get('note',''),f['token'])
                flash('办卡成功'); return redirect('/records/cards')
            except (ValueError,KeyError) as e: flash(str(e))
        return render_template('purchase.html',members=members,plans=plans,default=default,member=member)
    @app.route('/checkin',methods=['GET','POST'])
    def visit():
        if request.method=='POST':
            try:
                with db() as d: flash(checkin(d,request.form['card'],request.form['token']))
            except ValueError as e: flash(str(e))
            return redirect(url_for('visit',q=request.form.get('q','')))
        q=request.args.get('q',''); rows=[]
        with db() as d:
            if q: rows=d.execute('SELECT c.*,m.name,m.active,m.phone FROM members m LEFT JOIN cards c ON c.member_id=m.id WHERE m.name LIKE ? OR m.phone LIKE ? OR m.number LIKE ?',('%'+q+'%',)*3).fetchall()
            visits=d.execute('SELECT card_id,COUNT(*) AS n FROM visits WHERE substr(created,1,10)=? GROUP BY card_id',(str(today()),)).fetchall()
        return render_template('checkin.html',rows=rows,counts={r['card_id']:r['n'] for r in visits})
    @app.get('/records/<kind>')
    def records(kind):
        queries={'cards':('cards c','c.member_id','c.start'), 'sales':('sales c JOIN cards k ON k.id=c.card_id','k.member_id','substr(c.created,1,10)'), 'visits':('visits c','c.member_id','substr(c.created,1,10)')}
        if kind not in queries: abort(404)
        table,mid,day=queries[kind]; sql=f'SELECT c.*,m.name,m.number AS member_number FROM {table} JOIN members m ON m.id={mid} WHERE (m.name LIKE ? OR m.phone LIKE ? OR m.number LIKE ?)'; args=['%'+request.args.get('q','')+'%']*3
        for field,op in [('from','>='),('to','<=')]:
            if request.args.get(field): sql+=f' AND {day}{op}?'; args.append(request.args[field])
        with db() as d: rows=d.execute(sql+' ORDER BY c.id DESC',args).fetchall()
        if kind=='visits' and request.args.get('export'): return export(rows,['name','member_number','card_id','created'])
        page=max(1,request.args.get('page',1,type=int)); return render_template('records.html',rows=rows[(page-1)*15:page*15],kind=kind,page=page,more=len(rows)>page*15)
    return app

def export(rows,fields):
    out=io.StringIO(); writer=csv.writer(out); writer.writerow(fields)
    for row in rows:
        values=[]
        for key in fields:
            v=str(row[key] if row[key] is not None else '')
            values.append("'"+v if v.lstrip().startswith(('=','+','-','@','\t','\r','\n')) else v)
        writer.writerow(values)
    return Response('\ufeff'+out.getvalue(),mimetype='text/csv',headers={'Content-Disposition':'attachment; filename=export.csv'})

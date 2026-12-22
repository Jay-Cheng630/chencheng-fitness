import logging
from datetime import date
from pathlib import Path
from PySide6.QtCore import Qt, QDate, QRunnable, QObject, Signal, QThreadPool, QUrl, QSize
from PySide6.QtGui import QIcon, QDesktopServices, QAction
from PySide6.QtWidgets import (QApplication, QMainWindow, QWidget, QDialog, QVBoxLayout, QHBoxLayout,
    QFormLayout, QLabel, QPushButton, QLineEdit, QComboBox, QSpinBox, QDoubleSpinBox, QDateEdit,
    QCheckBox, QTableWidget, QTableWidgetItem, QHeaderView, QAbstractItemView, QListWidget,
    QStackedWidget, QMessageBox, QFileDialog, QDialogButtonBox)
from business import today, uid, available
from store import Store, export_csv

ASSETS = Path(__file__).resolve().parent/'assets'

class Signals(QObject):
    done = Signal(object)
    error = Signal(str)

class Task(QRunnable):
    def __init__(self, function):
        super().__init__(); self.function = function; self.signals = Signals()
    def run(self):
        try: self.signals.done.emit(self.function())
        except Exception as error:
            logging.exception('操作失败')
            self.signals.error.emit(str(error) if isinstance(error,ValueError) else '操作失败，请查看数据目录中的日志')

class Jobs:
    def init_jobs(self): self.jobs = set()
    def work(self, function, done, button=None):
        task = Task(function); self.jobs.add(task)
        if button: button.setEnabled(False)
        def finish():
            self.jobs.discard(task)
            if button: button.setEnabled(True)
        def success(result):
            finish(); done(result)
        def failed(message):
            finish(); QMessageBox.warning(self,'未完成',message)
        task.signals.done.connect(success); task.signals.error.connect(failed)
        QThreadPool.globalInstance().start(task)
    def closeEvent(self,event):
        if self.jobs: event.ignore()
        else: event.accept()

def button(text, callback, icon=None):
    b = QPushButton(text)
    if icon: b.setIcon(QIcon(str(ASSETS/'icons'/f'{icon}.svg'))); b.setIconSize(QSize(18,18))
    b.clicked.connect(callback)
    return b

def combo(items):
    c=QComboBox(); c.addItems(items); return c

def calendar(value=None):
    c=QDateEdit(); c.setCalendarPopup(True); c.setDisplayFormat('yyyy-MM-dd')
    c.setDate(QDate.fromString(str(value or today()),'yyyy-MM-dd')); return c

def pydate(widget): return date.fromisoformat(widget.date().toString('yyyy-MM-dd'))

def amount(value=0):
    s=QDoubleSpinBox(); s.setDecimals(2); s.setRange(0,99999999); s.setValue(value); s.setSuffix(' 元'); return s

def integer(value=1):
    s=QSpinBox(); s.setRange(1,100000); s.setValue(value); return s

def table(columns):
    t=QTableWidget(0,len(columns)); t.setHorizontalHeaderLabels([title for key,title in columns])
    t.setSelectionBehavior(QAbstractItemView.SelectionBehavior.SelectRows)
    t.setSelectionMode(QAbstractItemView.SelectionMode.SingleSelection)
    t.setEditTriggers(QAbstractItemView.EditTrigger.NoEditTriggers)
    t.setAlternatingRowColors(True); t.verticalHeader().hide()
    t.horizontalHeader().setSectionResizeMode(QHeaderView.ResizeMode.Interactive)
    t.horizontalHeader().setStretchLastSection(True)
    t.verticalHeader().setDefaultSectionSize(42)
    for i,(key,title) in enumerate(columns): t.setColumnWidth(i,180 if key in ('number','card_number','created') else 130)
    return t

def fill(t,rows,columns):
    t.setRowCount(len(rows))
    for r,row in enumerate(rows):
        for c,(key,title) in enumerate(columns):
            v=row.get(key,'')
            if key=='active': v='启用' if v else '停用'
            elif key in ('price','amount'): v=f'¥{v/100:.2f}'
            elif key=='remaining' and v is None: v='不限'
            elif key=='created': v=v[:19].replace('T',' ')
            item=QTableWidgetItem(str(v if v is not None else '')); item.setToolTip(item.text()); t.setItem(r,c,item)

class Form(QDialog,Jobs):
    def __init__(self,parent,title):
        super().__init__(parent); self.init_jobs(); self.setWindowTitle(title); self.setMinimumWidth(460)
        self.layout=QVBoxLayout(self); self.form=QFormLayout(); self.form.setSpacing(16); self.layout.addLayout(self.form)
        self.error=QLabel(); self.error.setWordWrap(True); self.error.setStyleSheet('color:#ac4319'); self.layout.addWidget(self.error)
        self.buttons=QDialogButtonBox(QDialogButtonBox.StandardButton.Save|QDialogButtonBox.StandardButton.Cancel)
        self.buttons.button(QDialogButtonBox.StandardButton.Save).setText('保存')
        self.buttons.button(QDialogButtonBox.StandardButton.Cancel).setText('取消')
        self.buttons.rejected.connect(self.reject); self.layout.addWidget(self.buttons)
    def reject(self):
        if not self.jobs: super().reject()
    def submit(self,function):
        if self.jobs: return
        self.error.clear()
        self.work(function,lambda result:self.accept(),self.buttons.button(QDialogButtonBox.StandardButton.Save))

class Login(Form):
    def __init__(self,store):
        super().__init__(None,'陈程健身 · 管理员登录'); self.store=store
        self.create=not store.has_admin(); self.setWindowIcon(QIcon(str(ASSETS/'app.ico')))
        self.form.addRow(QLabel('首次使用，请创建管理员' if self.create else '登录陈程健身'))
        self.name=QLineEdit(); self.password=QLineEdit(); self.password.setEchoMode(QLineEdit.EchoMode.Password)
        self.form.addRow('用户名',self.name); self.form.addRow('密码（至少8位）' if self.create else '密码',self.password)
        self.confirm=QLineEdit(); self.confirm.setEchoMode(QLineEdit.EchoMode.Password)
        if self.create: self.form.addRow('确认密码',self.confirm)
        self.buttons.button(QDialogButtonBox.StandardButton.Save).setText('创建并登录' if self.create else '登录')
        self.buttons.accepted.connect(self.save); self.password.returnPressed.connect(self.save)
    def save(self):
        if self.create and self.password.text()!=self.confirm.text(): self.error.setText('两次密码不一致'); return
        name,password=self.name.text(),self.password.text()
        self.submit(lambda:self.store.register(name,password) if self.create else self.store.login(name,password))

class MemberForm(Form):
    def __init__(self,parent,store,row=None):
        super().__init__(parent,'编辑会员' if row else '新增会员'); self.store=store; self.row=row or {}
        self.name=QLineEdit(self.row.get('name','')); self.phone=QLineEdit(self.row.get('phone',''))
        self.phone.setMaxLength(11); self.gender=combo(['','男','女']); self.gender.setCurrentText(self.row.get('gender',''))
        self.note=QLineEdit(self.row.get('note',''))
        for title,w in [('姓名',self.name),('手机号',self.phone),('性别（可不填）',self.gender),('备注',self.note)]: self.form.addRow(title,w)
        self.buttons.accepted.connect(self.save)
    def save(self):
        values=(self.name.text(),self.phone.text(),self.gender.currentText(),self.note.text(),self.row.get('id'))
        self.submit(lambda:self.store.save_member(*values))

class PlanForm(Form):
    def __init__(self,parent,store,row=None):
        super().__init__(parent,'编辑套餐' if row else '新增套餐'); self.store=store; self.row=row or {}
        self.name=QLineEdit(self.row.get('name','')); self.kind=combo(['期限卡','次卡']); self.kind.setCurrentText(self.row.get('kind','期限卡'))
        self.price=amount(self.row.get('price',0)/100); self.days=integer(self.row.get('days',30)); self.uses=integer(self.row.get('uses') or 10)
        for title,w in [('名称',self.name),('卡类型',self.kind),('标准价格',self.price),('有效天数',self.days),('次卡次数',self.uses)]: self.form.addRow(title,w)
        self.kind.currentTextChanged.connect(lambda k:self.uses.setEnabled(k=='次卡')); self.uses.setEnabled(self.kind.currentText()=='次卡')
        self.form.addRow(QLabel('套餐修改不会影响已办理的会员卡。')); self.buttons.accepted.connect(self.save)
    def save(self):
        values=(self.name.text(),self.kind.currentText(),str(self.price.value()),self.days.value(),self.uses.value(),self.row.get('id'))
        self.submit(lambda:self.store.save_plan(*values))

class PurchaseForm(Form):
    def __init__(self,parent,store,members,plans,member=None):
        super().__init__(parent,'办理会员卡 / 续费'); self.store=store; self.token=uid('P'); self.plans=plans
        self.member=QComboBox(); self.member.setMinimumContentsLength(24)
        for m in members:
            if m['active']: self.member.addItem(f"{m['name']} · {m['phone']}",m['id'])
        if member: self.member.setCurrentIndex(self.member.findData(member))
        self.plan=QComboBox()
        for p in plans: self.plan.addItem(f"{p['name']} · {p['days']}天 · ¥{p['price']/100:.2f}"+(f" · {p['uses']}次" if p['uses'] else ''),p['id'])
        self.start=calendar(); self.paid=amount(); self.method=combo(['现金','微信','支付宝','银行卡']); self.note=QLineEdit(); self.confirm=QCheckBox('已核对实收差异及有效期重叠')
        for title,w in [('会员',self.member),('套餐',self.plan),('开始日期',self.start),('登记实收',self.paid),('线下支付方式',self.method),('备注',self.note),('',self.confirm)]: self.form.addRow(title,w)
        info=QLabel('续费创建独立新卡。开始日为第一天，到期当天仍可用。'); info.setWordWrap(True); self.form.addRow(info)
        self.plan.currentIndexChanged.connect(self.defaults); self.member.currentIndexChanged.connect(self.defaults)
        self.buttons.accepted.connect(self.save); self.defaults()
    def defaults(self):
        if self.plan.currentIndex()<0 or self.member.currentIndex()<0: return
        p=self.plans[self.plan.currentIndex()]; member=self.member.currentData(); self.paid.setValue(p['price']/100)
        self.work(lambda:self.store.suggested_start(member,p['kind']),lambda d:self.start.setDate(QDate.fromString(str(d),'yyyy-MM-dd')))
    def save(self):
        values=(self.member.currentData(),self.plan.currentData(),pydate(self.start),str(self.paid.value()),self.method.currentText(),self.note.text(),self.token,self.confirm.isChecked())
        self.submit(lambda:self.store.buy(*values))

class CheckinForm(Form):
    columns=[('number','卡号'),('plan_name','套餐'),('start','开始日期'),('end','最后可用日期'),('remaining','余次'),('today_count','今日打卡'),('status','状态')]
    def __init__(self,parent,store,member):
        super().__init__(parent,'到店打卡'); self.resize(1000,450); self.store=store; self.member=member; self.token=uid('V')
        self.form.addRow(QLabel(f"{member['name']} · {member['phone']} · {'启用' if member['active'] else '停用'}"))
        self.table=table(self.columns); self.layout.insertWidget(1,self.table)
        self.buttons.button(QDialogButtonBox.StandardButton.Save).setText('使用选中卡打卡'); self.buttons.accepted.connect(self.save)
        self.work(self.load,self.loaded)
    def load(self):
        rows=self.store.cards(self.member['id']); counts=self.store.query('SELECT card_id,COUNT(*) AS n FROM visits WHERE substr(created,1,10)=? GROUP BY card_id',(str(today()),))
        counts={r['card_id']:r['n'] for r in counts}
        for r in rows:
            r['today_count']=counts.get(r['id'],0); r['status']='可用' if self.member['active'] and available(r) else '不可用'
        return rows
    def loaded(self,rows):
        self.rows=rows; fill(self.table,rows,self.columns)
        if rows: self.table.selectRow(0)
    def save(self):
        i=self.table.currentRow()
        if i<0: self.error.setText('请选择会员卡'); return
        if self.jobs: return
        card=self.rows[i]['id']
        self.work(lambda:self.store.visit(card,self.token),self.success,self.buttons.button(QDialogButtonBox.StandardButton.Save))
    def success(self,message): QMessageBox.information(self,'打卡结果',message); self.accept()

COLUMNS={
 'members':[('number','会员编号'),('name','姓名'),('phone','手机号'),('gender','性别'),('active','状态'),('created','创建时间'),('note','备注')],
 'plans':[('name','套餐'),('kind','卡类型'),('price','标准价'),('days','有效天数'),('uses','次卡次数'),('active','状态')],
 'sales':[('name','会员'),('number','业务单号'),('card_number','卡号'),('plan_name','套餐'),('amount','登记实收'),('method','支付方式'),('created','时间'),('note','备注')],
 'visits':[('name','会员'),('member_number','会员编号'),('card_number','卡号'),('plan_name','套餐'),('created','打卡时间')],
 'cards':[('name','会员'),('number','卡号'),('plan_name','套餐'),('kind','类型'),('start','开始日期'),('end','最后可用日期'),('remaining','余次')],
}

class Page(QWidget,Jobs):
    def __init__(self,window,kind):
        super().__init__(); self.init_jobs(); self.window=window; self.store=window.store; self.kind=kind; self.page=0; self.rows=[]; self.loaded=False
        layout=QVBoxLayout(self); self.title=QLabel({'members':'会员','plans':'套餐','sales':'办卡记录','visits':'打卡记录','cards':'会员卡'}[kind]); self.title.setObjectName('title'); layout.addWidget(self.title)
        tools=QHBoxLayout(); layout.addLayout(tools)
        self.search=QLineEdit(); self.search.setPlaceholderText('搜索姓名、手机号或会员编号'); self.search.returnPressed.connect(self.refresh)
        self.state=combo(['全部','启用','停用']); self.state.currentTextChanged.connect(self.refresh)
        self.date_filter=QCheckBox('按日期筛选'); self.start=calendar(today().replace(day=1)); self.end=calendar()
        if kind!='plans': tools.addWidget(self.search,1)
        if kind=='members': tools.addWidget(self.state)
        if kind in ('sales','visits'):
            tools.addWidget(self.date_filter); tools.addWidget(self.start); tools.addWidget(QLabel('至')); tools.addWidget(self.end)
        tools.addWidget(button('查询',self.refresh,'search'))
        actions=QHBoxLayout(); layout.addLayout(actions)
        if kind=='members':
            actions.addWidget(button('新增会员',lambda:self.edit(False),'user-plus'))
            actions.addWidget(button('编辑',lambda:self.edit(True),'pencil'))
            actions.addWidget(button('办卡 / 续费',self.buy,'credit-card'))
            actions.addWidget(button('到店打卡',self.checkin,'check'))
            actions.addWidget(button('停用 / 启用',self.toggle,'ban'))
        if kind=='plans':
            actions.addWidget(button('新增套餐',lambda:self.edit(False),'plus')); actions.addWidget(button('编辑',lambda:self.edit(True),'pencil')); actions.addWidget(button('停用 / 启用',self.toggle,'ban'))
        if kind in ('members','visits'): actions.addWidget(button('导出 CSV',self.export,'download'))
        actions.addStretch()
        self.table=table(COLUMNS[kind]); layout.addWidget(self.table,1)
        bottom=QHBoxLayout(); layout.addLayout(bottom)
        self.previous=button('上一页',lambda:self.turn(-1)); self.next=button('下一页',lambda:self.turn(1)); self.counter=QLabel()
        bottom.addWidget(self.counter); bottom.addStretch(); bottom.addWidget(self.previous); bottom.addWidget(self.next)
    def refresh(self):
        if self.jobs: return
        search=self.search.text(); state=self.state.currentText(); start=pydate(self.start) if self.date_filter.isChecked() else None; end=pydate(self.end) if self.date_filter.isChecked() else None
        if start and start>end: QMessageBox.warning(self,'日期条件','开始日期不能晚于结束日期'); return
        def load():
            if self.kind=='members': return self.store.members(search,state)
            if self.kind=='plans': return self.store.plans()
            if self.kind=='cards': return [c for c in self.store.cards() if search in c['name'] or search in c['phone'] or search in c['number']]
            return self.store.records(self.kind,search,start,end)
        self.work(load,self.loaded_rows)
    def loaded_rows(self,rows): self.rows=rows; self.page=0; self.loaded=True; self.render()
    def render(self):
        fill(self.table,self.rows[self.page*20:(self.page+1)*20],COLUMNS[self.kind])
        self.counter.setText(f'共 {len(self.rows)} 条 · 第 {self.page+1} 页'+(' · 暂无记录' if not self.rows else ''))
        self.previous.setEnabled(self.page>0); self.next.setEnabled((self.page+1)*20<len(self.rows))
    def turn(self,delta): self.page+=delta; self.render()
    def selected(self):
        i=self.table.currentRow()
        if i<0: QMessageBox.information(self,'请选择','请先选择一行记录'); return None
        return self.rows[self.page*20+i]
    def edit(self,existing):
        row=self.selected() if existing else None
        if existing and row is None: return
        dialog=(MemberForm if self.kind=='members' else PlanForm)(self,self.store,row)
        if dialog.exec(): self.refresh()
    def toggle(self):
        row=self.selected()
        if row and QMessageBox.question(self,'确认状态变更','确认停用 / 启用此记录？会员停用不会延长会员卡有效期。')==QMessageBox.StandardButton.Yes:
            self.work(lambda:self.store.toggle(self.kind,row['id']),lambda _:self.refresh())
    def buy(self):
        row=self.selected()
        if not row: return
        if not row['active']: QMessageBox.warning(self,'无法办卡','该会员已停用'); return
        def ready(data):
            members,plans=data
            if not plans: QMessageBox.warning(self,'无法办卡','请先添加启用套餐'); return
            if PurchaseForm(self,self.store,members,plans,row['id']).exec(): self.window.notify('办卡成功'); self.refresh()
        self.work(lambda:(self.store.members(),[p for p in self.store.plans() if p['active']]),ready)
    def checkin(self):
        row=self.selected()
        if row: CheckinForm(self,self.store,row).exec()
    def export(self):
        if not self.loaded: return
        path,_=QFileDialog.getSaveFileName(self,'导出当前筛选的全部记录','会员.csv' if self.kind=='members' else '打卡记录.csv','CSV (*.csv)')
        if path:
            rows=list(self.rows)
            self.work(lambda:export_csv(path,rows,COLUMNS[self.kind]),lambda _:self.window.notify('CSV 已导出'))

class Home(QWidget,Jobs):
    def __init__(self,window):
        super().__init__(); self.init_jobs(); self.window=window
        layout=QVBoxLayout(self); title=QLabel('首页'); title.setObjectName('title'); layout.addWidget(title)
        self.summary=QLabel(); self.summary.setObjectName('summary'); layout.addWidget(self.summary)
        actions=QHBoxLayout(); layout.addLayout(actions)
        actions.addWidget(button('搜索会员 / 到店打卡',lambda:window.go(1),'search'))
        actions.addWidget(button('新增会员',self.add,'user-plus')); actions.addWidget(button('刷新',self.refresh,'refresh-cw')); actions.addStretch()
        layout.addWidget(QLabel('未来7天到期的可用卡'))
        self.table=table(COLUMNS['cards']); layout.addWidget(self.table,1)
    def add(self):
        if MemberForm(self,self.window.store).exec(): self.refresh()
    def refresh(self):
        if not self.jobs: self.work(self.window.store.dashboard,self.loaded)
    def loaded(self,data):
        self.summary.setText(f"会员总数  {data['total']}       有效会员  {data['valid']}       今日打卡人数  {data['visits']}\n本月登记实收金额    ¥{data['amount']/100:.2f}")
        fill(self.table,data['expiring'],COLUMNS['cards'])

class Window(QMainWindow,Jobs):
    def __init__(self,store,data_dir,demo=False):
        super().__init__(); self.init_jobs(); self.store=store; self.data_dir=data_dir
        self.setWindowTitle('陈程健身'+(' · 演示数据' if demo else '')); self.setWindowIcon(QIcon(str(ASSETS/'app.ico')))
        self.resize(1240,780); self.setMinimumSize(900,600)
        container=QWidget(); self.setCentralWidget(container); layout=QHBoxLayout(container); layout.setContentsMargins(0,0,0,0); layout.setSpacing(0)
        sidebar=QWidget(); sidebar.setObjectName('sidebar'); sidebar.setFixedWidth(182); side=QVBoxLayout(sidebar)
        brand=QLabel('陈程健身'); brand.setObjectName('brand'); side.addWidget(brand)
        if demo: label=QLabel('演示数据'); label.setStyleSheet('color:#ae501d'); side.addWidget(label)
        self.nav=QListWidget(); self.nav.addItems(['首页','会员','套餐','办卡记录','打卡记录','会员卡']); side.addWidget(self.nav)
        side.addWidget(button('退出登录',self.logout,'log-out')); layout.addWidget(sidebar)
        self.stack=QStackedWidget(); layout.addWidget(self.stack,1)
        self.pages=[Home(self)]+[Page(self,k) for k in ('members','plans','sales','visits','cards')]
        for page in self.pages: self.stack.addWidget(page)
        self.nav.currentRowChanged.connect(self.go); self.nav.setCurrentRow(0)
        menu=self.menuBar().addMenu('数据')
        for title,callback in [('打开数据目录',lambda:QDesktopServices.openUrl(QUrl.fromLocalFile(str(data_dir)))),('备份数据库',self.backup),('恢复 / 导入旧数据库',self.restore)]:
            action=QAction(title,self); action.triggered.connect(callback); menu.addAction(action)
        self.statusBar().showMessage('演示数据 · 与正式数据库分开' if demo else '本地数据 · '+str(store.path))
        self.logged_out=False
    def go(self,index):
        self.nav.setCurrentRow(index); self.stack.setCurrentIndex(index); self.pages[index].refresh()
        if index==1: self.pages[index].search.setFocus()
    def notify(self,text): self.statusBar().showMessage(text,8000)
    def busy(self): return bool(self.jobs or any(p.jobs for p in self.pages))
    def logout(self):
        if self.busy(): return
        self.logged_out=True; self.close()
    def closeEvent(self,event):
        if self.busy(): QMessageBox.information(self,'正在处理','请等待当前操作完成后关闭'); event.ignore()
        else: event.accept()
    def backup(self):
        if self.busy(): return
        path,_=QFileDialog.getSaveFileName(self,'备份数据库',str(self.data_dir/'backups'/f'备份-{today()}.db'),'SQLite (*.db)')
        if path:
            Path(path).parent.mkdir(parents=True,exist_ok=True)
            self.setEnabled(False)
            self.work(lambda:self.store.backup(path),lambda _:(self.setEnabled(True),self.notify('备份完成')))
            # 结束信号同时处理失败路径，防止窗口保持禁用。
            for job in list(self.jobs): job.signals.error.connect(lambda _:self.setEnabled(True))
    def restore(self):
        if self.busy(): return
        path,_=QFileDialog.getOpenFileName(self,'恢复数据库（也支持旧网页版本数据库）','','SQLite (*.db *.sqlite *.sqlite3)')
        if not path: return
        if QMessageBox.question(self,'确认恢复','将校验所选数据库并替换当前数据。当前数据库会先自动备份。恢复后需重新登录，是否继续？')!=QMessageBox.StandardButton.Yes: return
        self.setEnabled(False)
        def done(_): self.setEnabled(True); self.logged_out=True; self.close()
        self.work(lambda:self.store.restore(path,self.data_dir/'backups'),done)
        for job in list(self.jobs): job.signals.error.connect(lambda _:self.setEnabled(True))

STYLE='''
QWidget { font-family: "Microsoft YaHei UI", "Segoe UI"; font-size: 10pt; color: #30352f; }
QMainWindow, QDialog { background: #f7f8f5; }
QDialog { padding: 14px; }
QWidget#sidebar { background: #ecefe8; border-right: 1px solid #dce1d6; }
QLabel#brand { font-size: 19pt; font-weight: 600; padding: 24px 6px; }
QLabel#title { font-size: 22pt; font-weight: 600; padding: 16px 4px; }
QLabel#summary { background: white; padding: 24px; font-size: 15pt; line-height: 1.8; }
QListWidget { background: transparent; border: none; outline: none; }
QListWidget::item { padding: 15px 12px; margin: 2px 0; border-radius: 5px; }
QListWidget::item:selected { background: #f8e5d8; color: #a74416; }
QPushButton { padding: 8px 13px; background: white; border: 1px solid #cdd4c7; border-radius: 5px; }
QPushButton:hover { background: #fff1e6; border-color: #b75a27; }
QPushButton:pressed { background: #efd5c3; }
QPushButton:disabled { color: #a2a89d; background: #f0f1ee; }
QPushButton:default { background: #b65724; color: white; }
QLineEdit, QComboBox, QSpinBox, QDoubleSpinBox, QDateEdit { padding: 7px; background: white; border: 1px solid #cdd4c7; border-radius: 4px; min-height: 22px; }
QLineEdit:focus, QComboBox:focus { border: 1px solid #b65724; }
QTableWidget { background: white; alternate-background-color: #fafbf8; border: 1px solid #e0e4da; gridline-color: #edf0e8; selection-background-color: #f7e1d1; selection-color: #30352f; }
QHeaderView::section { background: #edf0e8; padding: 10px; border: none; border-bottom: 1px solid #dce1d6; font-weight: 600; }
QStackedWidget { padding: 20px; }
QStatusBar { color: #71796a; }
'''


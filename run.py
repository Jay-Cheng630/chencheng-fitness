import argparse,getpass,socket,threading,webbrowser
from werkzeug.security import generate_password_hash
from werkzeug.serving import make_server
from app import create_app,ROOT
from db import connect,initialize
from business import *

def main():
    p=argparse.ArgumentParser(); p.add_argument('--demo',action='store_true'); p.add_argument('--seed-demo',action='store_true'); p.add_argument('--port',type=int,default=5000); p.add_argument('--no-browser',action='store_true'); args=p.parse_args()
    path=ROOT/'instance'/('demo.db' if args.demo or args.seed_demo else 'fitness.db'); initialize(path)
    with connect(path) as d:
        if not d.execute('SELECT 1 FROM admins').fetchone():
            print('首次使用：创建管理员（密码不会显示）')
            name=input('用户名：').strip()
            if not name: raise SystemExit('用户名不能为空')
            password=getpass.getpass('密码（至少8位）：')
            if len(password)<8 or password!=getpass.getpass('再次输入：'): raise SystemExit('密码不足8位或两次输入不一致')
            d.execute('INSERT INTO admins VALUES(?,?)',(name,generate_password_hash(password)))
    if args.seed_demo:
        with connect(path) as d:
            if d.execute('SELECT 1 FROM members').fetchone(): raise SystemExit('演示库已有数据；停止程序后备份并手动删除 instance/demo.db，再重新初始化。')
            for i in range(12):
                d.execute('INSERT INTO members(number,name,phone,active,created) VALUES(?,?,?,?,?)',(uid('M'),f'演示会员{i+1:02}',f'1390000{i:04}',0 if i==7 else 1,stamp()))
            d.commit()
            for i in range(12):
                start=today()+timedelta(days=(-40 if i==1 else 5 if i==2 else -27 if i==5 else -2))
                purchase(d,i+1,4 if i in (3,4) else 1,start,29900 if i in (3,4) else 19900,'现金','演示数据',uid('D'))
            purchase(d,1,4,today(),29900,'微信','演示多卡',uid('D'))
            d.execute('UPDATE cards SET remaining=0 WHERE member_id=5'); d.commit()
            for i in (1,4,6): checkin(d,i,uid('V'))
        print('演示数据已生成：',path); return
    app=create_app(path)
    try: server=make_server('127.0.0.1',args.port,app,threaded=True)
    except (OSError,SystemExit): raise SystemExit(f'端口 {args.port} 已被占用，请使用 --port 指定其他端口。')
    url=f'http://127.0.0.1:{args.port}'; print('陈程健身：',url)
    if not args.no_browser: threading.Timer(0.7,lambda:webbrowser.open(url)).start()
    server.serve_forever()

if __name__=='__main__': main()

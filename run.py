import argparse
import ctypes
import logging
import os
import sys
from pathlib import Path
from PySide6.QtCore import QLockFile, QStandardPaths
from PySide6.QtWidgets import QApplication, QDialog, QMessageBox
from desktop import Login, Window, STYLE
from store import Store, seed_demo

VERSION='1.0.0'

def main():
    parser=argparse.ArgumentParser(); parser.add_argument('--demo',action='store_true'); args=parser.parse_args()
    if sys.platform=='win32': ctypes.windll.shell32.SetCurrentProcessExplicitAppUserModelID('ChenCheng.Fitness.Desktop.1')
    app=QApplication(sys.argv); app.setApplicationName('ChenChengFitness'); app.setOrganizationName('ChenCheng'); app.setApplicationVersion(VERSION)
    app.setStyle('Fusion'); app.setStyleSheet(STYLE); app.setQuitOnLastWindowClosed(False)
    data_dir=Path(os.environ.get('LOCALAPPDATA',QStandardPaths.writableLocation(QStandardPaths.StandardLocation.AppLocalDataLocation)))/'ChenChengFitness'
    for folder in ('data','logs','config','backups'): (data_dir/folder).mkdir(parents=True,exist_ok=True)
    from logging.handlers import RotatingFileHandler
    handler=RotatingFileHandler(data_dir/'logs'/'desktop.log',maxBytes=2000000,backupCount=3,encoding='utf-8')
    logging.basicConfig(handlers=[handler],level=logging.INFO,format='%(asctime)s %(levelname)s %(message)s')
    def report_error(kind, error, trace):
        logging.error('界面异常', exc_info=(kind,error,trace))
        QMessageBox.critical(None,'操作失败','请重试；如反复出现，请查看日志：'+str(data_dir/'logs'/'desktop.log'))
    sys.excepthook=report_error
    lock=QLockFile(str(data_dir/'config'/('demo.lock' if args.demo else 'fitness.lock')))
    if not lock.tryLock(100): QMessageBox.information(None,'陈程健身','程序已在运行，请切换到已有窗口。'); return 0
    try:
        store=Store(data_dir/'data'/('demo.db' if args.demo else 'fitness.db'))
        if args.demo: seed_demo(store)
        while True:
            login=Login(store)
            if login.exec()!=QDialog.DialogCode.Accepted: break
            window=Window(store,data_dir,args.demo); window.show()
            from PySide6.QtCore import QEventLoop
            loop=QEventLoop()
            window.setAttribute(__import__('PySide6.QtCore',fromlist=['Qt']).Qt.WidgetAttribute.WA_DeleteOnClose)
            window.destroyed.connect(loop.quit); loop.exec()
            if not window.logged_out: break
        return 0
    except Exception:
        logging.exception('启动失败')
        QMessageBox.critical(None,'启动失败',f'无法启动陈程健身。请查看日志：\n{data_dir / "logs" / "desktop.log"}')
        return 1
    finally: lock.unlock()

if __name__=='__main__': sys.exit(main())

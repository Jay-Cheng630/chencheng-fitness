import os,tempfile,unittest
os.environ.setdefault('QT_QPA_PLATFORM','offscreen')
from pathlib import Path
from PySide6.QtWidgets import QApplication,QDialogButtonBox,QMessageBox
from PySide6.QtTest import QTest
from PySide6.QtCore import Qt,QThreadPool
from desktop import Login,MemberForm,PurchaseForm,CheckinForm,Window
from store import Store,seed_demo,export_csv
from business import today

app=QApplication.instance() or QApplication([])
def settle(widget):
 for _ in range(500):
  app.processEvents(); QTest.qWait(10)
  if not widget.jobs: break
 assert not widget.jobs,'后台任务超时'
def save(dialog):
 dialog.show(); QTest.mouseClick(dialog.buttons.button(QDialogButtonBox.StandardButton.Save),Qt.MouseButton.LeftButton); settle(dialog)

class DesktopFlow(unittest.TestCase):
 def test_flow(self):
  with tempfile.TemporaryDirectory() as folder:
   store=Store(Path(folder)/'test.db'); login=Login(store)
   login.name.setText('admin'); login.password.setText('demo-password'); login.confirm.setText('demo-password'); save(login)
   self.assertEqual(login.result(),1)
   member=MemberForm(None,store); member.name.setText('演示桌面测试'); member.phone.setText('13912345678'); save(member)
   self.assertEqual(member.result(),1); m=store.members()[0]
   purchase=PurchaseForm(None,store,[m],store.plans(),m['id']); settle(purchase); save(purchase)
   self.assertEqual(purchase.result(),1); self.assertEqual(len(store.cards()),1)
   again=PurchaseForm(None,store,[m],store.plans(),m['id']); settle(again)
   self.assertGreater(again.start.date().toString('yyyy-MM-dd'),str(today())); again.reject()
   original=QMessageBox.information; QMessageBox.information=lambda *a:QMessageBox.StandardButton.Ok
   try:
    check=CheckinForm(None,store,m); settle(check); save(check); self.assertEqual(check.result(),1)
   finally: QMessageBox.information=original
   self.assertEqual(len(store.records('visits')),1)
   self.assertEqual(store.dashboard()['visits'],1)
   export_csv(Path(folder)/'out.csv',store.members(),[('name','姓名')]); self.assertTrue((Path(folder)/'out.csv').read_bytes().startswith(b'\xef\xbb\xbf'))
   store.backup(Path(folder)/'backup.db'); store.save_member('新增演示','13912345679','','')
   store.restore(Path(folder)/'backup.db',Path(folder)/'backups'); self.assertEqual(len(store.members()),1)
   self.assertEqual(len(Store(store.path).cards()),1)
   for factor in (1,1.25,1.5):
    window=Window(store,Path(folder),True); window.resize(int(1240/factor),int(780/factor)); window.show(); settle(window.pages[0]); window.close(); app.processEvents()

if __name__=='__main__': unittest.main()

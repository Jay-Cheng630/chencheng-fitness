import tempfile,unittest
from pathlib import Path
from datetime import timedelta
from store import Store,export_csv,seed_demo
from business import today,uid
from db import connect

class DesktopRules(unittest.TestCase):
 def test_demo_filters_and_safety(self):
  with tempfile.TemporaryDirectory() as folder:
   store=Store(Path(folder)/'demo.db'); seed_demo(store)
   self.assertEqual(len(store.members()),12); self.assertEqual(store.dashboard()['visits'],3)
   self.assertEqual(store.dashboard()['valid'],8); self.assertEqual(store.dashboard()['amount'],288700)
   self.assertEqual(len(store.records('visits','演示会员01',today(),today())),1)
   self.assertEqual(len(store.records('visits','',today()+timedelta(days=1),None)),0)
   rows=store.members(); m=next(r for r in rows if r['name']=='演示会员05')
   with self.assertRaises(ValueError): store.visit(store.cards(m['id'])[0]['id'],uid('V'))
   self.assertEqual(store.suggested_start(m['id'],'次卡'),today())
   store.save_plan('测试','次卡','30',1,1)
   old=store.cards(m['id'])[0]['plan_name']; store.save_plan('新名','次卡','50',3,2,4)
   self.assertEqual(store.cards(m['id'])[0]['plan_name'],old)
   bad=Path(folder)/'bad.db'
   with connect(bad) as db: db.execute('CREATE TABLE other(x)')
   with self.assertRaises(ValueError): store.restore(bad,Path(folder)/'backups')
   self.assertEqual(len(store.members()),12)
   out=Path(folder)/'csv.csv'; export_csv(out,[{'name':' =1+1'},{'name':'\t危险'}],[('name','姓名')])
   self.assertIn("' =1+1",out.read_text(encoding='utf-8-sig'))
   self.assertIn("'\t危险",out.read_text(encoding='utf-8-sig'))
 def test_duplicate_purchase_and_disabled(self):
  with tempfile.TemporaryDirectory() as folder:
   s=Store(Path(folder)/'test.db'); s.save_member('演示测试','13911112222','',''); m=s.members()[0]['id']
   values=(m,4,today(),'299','现金','','same',True)
   s.buy(*values); s.buy(*values); self.assertEqual(len(s.cards()),1)
   self.assertEqual(len(s.records('sales')),1)
   s.toggle('members',m)
   with self.assertRaises(ValueError): s.buy(m,1,today(),'199','现金','',uid('P'),True)
   with self.assertRaises(ValueError): s.visit(s.cards()[0]['id'],uid('V'))

if __name__=='__main__': unittest.main()

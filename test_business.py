import tempfile,unittest
from pathlib import Path
from datetime import timedelta
from concurrent.futures import ThreadPoolExecutor
from werkzeug.security import generate_password_hash
from app import create_app
from db import connect,initialize
from business import *

class Rules(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory(); self.path=Path(self.tmp.name)/'test.db'; initialize(self.path)
  with connect(self.path) as d:
   d.execute('INSERT INTO admins VALUES(?,?)',('admin',generate_password_hash('test-password')))
   d.execute('INSERT INTO members(number,name,phone,created) VALUES(?,?,?,?)',('M1','演示测试','13900000000',stamp()))
  self.app=create_app(self.path); self.app.testing=True; self.client=self.app.test_client()
 def tearDown(self): self.tmp.cleanup()
 def buy(self,plan=1,start=None,token='buy'):
  with connect(self.path) as d: purchase(d,1,plan,start or today(),19900,'现金','',token)
 def test_routes_and_auth(self):
  self.assertEqual(self.client.get('/members').status_code,302)
  self.client.get('/login')
  with self.client.session_transaction() as s: csrf=s['csrf']
  self.assertEqual(self.client.post('/login',data={'csrf':csrf,'name':'admin','password':'test-password'}).status_code,302)
  self.buy()
  for url in ['/','/members','/plans','/purchase','/checkin?q=演示','/records/cards','/records/sales','/records/visits','/members?export=1']:
   self.assertEqual(self.client.get(url).status_code,200,url)
  self.assertEqual(self.client.post('/members',data={}).status_code,400)
 def test_purchase_snapshot_duplicate_and_dates(self):
  self.buy(); self.buy()
  with connect(self.path) as d:
   self.assertEqual(d.execute('SELECT COUNT(*) FROM cards').fetchone()[0],1)
   c=d.execute('SELECT * FROM cards').fetchone(); self.assertEqual(c['end'],str(today()+timedelta(days=29)))
   self.assertTrue(available(c,date.fromisoformat(c['end']))); self.assertFalse(available(c,today()-timedelta(days=1)))
   d.execute('UPDATE plans SET name=?,days=10',('改名',))
   self.assertEqual(d.execute('SELECT plan_name FROM cards').fetchone()[0],'月卡')
 def test_visits(self):
  self.buy()
  with connect(self.path) as d:
   checkin(d,1,'v1'); checkin(d,1,'v1')
   with self.assertRaises(ValueError): checkin(d,1,'v2')
   self.assertEqual(d.execute('SELECT COUNT(*) FROM visits').fetchone()[0],1)
 def test_concurrency_and_disabled(self):
  self.buy(4)
  with connect(self.path) as d: d.execute('UPDATE cards SET remaining=1')
  def enter(i):
   try:
    with connect(self.path) as d: checkin(d,1,str(i))
    return True
   except ValueError: return False
  with ThreadPoolExecutor(max_workers=4) as pool: self.assertEqual(sum(pool.map(enter,range(4))),1)
  with connect(self.path) as d:
   self.assertEqual(d.execute('SELECT remaining FROM cards').fetchone()[0],0)
   d.execute('UPDATE members SET active=0'); d.commit()
   with self.assertRaises(ValueError): purchase(d,1,1,today(),0,'现金','','x')
 def test_validation_and_restart(self):
  for x in ['NaN','-1','1.001','abc']:
   with self.assertRaises(ValueError): money(x)
  self.buy(start=today()-timedelta(days=31))
  with connect(self.path) as d:
   with self.assertRaises(ValueError): checkin(d,1,'v')
  initialize(self.path)
  with connect(self.path) as d: self.assertEqual(d.execute('SELECT COUNT(*) FROM cards').fetchone()[0],1)

if __name__=='__main__': unittest.main()

import unittest,json,threading,urllib.request,urllib.error,tempfile
from pathlib import Path
from unittest.mock import patch
from http.server import ThreadingHTTPServer
from pypdf import PdfWriter
import server

class FootprintHttpTests(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory();self.store=Path(self.tmp.name)
  self.patch=patch.object(server,'STORE',self.store);self.patch.start()
  self.http=ThreadingHTTPServer(('127.0.0.1',0),server.Handler)
  self.thread=threading.Thread(target=self.http.serve_forever,daemon=True);self.thread.start()
 def tearDown(self):
  self.http.shutdown();self.http.server_close();self.thread.join();self.patch.stop();self.tmp.cleanup()
 def post(self,body):
  req=urllib.request.Request('http://127.0.0.1:'+str(self.http.server_port)+'/v1/footprints',data=json.dumps(body).encode(),headers={'Content-Type':'application/json'})
  try:
   with urllib.request.urlopen(req) as response:return response.status,json.load(response)
  except urllib.error.HTTPError as e:return e.code,json.load(e)
 def test_invalid_and_missing_document(self):
  self.assertEqual(self.post({'documentId':'../x','partNumber':'TEST'})[0],400)
  self.assertEqual(self.post({'documentId':'a'*64,'partNumber':'TEST'})[0],404)
  self.assertEqual(self.post({'documentId':'a'*64,'partNumber':'---'})[0],400)
 def test_real_pdf_forwarded_and_other_part_rejected(self):
  data=Path(__file__).with_name('sample.pdf').read_bytes();doc='a'*64;(self.store/(doc+'.pdf')).write_bytes(data)
  with patch.object(server,'create_pads',return_value={'pads':[],'status':'incomplete'}) as create:
   code,result=self.post({'documentId':doc,'partNumber':'BZX84C2V4LT1G'})
   self.assertEqual(code,200);self.assertEqual(create.call_args.args[0],data)
   self.assertEqual(result['status'],'incomplete')
   code,_=self.post({'documentId':doc,'partNumber':'WRONG-PART'})
   self.assertEqual(code,400);self.assertEqual(create.call_count,1)
 def test_provider_error_is_visible(self):
  doc='a'*64;(self.store/(doc+'.pdf')).write_bytes(Path(__file__).with_name('sample.pdf').read_bytes())
  with patch.object(server,'create_pads',side_effect=server.AIError('provider unavailable')):
   code,result=self.post({'documentId':doc,'partNumber':'BZX84C2V4LT1G'})
  self.assertEqual(code,503);self.assertEqual(result['error'],'provider unavailable')

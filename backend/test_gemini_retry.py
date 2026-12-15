import io,json,unittest,urllib.error
from unittest.mock import patch
import gemini
class GeminiRetryTests(unittest.TestCase):
 def response(self):return io.BytesIO(json.dumps({'candidates':[{'finishReason':'STOP','content':{'parts':[{'text':'{}'}]}}]}).encode())
 def test_transient_error_retried_once(self):
  error=urllib.error.HTTPError('https://example.invalid',503,'unavailable',{},None)
  with patch.object(gemini,'settings',return_value={'GEMINI_API_KEY':'test'}),patch.object(gemini.urllib.request,'urlopen',side_effect=[error,self.response()]) as request,patch.object(gemini.time,'sleep'):
   self.assertEqual(gemini.generate('test',{}),{})
   self.assertEqual(request.call_count,2)
 def test_quota_not_retried(self):
  error=urllib.error.HTTPError('https://example.invalid',429,'quota',{},None)
  with patch.object(gemini,'settings',return_value={'GEMINI_API_KEY':'test'}),patch.object(gemini.urllib.request,'urlopen',side_effect=error) as request:
   with self.assertRaises(gemini.AIError):gemini.generate('test',{})
   self.assertEqual(request.call_count,1)

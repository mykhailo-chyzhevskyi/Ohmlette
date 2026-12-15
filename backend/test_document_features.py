import base64
import io
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from pypdf import PdfWriter
import gemini
import server
from document_features import answer_question

class DocumentFeatureTests(unittest.TestCase):
    def test_pdf_sent_with_text(self):
        captured=[]
        response={'candidates':[{'finishReason':'STOP','content':{'parts':[{'text':'{}'}]}}]}
        def request(req,timeout):
            captured.append(json.loads(req.data));return io.BytesIO(json.dumps(response).encode())
        with patch.object(gemini,'settings',return_value={'GEMINI_API_KEY':'test','GEMINI_MODEL':'test'}),patch.object(gemini.urllib.request,'urlopen',side_effect=request):
            gemini.generate('page text',{},b'%PDF-test')
        parts=captured[0]['contents'][0]['parts']
        self.assertEqual(base64.b64decode(parts[0]['inlineData']['data']),b'%PDF-test')
        self.assertEqual(parts[1]['text'],'page text')

    def test_answer_needs_real_sources(self):
        output={'answer':'invented','inference':'guessed','sources':[{'page':2,'quote':'not on page'}]}
        with patch('document_features.generate',return_value=output):
            result=answer_question(b'pdf',[(1,'real source text')],'R1','Question?')
        self.assertEqual(result['sources'],[])
        self.assertEqual(result['inference'],'')
        self.assertNotEqual(result['answer'],'invented')

    def test_answer_separates_inference(self):
        output={'answer':'fact','inference':'interpretation','sources':[{'page':1,'quote':'real source text'}]}
        with patch('document_features.generate',return_value=output):
            self.assertEqual(answer_question(b'pdf',[(1,'real source text')],'R1','Question?')['inference'],'interpretation')

    def test_partial_invalid_citations_rejected(self):
        output={'answer':'fact','inference':'','sources':[{'page':1,'quote':'real source text'},{'page':2,'quote':'wrong text'}]}
        with patch('document_features.generate',return_value=output),self.assertRaises(gemini.AIError):
            answer_question(b'pdf',[(1,'real source text')],'R1','Question?')

    def test_cache_and_forced_analysis(self):
        writer=PdfWriter();writer.add_blank_page(width=100,height=100);buffer=io.BytesIO();writer.write(buffer)
        class Page:
            def extract_text(self):return 'TEST123 exact component '+'description '*30
        class Reader:
            is_encrypted=False
            pages=[Page()]
        result={'type':'resistor','summary':'test','parameters':[],'limitations':[],'missingFields':['Опір'],'identity':[]}
        with tempfile.TemporaryDirectory() as folder,patch.object(server,'STORE',Path(folder)),patch.object(server,'PdfReader',return_value=Reader()),patch.object(server,'settings',return_value={'OHMLETTE_AI':'gemini'}),patch.object(server,'model_name',return_value='test'),patch.object(server,'extract',return_value=result) as extract,patch.object(server,'create_pads',return_value={'status':'incomplete','pads':[]}):
            first=server.make_card(buffer.getvalue(),'TEST123')
            second=server.make_card(buffer.getvalue(),'TEST123')
            self.assertFalse(first['cacheHit']);self.assertTrue(second['cacheHit']);self.assertEqual(extract.call_count,1)
            server.make_card(buffer.getvalue(),'TEST123',True);self.assertEqual(extract.call_count,2)
            server.make_card(buffer.getvalue(),'TEST123X');self.assertEqual(extract.call_count,2)

if __name__=='__main__':unittest.main()

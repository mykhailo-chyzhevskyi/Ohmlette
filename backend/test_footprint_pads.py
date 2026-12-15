import unittest
from footprint_pads import validate_pads, derive_centres, create_pads
from unittest.mock import patch
import copy
from gemini import AIError
class PadTests(unittest.TestCase):
 def card(self):return {'package':'SMD2','basis':'manufacturer_land_pattern','reason':'test','measurements':[{'kind':'outer_span_x','value':3,'page':1},{'kind':'pad_width','value':1,'page':1}],'sources':[{'page':1,'description':'Drawing'}],'pads':[dict(number=str(i+1),shape='rect',x=x,y=0,width=1,height=2,rotation=0,drill=0) for i,x in enumerate((-1,1))]}
 def test_valid(self):self.assertEqual(validate_pads(self.card(),2)['warnings'],[])
 def test_wrong_span(self):
  c=self.card();c['pads'][1]['x']=1.1
  with self.assertRaises(AIError):validate_pads(c,2)
 def test_sot23_rounding_regression(self):
  c=self.card();c['measurements']=[{'kind':'pad_height','value':0.95,'page':1},{'kind':'outer_span_y','value':2.90,'page':1}]
  c['pads']=[dict(number=str(i+1),shape='rect',x=x,y=y,width=.56,height=.9,rotation=0,drill=0) for i,(x,y) in enumerate(((-.95,-1),(.95,-1),(0,1)))]
  with self.assertRaises(AIError):validate_pads(c,2)
  for p in c['pads']:p['height']=.95;p['y']=.975 if p['number']=='3' else -.975
  self.assertEqual(validate_pads(c,2)['warnings'],[])
 def test_duplicate(self):
  c=self.card();c['pads'][1]['number']='1'
  with self.assertRaises(AIError):validate_pads(c,2)
 def test_nan(self):
  c=self.card();c['pads'][0]['x']=float('nan')
  with self.assertRaises(AIError):validate_pads(c,2)
 def test_overlap(self):
  c=self.card();c['basis']='inferred';c['pads'][1]['x']=-1;c['measurements']=[{'kind':'pad_width','value':1,'page':1}];self.assertTrue(validate_pads(c,2)['warnings'])
 def test_drill(self):
  c=self.card();c['pads'][0]['drill']=1
  with self.assertRaises(AIError):validate_pads(c,2)
 def test_missing_dimensions(self):
  c=self.card();c['basis']='insufficient_data'
  with self.assertRaises(AIError):validate_pads(c,2)
class DerivedCentresTests(unittest.TestCase):
 def test_symmetric_rows_use_source_dimensions(self):
  c=PadTests().card();c['symmetricTwoRows']={'x':True,'y':False};c['measurements'][0]['value']=2.9;c['measurements'][1]['value']=.56
  old=copy.deepcopy(c);result=derive_centres(c)
  self.assertEqual(c,old)
  self.assertAlmostEqual(result['pads'][0]['x'],-1.17)
  self.assertAlmostEqual(result['pads'][1]['x'],1.17)
  self.assertEqual(result['pads'][0]['width'],.56)
  self.assertEqual(len(result['calculations']),1)
  self.assertEqual(validate_pads(result,2)['warnings'],[])
 def test_no_symmetry_no_silent_scaling(self):
  c=PadTests().card();c['measurements'][0]['value']=2.9
  with self.assertRaises(AIError):validate_pads(derive_centres(c),2)
 def test_retry_gets_original_pdf_and_failure(self):
  c=PadTests().card();bad=copy.deepcopy(c);bad['pads'][0]['width']=0
  with patch('footprint_pads.generate',side_effect=[bad,c]) as generate:
   result=create_pads(b'original pdf',[(1,'source'),(2,'drawing')],'TEST')
  self.assertEqual(result['pads'],c['pads'])
  self.assertEqual(generate.call_count,2)
  self.assertIn('failed validation',generate.call_args.args[0])
  self.assertEqual(generate.call_args.args[2],b'original pdf')
 def test_retry_invalid_still_fails(self):
  c=PadTests().card();c['pads'][0]['width']=0
  with patch('footprint_pads.generate',return_value=c) as generate:
   with self.assertRaises(AIError):create_pads(b'pdf',[(1,'source')],'TEST')
  self.assertEqual(generate.call_count,2)
if __name__=='__main__':unittest.main()


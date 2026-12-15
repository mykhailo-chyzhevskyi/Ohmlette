import copy
import unittest
from unittest.mock import patch
from gemini import validate, extract, AIError

class GeminiTests(unittest.TestCase):
    def fixture(self):
        return {'type':'diode','summary':'Стабілітрон','limitations':[], 'parameters':[{
            'name':'Напруга','min':'2.2','typ':'2.4','max':'2.6','unit':'V',
            'conditions':'I = 5 mA','kind':'operating','page':1,'quote':'Voltage 2.2 2.4 2.6 V'}]}

    def test_exact_source_and_ranges_preserved(self):
        result=validate(self.fixture(),[(1,'Voltage 2.2 2.4 2.6 V')])
        self.assertEqual('2.4',result['parameters'][0]['typ'])
        self.assertEqual('unverified',result['parameters'][0]['status'])

    def test_invented_quote_rejected(self):
        self.assertEqual([],validate(self.fixture(),[(1,'Another source text')])['parameters'])

    def test_wrong_page_rejected(self):
        self.assertEqual([],validate(self.fixture(),[(2,'Voltage 2.2 2.4 2.6 V')])['parameters'])

    def test_wrong_shape_rejected(self):
        result=self.fixture();result['parameters'][0]['min']=2.2
        with self.assertRaises(AIError):validate(result,[(1,'Voltage 2.2 2.4 2.6 V')])

    def test_missing_key(self):
        with patch('gemini.settings',return_value={}):
            with self.assertRaisesRegex(AIError,'GEMINI_API_KEY'):extract([(1,'text')],'BZX84')

    def test_absolute_limit_distinct(self):
        result=self.fixture();result['parameters'][0]['kind']='absolute_maximum'
        self.assertEqual('absolute_maximum',validate(result,[(1,'Voltage 2.2 2.4 2.6 V')])['parameters'][0]['kind'])

    def test_real_quote_with_invented_number(self):
        r=self.fixture();r['parameters'][0]['max']='999'
        self.assertEqual([],validate(r,[(1,'Voltage 2.2 2.4 2.6 V')])['parameters'])

    def test_reversed_min_max(self):
        r=self.fixture();r['parameters'][0]['min']='2.6';r['parameters'][0]['max']='2.2'
        self.assertEqual([],validate(r,[(1,'Voltage 2.2 2.4 2.6 V')])['parameters'])

    def test_unicode_minus(self):
        r=self.fixture();p=r['parameters'][0]
        p.update(min='-65',typ='не знайдено',max='+150',quote='Temperature −65 to +150')
        self.assertEqual(1,len(validate(r,[(1,'Temperature −65 to +150')])['parameters']))

if __name__=='__main__':unittest.main()

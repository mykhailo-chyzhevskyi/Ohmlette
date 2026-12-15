import unittest
from parameter_units import compatible_unit
class ParameterUnitTests(unittest.TestCase):
    def test_resistance_is_not_power(self):
        for bad in ('mW','W','A','V'):
            self.assertFalse(compatible_unit({'name':'Опір RDS(on)','unit':bad}))
        for good in ('mΩ','Ω','kohm','Ohms','µΩ'):
            self.assertTrue(compatible_unit({'name':'Опір RDS(on)','unit':good}))
    def test_component_dimensions(self):
        for name,unit in [('Ємність','uF'),('Індуктивність','mH'),('Напруга стік-витік','V'),('Заряд затвора','nC')]:
            self.assertTrue(compatible_unit({'name':name,'unit':unit}))
            self.assertFalse(compatible_unit({'name':name,'unit':'W'}))

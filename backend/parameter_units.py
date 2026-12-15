"""Reject dimension mismatches; never guess or convert a source unit."""
import re

def compatible_unit(item):
    name=(item.get('templateField','')+' '+item.get('name','')).casefold()
    unit=re.sub(r'\s+','',item.get('unit','')).casefold().replace('μ','u').replace('µ','u').replace('ω','ohm').replace('Ω','ohm')
    expected=None
    if any(x in name for x in ('опір','rds','resistance')): expected=r'(?:[munpkmg]?ohms?)'
    elif any(x in name for x in ('ємність','capacitance')): expected=r'[fpnumk]?f'
    elif any(x in name for x in ('заряд затвора','gate charge')): expected=r'[fpnumk]?c'
    elif 'індуктивність' in name: expected=r'[fpnumk]?h'
    elif 'потужність' in name: expected=r'[numkmg]?w'
    elif any(x in name for x in ('напруга','voltage')): expected=r'[numkmg]?v'
    elif any(x in name for x in ('струм','current')): expected=r'[fpnumk]?a'
    elif 'частота' in name: expected=r'[numkmg]?hz'
    return expected is None or re.fullmatch(expected,unit) is not None

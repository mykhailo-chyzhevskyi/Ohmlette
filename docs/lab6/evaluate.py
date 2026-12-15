"""Reproducible live AI evaluation; no secrets or private PDFs are committed."""
import sys, json, time, hashlib, subprocess
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/'backend'))
from pypdf import PdfReader
import gemini
from classifier import Classifier

def main():
    source=ROOT/'backend'/'sample.pdf'
    data=source.read_bytes()
    pages=[(i+1,p.extract_text() or '') for i,p in enumerate(PdfReader(source).pages)]
    parts=['BZX84C2V4LT1G','BZX84C2V7LT1G','BZX84C3V0LT1G','BZX84C3V3LT1G','BZX84C3V6LT1G','BZX84C3V9LT1G','BZX84C75LT1G','BZX84C2V4LT1','NO-SUCH-PART-999','']
    old_file=Path(__file__).parent/'evaluation.json'
    old=json.loads(old_file.read_text(encoding='utf-8'))['cases'] if '--resume' in sys.argv and old_file.exists() else []
    rows=[]; blocked=False
    for i,part in enumerate(parts):
        row={'id':f'A{i+1:02}','type':'typical' if i<6 else 'boundary' if i<8 else 'invalid','part':part,'baseline':Classifier().predict(pages[0][1]),'baselineParameters':0,'runs':[]}
        previous=next((x for x in old if x['id']==row['id'] and x['part']==part),None)
        if previous and all(x['status'] in ('success','no-result') for x in previous['runs']):
            rows.append(previous);continue
        for repeat in range(2):
            if not part or not any(part in text for _,text in pages):
                row['runs'].append({'status':'no-result','reason':'Exact article not present; model not called'});continue
            if blocked:
                row['runs'].append({'status':'blocked','reason':'Provider unavailable in preceding live call'});continue
            start=time.monotonic()
            try:
                result=gemini.extract(pages,part,data)
                row['runs'].append({'status':'success' if result['parameters'] else 'no-result','seconds':round(time.monotonic()-start,3),'result':result})
            except Exception as error:
                row['runs'].append({'status':'provider-error','seconds':round(time.monotonic()-start,3),'errorType':type(error).__name__,'reason':str(error) if isinstance(error,gemini.AIError) else 'Local evaluation error'})
                blocked=True
        rows.append(row)
        (Path(__file__).parent/'evaluation.json').write_text(json.dumps({'baselineCommit':subprocess.check_output(['git','-c',f'safe.directory={ROOT.as_posix()}','rev-parse','HEAD'],cwd=ROOT,text=True).strip(),'model':gemini.model_name(),'temperature':0,'pdfSha256':hashlib.sha256(data).hexdigest(),'criterion':'Valid source-backed numeric parameters; exact min/typ/max and conditions need manual verification. Invalid inputs excluded from accuracy.','historicalNote':'Original lab4 log contains two articles and repetitions, not five distinct preserved inputs. First five current inputs are a reconstructed regression set, not a historical live replay.','cases':rows},ensure_ascii=False,indent=2),encoding='utf-8')
        print(row['id'],[x['status'] for x in row['runs']],flush=True)
    completed=json.loads(old_file.read_text(encoding='utf-8'))
    completed['cases']=rows
    old_file.write_text(json.dumps(completed,ensure_ascii=False,indent=2),encoding='utf-8')

if __name__=='__main__':main()

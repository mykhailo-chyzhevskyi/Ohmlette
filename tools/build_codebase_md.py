"""Deterministic local snapshot; excludes credentials, build outputs and PDF data."""
from pathlib import Path
import sys
root=Path(__file__).resolve().parents[1]
dest=Path(sys.argv[1]) if len(sys.argv)>1 else root/'docs/lab5/codebase.md'
files=sorted([*root.glob('app/src/**/*.kt'),root/'build.gradle.kts',root/'app/build.gradle.kts',*root.glob('app/src/*/AndroidManifest.xml')],key=lambda p:p.relative_to(root).as_posix())
parts=['# Ohmlette — фактичний Android-код','', 'Згенеровано локально. Без local.properties, кешів, PDF та секретів. Це знімок коду, не план.', '']
for p in files:
    parts += ['### '+p.relative_to(root).as_posix(),'','```'+('xml' if p.suffix=='.xml' else 'kotlin'),p.read_text(encoding='utf-8').rstrip(),'```','']
dest.parent.mkdir(parents=True,exist_ok=True)
dest.write_text('\n'.join(parts),encoding='utf-8')
print(f'{len(files)} files')

"""Use the canonical renderer with an already-exported native Word PDF on Windows.

The runtime does not bundle Windows LibreOffice. ExportAsFixedFormat is used
instead of installing an additional office suite; rasterization stays canonical.
"""
import importlib.util
from pathlib import Path
import sys

renderer, docx, pdf, output = map(Path, sys.argv[1:])
spec = importlib.util.spec_from_file_location('canonical_renderer', renderer)
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
module.convert_to_pdf = lambda *args, **kwargs: (str(pdf.resolve()), 'Native Word ExportAsFixedFormat')
sys.argv = [str(renderer), str(docx), '--output_dir', str(output), '--dpi', '120']
module.main()

"""Text plus layout-aware rows, preserving physical PDF page numbers."""
import re

def page_text(page):
    plain = page.extract_text() or ''
    try:
        layout = page.extract_text(extraction_mode='layout') or ''
    except (TypeError, ValueError):
        return plain
    rows = '\n'.join(re.sub(r'[ \t]+', ' ', line).strip() for line in layout.splitlines() if line.strip())
    return plain + '\n[LAYOUT TEXT FROM SAME PAGE]\n' + rows if rows else plain

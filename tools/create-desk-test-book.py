"""Self-authored EPUB fixture: no user books or reading positions are modified."""
from pathlib import Path
from zipfile import ZipFile, ZIP_STORED, ZIP_DEFLATED
from html import escape

out = Path(__file__).parent / 'reading-desk-test.epub'
title = '閱讀桌面功能測試（可刪除）'
chapters = 6
with ZipFile(out, 'w', ZIP_DEFLATED) as z:
    z.writestr('mimetype', 'application/epub+zip', compress_type=ZIP_STORED)
    z.writestr('META-INF/container.xml', '<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
    items = ''.join(f'<item id="c{i}" href="c{i}.xhtml" media-type="application/xhtml+xml"/>' for i in range(1, chapters + 1))
    refs = ''.join(f'<itemref idref="c{i}"/>' for i in range(1, chapters + 1))
    z.writestr('OEBPS/content.opf', f'''<?xml version="1.0" encoding="utf-8"?><package xmlns="http://www.idpf.org/2007/opf" unique-identifier="id" version="2.0"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">urn:uuid:reading-desk-test-20261203</dc:identifier><dc:title>{title}</dc:title><dc:creator>閱讀桌面測試</dc:creator><dc:language>zh-TW</dc:language></metadata><manifest><item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>{items}</manifest><spine toc="ncx">{refs}</spine></package>''')
    points = ''.join(f'<navPoint id="c{i}" playOrder="{i}"><navLabel><text>第 {i} 章</text></navLabel><content src="c{i}.xhtml"/></navPoint>' for i in range(1, chapters + 1))
    z.writestr('OEBPS/toc.ncx', f'<?xml version="1.0" encoding="utf-8"?><ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><head><meta name="dtb:uid" content="urn:uuid:reading-desk-test-20261203"/></head><docTitle><text>{title}</text></docTitle><navMap>{points}</navMap></ncx>')
    for i in range(1, chapters + 1):
        paragraphs = ''.join(f'<p>第 {i} 章，第 {j} 段。這是自製的閱讀功能測試文字，用來檢查書名、閱讀進度與點擊續讀。清晨的山間十分安靜，窗邊留著一本書。翻過一頁，再停下來想一想，閱讀的時間慢慢累積。</p>' for j in range(1, 31))
        # Moon's default import filter skips files smaller than 20 KiB.
        z.writestr(f'OEBPS/c{i}.xhtml', f'<?xml version="1.0" encoding="utf-8"?><html xmlns="http://www.w3.org/1999/xhtml"><head><title>第 {i} 章</title></head><body><h1>{escape(title)}：第 {i} 章</h1>{paragraphs}</body></html>', compress_type=ZIP_STORED)
print(out)

"""Builds the PDFs in ../ from the HTML files. Requires: pip install playwright, Chrome or Chromium."""
import pathlib
from playwright.sync_api import sync_playwright
D=pathlib.Path(__file__).resolve().parent; VERSION='1.0.0'
DOCS=[('1-installation','1 Installation and Test','Import the package, configure it and connect your interfaces'),
('2-mail-setup','2 Mail Setup','Microsoft 365, other SMTP servers and mail servers in your own network'),
('3-operations','3 Operations','Parameters, regular tasks, troubleshooting and logging')]
with sync_playwright() as p:
    b=p.chromium.launch(channel='chrome'); pg=b.new_page()
    for f,t,s in DOCS:
        h=f'<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>Valcoba Integration Kit: {t[2:]}</title><link rel="stylesheet" href="style.css"></head><body><header><img src="logo.png" alt="Valcoba"><h1>{t[2:]}</h1><p>{s}</p></header>'+(D/(f+'.html')).read_text('utf-8')+'</body></html>'
        tmp=D/'_tmp.html'; tmp.write_text(h,'utf-8'); pg.goto(tmp.as_uri()); pg.wait_for_timeout(300)
        pg.pdf(path=str(D.parent/(t+'.pdf')),format='A4',print_background=True,tagged=True,outline=True,display_header_footer=True,header_template='<span></span>',
          footer_template=f'<div style="font:8pt Arial;color:#5F6675;width:100%;padding:0 18mm;display:flex;justify-content:space-between"><span>Valcoba Integration Kit {VERSION} | {t[2:]}</span><span><span class="pageNumber"></span> / <span class="totalPages"></span></span></div>',
          margin=dict(top='16mm',bottom='18mm',left='18mm',right='18mm'))
        tmp.unlink()

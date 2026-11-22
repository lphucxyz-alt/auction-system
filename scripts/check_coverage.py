#!/usr/bin/env python3
"""Check coverage across modules in Online Auction System."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
modules = ['common', 'server', 'client']

total_covered = 0
total_missed = 0
found = False

for mod in modules:
    report = root / mod / 'target/site/jacoco/jacoco.xml'
    if report.is_file():
        found = True
        tree = ET.parse(report)
        r = tree.getroot()
        counter = next((c for c in r.findall('counter') if c.get('type') == 'LINE'), None)
        if counter is not None:
            c, m = int(counter.get('covered')), int(counter.get('missed'))
            ratio = c / (c + m) if (c + m) > 0 else 0
            print(f'{mod}: {c}/{c + m} lines ({ratio:.1%})')
            total_covered += c
            total_missed += m

if not found:
    raise SystemExit('Missing JaCoCo reports; run mvn clean verify at repository root')

if total_covered + total_missed > 0:
    ratio = total_covered / (total_covered + total_missed)
    print(f'TOTAL: {total_covered}/{total_covered + total_missed} lines ({ratio:.1%}); target >= 60%')

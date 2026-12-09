#!/usr/bin/env python3
"""Check aggregate JaCoCo coverage across common, server, and client modules."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
report = root / 'integration-tests/target/site/jacoco-aggregate/jacoco.xml'
if not report.is_file():
    raise SystemExit('Missing aggregate report; run mvn clean verify at repository root')

covered = 0
missed = 0
for group in ET.parse(report).getroot().findall('group'):
    counter = next((c for c in group.findall('counter') if c.get('type') == 'LINE'), None)
    if counter is None:
        continue
    hit, miss = int(counter.get('covered')), int(counter.get('missed'))
    total = hit + miss
    ratio = hit / total if total > 0 else 0.0
    print(f'{group.get("name")}: {hit}/{total} lines ({ratio:.1%})')
    covered += hit
    missed += miss

if covered + missed == 0:
    raise SystemExit('Empty coverage report')

total_ratio = covered / (covered + missed)
print(f'TOTAL: {covered}/{covered + missed} lines ({total_ratio:.1%}); required >= 60%')
if total_ratio < 0.60:
    raise SystemExit(1)

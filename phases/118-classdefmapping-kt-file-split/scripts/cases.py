#!/usr/bin/env python3
"""Print one '<classname>#<name> PASS|FAIL|SKIP' line per JUnit <testcase> under <module-dir>/build/test-results/test.

usage: cases.py <module-dir>
"""
import glob
import sys
import xml.etree.ElementTree as ET

for f in sorted(glob.glob(sys.argv[1] + '/build/test-results/test/*.xml')):
    for tc in ET.parse(f).getroot().iter('testcase'):
        if tc.find('failure') is not None or tc.find('error') is not None:
            status = 'FAIL'
        elif tc.find('skipped') is not None:
            status = 'SKIP'
        else:
            status = 'PASS'
        print(f"{tc.get('classname')}#{tc.get('name')} {status}")

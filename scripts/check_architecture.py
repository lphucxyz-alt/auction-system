#!/usr/bin/env python3
"""Verify module dependency boundaries and packaged JAR hygiene for com.auction."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
NS = {'m': 'http://maven.apache.org/POM/4.0.0'}


def module_dependencies(module_name: str):
    pom = ET.parse(ROOT / module_name / 'pom.xml').getroot()
    deps = []
    for dep in pom.findall('m:dependencies/m:dependency', NS):
        deps.append((
            dep.findtext('m:groupId', default='', namespaces=NS),
            dep.findtext('m:artifactId', default='', namespaces=NS),
            dep.findtext('m:scope', default='compile', namespaces=NS),
        ))
    return deps


def check_imports(source_dir: Path, forbidden_prefixes: tuple[str, ...]):
    for java_file in source_dir.rglob('*.java'):
        imports = re.findall(
            r'^import\s+(?:static\s+)?([\w.]+)',
            java_file.read_text(encoding='utf-8'),
            re.M,
        )
        for imp in imports:
            if any(imp.startswith(prefix) for prefix in forbidden_prefixes):
                raise AssertionError(f'{java_file}: forbidden import {imp}')


# 1. common must not depend on server, client, or JavaFX
for gid, aid, _ in module_dependencies('common'):
    assert not (gid == 'com.auction' and aid in {'server', 'client'}), f'common depends on {aid}'
check_imports(ROOT / 'common/src', ('com.auction.server.', 'com.auction.client.', 'javafx.'))
print('PASS: common has no dependency on server, client, or JavaFX')

# 2. server must not depend on client or JavaFX
for gid, aid, _ in module_dependencies('server'):
    assert not (gid == 'com.auction' and aid == 'client'), 'server depends on client'
check_imports(ROOT / 'server/src', ('com.auction.client.', 'javafx.'))
print('PASS: server has no dependency on client or JavaFX')

# 3. client main code must not depend on server (non-test)
for gid, aid, scope in module_dependencies('client'):
    if gid == 'com.auction' and aid == 'server':
        assert scope == 'test', f'client depends on server in scope={scope}'
check_imports(ROOT / 'client/src/main', ('com.auction.server.',))
print('PASS: client main code does not depend on or import server')

# 4. shaded server fat JAR must exist, include ServerMain/common/gson, and exclude client/JavaFX
server_jar = ROOT / 'server/target/server-1.0-SNAPSHOT-all.jar'
assert server_jar.is_file(), f'Missing shaded server JAR: {server_jar}'
with zipfile.ZipFile(server_jar) as archive:
    names = archive.namelist()
    assert 'com/auction/server/ServerMain.class' in names, 'ServerMain.class missing from fat JAR'
    assert any(n.startswith('com/auction/common/') for n in names), 'common classes missing from fat JAR'
    assert any(n.startswith('com/google/gson/') for n in names), 'gson classes missing from fat JAR'
    assert not any(n.startswith(('javafx/', 'com/auction/client/')) for n in names), (
        'client or JavaFX classes leaked into server fat JAR'
    )
print('PASS: server fat JAR contains ServerMain/common/gson and no client/JavaFX classes')

# 5. packaged client JAR must exist and exclude all server classes
client_jar = ROOT / 'client/target/client-1.0-SNAPSHOT.jar'
assert client_jar.is_file(), f'Missing packaged client JAR: {client_jar}'
with zipfile.ZipFile(client_jar) as archive:
    names = archive.namelist()
    assert 'com/auction/client/App.class' in names, 'App.class missing from client JAR'
    assert not any(n.startswith('com/auction/server/') for n in names), (
        'server classes leaked into client JAR'
    )
print('PASS: client JAR contains App.class and no server classes')

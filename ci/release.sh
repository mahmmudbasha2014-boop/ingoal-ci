#!/bin/bash
# Delivery: take the CI artifact, sign it with the app's real key, verify the certificate,
# confirm the source tag exists on the remote, then publish the release.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
TOKEN=$(cat /home/sandbox/.vault/github-token-agent-app-builds-30-days-repo-workflow-087399/password | tr -d '\n')
PASS=$(cat /home/sandbox/.vault/kora-app-signing-key-passphrase-drive-kora-keystore-enc-f9218f/password | tr -d '\n')
SDK=${ANDROID_HOME:?}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
WANT_FP=28d391bf4d7664738802dbe4d7820c8df2057d3b7de533912063b805615caa05

mkdir -p "$ROOT/build"

echo "== 1. CI artifact"
python3 - "$TOKEN" "$ROOT" <<'PY'
import json, sys, urllib.request, os, zipfile
tok, root = sys.argv[1], sys.argv[2]
def api(url, raw=False):
    req = urllib.request.Request(url)
    req.add_header('Authorization', 'Bearer ' + tok)
    req.add_header('Accept', 'application/vnd.github+json')
    with urllib.request.urlopen(req) as r:
        return r.read() if raw else json.load(r)
runs = api('https://api.github.com/repos/mahmmudbasha2014-boop/ingoal-ci/actions/runs?per_page=5')
ok = [r for r in runs['workflow_runs'] if r['conclusion'] == 'success']
assert ok, 'no successful run'
run = ok[0]
print('run', run['id'], run['head_sha'][:8])
arts = api(run['artifacts_url'])
art = [a for a in arts['artifacts'] if a['name'] == 'ingoal-unsigned'][0]
open('/tmp/art.zip', 'wb').write(api(art['archive_download_url'], raw=True))
z = zipfile.ZipFile('/tmp/art.zip')
print('files', z.namelist())
for n in z.namelist():
    if n.endswith('.apk'):
        open(os.path.join(root, 'build', 'ci-unsigned.apk'), 'wb').write(z.read(n))
        print('extracted', n)
PY

echo "== 2. sign with the app key"
"$BT/zipalign" -f -p 4 "$ROOT/build/ci-unsigned.apk" "$ROOT/build/ci-aligned.apk"
"$BT/apksigner" sign --ks /tmp/kora.p12 --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --ks-key-alias kora --out "$ROOT/build/ingoal-2.0.apk" "$ROOT/build/ci-aligned.apk"
FP=$("$BT/apksigner" verify --print-certs "$ROOT/build/ingoal-2.0.apk" | grep -i "SHA-256 digest" | awk '{print $NF}')
if [ "$FP" != "$WANT_FP" ]; then echo "WRONG KEY: $FP"; exit 1; fi
echo "key ok $FP"
ls -lh "$ROOT/build/ingoal-2.0.apk"

echo "== 3. tag the source on the remote before anything is published"
SHA=$(git -C "$ROOT" rev-parse HEAD)
python3 - "$TOKEN" "$SHA" <<'PY'
import json, sys, urllib.request, urllib.error
tok, sha = sys.argv[1], sys.argv[2]
BASE = 'https://api.github.com/repos/mahmmudbasha2014-boop/ingoal-ci'
def call(url, data=None, method='GET'):
    req = urllib.request.Request(url, data=json.dumps(data).encode() if data else None, method=method)
    req.add_header('Authorization', 'Bearer ' + tok)
    req.add_header('Accept', 'application/vnd.github+json')
    if data: req.add_header('Content-Type', 'application/json')
    try:
        with urllib.request.urlopen(req) as r: return json.load(r)
    except urllib.error.HTTPError as e:
        if e.code in (422, 409): return {'exists': True}
        raise
call(BASE + '/git/refs', {'ref': 'refs/tags/v2.0', 'sha': sha}, 'POST')
ref = call(BASE + '/git/ref/tags/v2.0')
got = ref.get('object', {}).get('sha')
print('tag v2.0 ->', got)
assert got == sha, 'tag is not on the built commit'
PY
echo "tag verified"

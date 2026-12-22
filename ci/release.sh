#!/bin/bash
# Delivery: take the CI artifact for one commit, sign it with the app's real key, verify the
# certificate and the version inside the APK, tag the source on the remote, then publish.
#
#   VN=2.1.8 VC=40 TAG=v2.1.8 NOTES=/tmp/notes.md ./ci/release.sh
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
VN=${VN:?set VN}
VC=${VC:?set VC}
TAG=${TAG:-v$VN}
NOTES=${NOTES:-}
TOKEN=$(cat /home/sandbox/.vault/github-token-agent-app-builds-30-days-repo-workflow-087399/password | tr -d '\n')
PASS=$(cat /home/sandbox/.vault/kora-app-signing-key-passphrase-drive-kora-keystore-enc-f9218f/password | tr -d '\n')
SDK=${ANDROID_HOME:?}
BT=$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)
WANT_FP=28d391bf4d7664738802dbe4d7820c8df2057d3b7de533912063b805615caa05
SHA=$(git -C "$ROOT" rev-parse HEAD)
APK=$ROOT/build/ingoal-$VN.apk

mkdir -p "$ROOT/build"

echo "== 1. CI artifact for $SHA"
python3 - "$TOKEN" "$ROOT" "$SHA" <<'PY'
import json, sys, urllib.request, os, zipfile
tok, root, sha = sys.argv[1], sys.argv[2], sys.argv[3]
def api(url, raw=False):
    req = urllib.request.Request(url)
    req.add_header('Authorization', 'Bearer ' + tok)
    req.add_header('Accept', 'application/vnd.github+json')
    with urllib.request.urlopen(req) as r:
        return r.read() if raw else json.load(r)
runs = api('https://api.github.com/repos/mahmmudbasha2014-boop/ingoal-ci/actions/runs?per_page=20')
mine = [r for r in runs['workflow_runs'] if r['head_sha'] == sha]
assert mine, 'no run for this commit'
run = mine[0]
assert run['status'] == 'completed', 'run still ' + run['status']
assert run['conclusion'] == 'success', 'run concluded ' + str(run['conclusion'])
print('run', run['id'], run['head_sha'][:8], run['conclusion'])
arts = api(run['artifacts_url'])
art = [a for a in arts['artifacts'] if a['name'] == 'ingoal-unsigned'][0]
open('/tmp/art-url.txt', 'w').write(art['archive_download_url'])
print(art['archive_download_url'])
PY
# the archive redirects to blob storage, which rejects the API token: fetch it with curl -L
curl -sL -H "Authorization: token $TOKEN" "$(cat /tmp/art-url.txt)" -o /tmp/art.zip
python3 - "$ROOT" <<'PY'
import sys, os, zipfile
root = sys.argv[1]
z = zipfile.ZipFile('/tmp/art.zip')
for n in z.namelist():
    if n.endswith('.apk'):
        open(os.path.join(root, 'build', 'ci-unsigned.apk'), 'wb').write(z.read(n))
        print('extracted', n)
PY

echo "== 2. sign with the app key"
"$BT/zipalign" -f -p 4 "$ROOT/build/ci-unsigned.apk" "$ROOT/build/ci-aligned.apk"
"$BT/apksigner" sign --ks /tmp/kora.p12 --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --ks-key-alias kora --out "$APK" "$ROOT/build/ci-aligned.apk"
FP=$("$BT/apksigner" verify --print-certs "$APK" | grep -i "SHA-256 digest" | awk '{print $NF}' | tr -d ':')
if [ "$FP" != "$WANT_FP" ]; then echo "WRONG KEY: $FP"; exit 1; fi
echo "key ok $FP"
"$BT/aapt2" dump badging "$APK" > /tmp/badging.txt 2>/dev/null || true
BADGING=$(head -1 /tmp/badging.txt)
echo "$BADGING"
echo "$BADGING" | grep -q "versionCode='$VC'" || { echo "WRONG versionCode"; exit 1; }
echo "$BADGING" | grep -q "versionName='$VN'" || { echo "WRONG versionName"; exit 1; }
md5sum "$APK"

echo "== 3. tag the source on the remote before anything is published"
python3 - "$TOKEN" "$SHA" "$TAG" <<'PY'
import json, sys, urllib.request, urllib.error
tok, sha, tag = sys.argv[1], sys.argv[2], sys.argv[3]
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
call(BASE + '/git/refs', {'ref': 'refs/tags/' + tag, 'sha': sha}, 'POST')
ref = call(BASE + '/git/ref/tags/' + tag)
got = ref.get('object', {}).get('sha')
print('tag', tag, '->', got)
assert got == sha, 'tag is not on the built commit'
PY

echo "== 4. publish the release"
python3 - "$VN" "$TAG" "$SHA" "$NOTES" > /tmp/rel.json <<'PYJSON'
import json, sys
vn, tag, sha, notes = sys.argv[1:5]
body = open(notes, encoding='utf-8').read() if notes else 'IN GOAL ' + vn
print(json.dumps({'tag_name': tag, 'name': 'IN GOAL ' + vn, 'body': body,
                  'target_commitish': sha, 'prerelease': False}, ensure_ascii=False))
PYJSON
curl -s -X POST -H "Authorization: token $TOKEN" -H "Accept: application/vnd.github+json" \
  -H "Content-Type: application/json" --data-binary @/tmp/rel.json \
  "https://api.github.com/repos/mahmmudbasha2014-boop/ingoal-ci/releases" -o /tmp/rel-out.json
REL=$(python3 -c "import json;d=json.load(open('/tmp/rel-out.json'));print(d.get('upload_url','').split('{')[0]);print(d.get('html_url',d.get('message','')),file=__import__('sys').stderr)")
curl -s -X POST -H "Authorization: token $TOKEN" -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary @"$APK" "$REL?name=ingoal-$VN.apk" -o /tmp/asset-out.json
python3 -c "import json;d=json.load(open('/tmp/asset-out.json'));print('asset', d.get('browser_download_url', d.get('message')))"

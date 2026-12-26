#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
net=dubai-qa-$$
image=public.ecr.aws/supabase/edge-runtime:v1.79.5
cleanup() {
  docker rm -f "$net-main" "$net-fake" >/dev/null 2>&1 || true
  docker network rm "$net" >/dev/null 2>&1 || true
  rm -rf "$tmp"
}
trap cleanup EXIT
mkdir "$tmp/main" "$tmp/fake"
deno bundle --platform deno index.ts -o "$tmp/main/index.js"
cp fake.ts "$tmp/fake/index.ts"
docker network create --internal "$net" >/dev/null
for name in fake main; do
  docker run -d --name "$net-$name" --network "$net" --network-alias "$name" \
    -e FIREBASE_PROJECT_ID=demo-smashnow --memory 384m -v "$tmp/$name:/srv:ro" "$image" start --main-service /srv >/dev/null
done
ip=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$net-main")
test -n "$ip"
result=$(curl --noproxy '*' --connect-timeout 2 --retry 3 --retry-connrefused --retry-delay 1 -fsS --max-time 15 "http://$ip:9000/" || true)
if [[ "$result" != PASS ]]; then
  docker logs "$net-main" 2>&1 | cut -c1-180 | tail -15
  exit 1
fi
echo 'PASS Supabase Edge Runtime + fake countTokens/generateContent'

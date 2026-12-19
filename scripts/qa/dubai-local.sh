#!/usr/bin/env bash
# Public probe fixtures only. No Firebase/Supabase production client.
set -euo pipefail
cd "$(dirname "$0")/../.."
mode=${1:-fake}
case "$mode" in
  fake) permissions=(--allow-env=FIREBASE_PROJECT_ID) ;;
  live|backup)
    test -s supabase/.env.dubai-local || { echo "Thiếu supabase/.env.dubai-local" >&2; exit 2; }
    unset GEMINI_API_KEY AI_CHAT_GEMINI_API_KEY_2
    permissions=(--env-file=supabase/.env.dubai-local --allow-env=FIREBASE_PROJECT_ID,GEMINI_API_KEY,AI_CHAT_GEMINI_API_KEY_2 --allow-net=generativelanguage.googleapis.com:443)
    ;;
  *) echo 'Usage: dubai-local.sh [fake|live|backup]' >&2; exit 2 ;;
esac
exec deno run --no-prompt "${permissions[@]}" scripts/qa/dubai-local.ts "$mode"

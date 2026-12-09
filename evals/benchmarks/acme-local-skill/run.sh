#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 1 ]]; then
    printf 'Usage: bash %s OUTPUT.json\n' "$0" >&2
    exit 2
fi

output_path="$(realpath -m -- "$1")"
repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../../.." && pwd)"
auth_file="${CODEX_HOME:-$HOME/.codex}/auth.json"

if [[ ! -r "$auth_file" ]]; then
    printf 'Sign in with codex login or point CODEX_HOME to the existing sign-in directory.\n' >&2
    exit 1
fi

umask 077
export ACME_BENCHMARK_HOME
ACME_BENCHMARK_HOME="$(mktemp -d)"
trap 'rm -rf -- "$ACME_BENCHMARK_HOME"' EXIT
mkdir -- "$ACME_BENCHMARK_HOME/workspace" "$ACME_BENCHMARK_HOME/codex"
install -m 600 -- "$auth_file" "$ACME_BENCHMARK_HOME/codex/auth.json"

unset OPENAI_API_KEY CODEX_API_KEY CODEX_ACCESS_TOKEN
export PROMPTFOO_CONFIG_DIR="$ACME_BENCHMARK_HOME/promptfoo"
export PROMPTFOO_DISABLE_TELEMETRY=1
export PROMPTFOO_DISABLE_UPDATE=1

cd -- "$repo_root"
if [[ -n "${ACME_PROMPTFOO_BIN:-}" ]]; then
    promptfoo_cmd=("$ACME_PROMPTFOO_BIN")
else
    promptfoo_cmd=(npm exec --yes --package promptfoo@0.121.17 --package @openai/codex-sdk@0.130.0 -- promptfoo)
fi
"${promptfoo_cmd[@]}" eval -c evals/acme-local-skill.yaml --no-cache --no-table --repeat 2 --max-concurrency 3 --output "$output_path"

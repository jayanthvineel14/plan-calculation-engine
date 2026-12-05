#!/usr/bin/env bash
# Builds the C++ golden oracle and recomputes every row of the golden datasets with it.
#
# Usage: scripts/verify-golden.sh
# Environment:
#   ORACLE_BUILD_DIR  build directory (default: tools/oracle/build)
#   CXX               compiler used when CMake is not installed (default: c++)
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
oracle_dir="${repo_root}/tools/oracle"
build_dir="${ORACLE_BUILD_DIR:-${oracle_dir}/build}"
rates="${repo_root}/src/main/resources/rates/rate-tables.json"
quotes="${repo_root}/src/test/resources/golden/quotes.csv"
prorations="${repo_root}/src/test/resources/golden/prorations.csv"

build_oracle() {
  if command -v cmake >/dev/null 2>&1; then
    cmake -S "${oracle_dir}" -B "${build_dir}" -DCMAKE_BUILD_TYPE=Release >/dev/null
    cmake --build "${build_dir}" --parallel >/dev/null
  else
    mkdir -p "${build_dir}"
    "${CXX:-c++}" -std=c++17 -O2 -Wall -Wextra -Wpedantic \
      -o "${build_dir}/golden-oracle" "${oracle_dir}/src/main.cpp"
  fi
}

echo "Building the C++ oracle in ${build_dir}"
build_oracle
oracle="${build_dir}/golden-oracle"

echo "Checking the golden datasets"
"${oracle}" --rates "${rates}" --quotes "${quotes}" --prorations "${prorations}"

# Guard against an oracle that passes everything: change the expected annual premium of the first
# eligible row and require the oracle to report a mismatch (exit status 1).
tmp_dir="$(mktemp -d)"
trap 'rm -rf "${tmp_dir}"' EXIT
awk -F, -v OFS=, 'NR > 1 && !done && $10 == "true" { $17 = ($17 == "0.01" ? "0.02" : "0.01"); done = 1 } { print }' \
  "${quotes}" >"${tmp_dir}/quotes.csv"

status=0
"${oracle}" --rates "${rates}" --quotes "${tmp_dir}/quotes.csv" >/dev/null 2>&1 || status=$?
if [[ "${status}" -ne 1 ]]; then
  echo "error: expected the oracle to reject a tampered dataset with status 1, got ${status}" >&2
  exit 1
fi
echo "Tampered copy rejected as expected"

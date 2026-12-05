#!/usr/bin/env bash
# Container health probe: succeeds when the Spring Boot liveness endpoint reports UP.
# The JRE base image does not guarantee an HTTP client such as curl, so the request is sent
# with bash's built-in /dev/tcp support.
set -euo pipefail

port="${SERVER_PORT:-8080}"
exec 3<>"/dev/tcp/127.0.0.1/${port}"
printf 'GET /actuator/health/liveness HTTP/1.0\r\nHost: localhost\r\n\r\n' >&3
grep -q '"status":"UP"' <&3

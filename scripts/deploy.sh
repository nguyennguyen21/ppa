#!/usr/bin/env bash
set -euo pipefail

ENVIRONMENT="${1:-staging}"
ARTIFACT_DIR="${2:-release-artifacts}"

if [[ -z "${DEPLOY_HOST:-}" || -z "${DEPLOY_USER:-}" || -z "${DEPLOY_PATH:-}" ]]; then
  echo "DEPLOY_HOST, DEPLOY_USER and DEPLOY_PATH must be set"
  exit 1
fi

echo "Deploying ${ARTIFACT_DIR} to ${ENVIRONMENT} on ${DEPLOY_HOST}"

rsync -avz --delete "${ARTIFACT_DIR}/" "${DEPLOY_USER}@${DEPLOY_HOST}:${DEPLOY_PATH}/"

ssh "${DEPLOY_USER}@${DEPLOY_HOST}" "cd ${DEPLOY_PATH} && bash ./restart.sh"
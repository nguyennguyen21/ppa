#!/usr/bin/env bash
set -euo pipefail

if [[ -z "${DEPLOY_HOST:-}" || -z "${DEPLOY_USER:-}" || -z "${DEPLOY_PATH:-}" || -z "${PREVIOUS_ARTIFACT:-}" ]]; then
  echo "DEPLOY_HOST, DEPLOY_USER, DEPLOY_PATH and PREVIOUS_ARTIFACT must be set"
  exit 1
fi

echo "Rolling back ${DEPLOY_PATH} on ${DEPLOY_HOST} to ${PREVIOUS_ARTIFACT}"

rsync -avz --delete "${PREVIOUS_ARTIFACT}/" "${DEPLOY_USER}@${DEPLOY_HOST}:${DEPLOY_PATH}/"

ssh "${DEPLOY_USER}@${DEPLOY_HOST}" "cd ${DEPLOY_PATH} && bash ./restart.sh"
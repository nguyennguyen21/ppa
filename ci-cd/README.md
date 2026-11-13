# CI/CD

This directory documents the CI/CD setup for PPA.

## Workflows

- `.github/workflows/ci.yml`: build, test, and coverage report upload.
- `.github/workflows/codeql.yml`: static security analysis.
- `.github/workflows/gitleaks.yml`: secret scanning.
- `.github/workflows/docker.yml`: Docker image build and push to GHCR.
- `.github/workflows/cd.yml`: release artifact build, GitHub Release, and manual deployment.
- `.github/dependabot.yml`: weekly dependency and GitHub Actions updates.

## Required GitHub Secrets

- `GITHUB_TOKEN`: provided automatically by GitHub Actions.
- `DEPLOY_HOST`: target server host for CD deployment.
- `DEPLOY_USER`: SSH user for CD deployment.
- `DEPLOY_PATH`: deployment directory on the target server.
- `QODANA_TOKEN`: required by the Qodana workflow.

## Runtime Secrets

Do not commit database passwords or API keys in `application.yaml`. For CI/CD and deployment, provide them through GitHub Secrets or environment variables:

- `DB_USERNAME`
- `DB_PASSWORD`
- `SPRING_AI_OLLAMA_BASE_URL`

## Deployment

The CD workflow uses `scripts/deploy.sh` and `scripts/rollback.sh`. The target server must provide a `restart.sh` script in `DEPLOY_PATH`.

Manual approval for production is configured through GitHub Environment protection rules for the `production` environment.
# Data Card - PPA AI Code Detection

## Overview
- Domain: detecting AI-generated source code in programming assignments (C/C++).
- Labels: `human` (0), `ai` (1), `unknown` excluded from training.
- Feature schema: 78 features (see `Feature_Metadata.md`), base 34 + derived + lexical.
- Deduplication: by normalized code content hash + label (not by feature vector).
- Split strategy: group by `assignmentId` (no assignment appears in multiple splits).

## Sources
- Student submissions and AI-generated samples collected per assignment.
- Each record includes `codeId`, `assignmentId`, `actorId`, `actorType`, `language`, `label`, `contentHash`, `features`.

## Known limitations
- Current exported dataset has only 3 assignments; generalization claims are not supported until more assignments are added.
- Line-level labels are not available; line detection uses heuristic only.
- Feature extraction is regex-based; parser upgrade (Tree-sitter/libclang) is planned.
- Zero-variance features must be filtered before training.

## Reproducibility
- Dataset exports: `Data/train.json`, `Data/test.json`, `Data/data.json`, `Data/dataset_meta.json`, `Data/split_manifest.json`.
- Model metadata: `presentation/ml/model_metadata.json`.
- Feature order is fixed in `MlFeatureVectorBuilder.FEATURE_NAMES`.

RUN LOG EVIDENCE (application.log, 2026-11-28)
18:50:13 - Loaded classification model: ml\model_bundle.weka (version=20261128182520, features=54, threshold=0.5)
18:50:37 - Dataset: hash=03311bad39b3 train=205 (ai=85, human=120) test=34 (ai=17, human=17)
18:50:37 - Feature selection/calibration set: fit=205, validation=0
18:50:37 - Not enough samples for feature selection (fit=205, validation=0); using all 54 candidates.
18:50:37 - GroupCV skipped, fallback to standard CV: GroupCV skipped: no valid fold
18:50:38 - Group CV: CV accuracy=0.9268, F1=0.9268, AUC=0.9890
18:50:38 - Test metrics: accuracy=0.7941, precisionMacro=0.9706, recallMacro=0.9583, f1Macro=0.9631, AUC=0.9862, confusion [[TN=16,FP=0],[FN=1,TP=11]]
18:50:38 - Saved classification model: ml\model_bundle.weka (version=20261128185037, threshold=0.5)
18:50:43 - ML pipeline completed, train=205, test=34, upserted=239.

The logged run confirms the current experiment used and saved the root ml/model_bundle.weka artifact. A separate older artifact remains at presentation/ml/model_bundle.weka (version 20261115193948, dataset 176, train 141, test 35). application.yaml uses the relative path ml/model_bundle.weka. Keep the working directory/path explicit when launching the application so the older presentation/ml copy is not loaded accidentally.

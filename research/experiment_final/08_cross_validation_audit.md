CROSS-VALIDATION AUDIT
Stored metadata: CV accuracy=0.9268, F1=0.9268, AUC=0.9890.
Train contains two assignment groups: one has 85 AI and zero Human; the other has zero AI and 120 Human. Each group is class-pure.
The pipeline calls crossValidateGroupedBalanced(..., 5). Group-aware folds require both classes in each held-out fold. With only two class-pure groups, no valid fold can meet this condition. The method skips these folds and returns GroupCV skipped: no valid fold.
RunMlPipelineUseCase then explicitly falls back to crossValidate(..., 5), which is ordinary stratified/random sample-level 5-fold CV. That fallback trains a single 100-tree RandomForest with seed 42, not the final 300+150 RF probability ensemble.
Therefore 0.9268 is not GroupCV and must not be described as evidence of generalization to unseen assignments. More mixed-label assignment groups are needed before group-aware CV can be performed. Keep the 34-sample Test set untouched.

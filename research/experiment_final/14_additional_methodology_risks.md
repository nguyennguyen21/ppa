ADDITIONAL METHODOLOGY RISKS

1. Class-pure assignment groups
Train assignment groups are class-pure: one assignment contains 85 AI and the other contains 120 Human. Test assignment groups are also class-pure: one contains 17 Human and the other 17 AI. There is no assignmentId overlap, but only two assignments per class are represented across the whole dataset. This is not direct assignment leakage; it is a serious task/assignment confounding risk and limits claims about generalization to unseen problems.

2. Permutation importance uses the Test set
After the final model has been trained and evaluated, RunMlPipelineUseCase computes permutation importance using Xtest and ytest. The code does not feed those importance scores back into training or feature selection, but it does inspect Test labels for feature interpretation. Do not use those scores to modify the model or select features. For a stricter untouched-test protocol, compute feature importance on Train/validation or inside group-aware CV, then evaluate Test once.

3. Split proportion
The dataset metadata records requested test ratio 0.20 but actual test ratio 34/239 = 0.1423 because whole assignment groups are kept intact. Report the actual counts and ratio, not an assumed 20% test split.

4. Model path ambiguity
The production model is stored at the project-root path ml/model_bundle.weka. The obsolete presentation/ml artifacts (including model version 20261115193948) are archived under ml/archive/presentation-legacy-20261115. Since application.yaml uses a relative path, keep the application working directory explicit.

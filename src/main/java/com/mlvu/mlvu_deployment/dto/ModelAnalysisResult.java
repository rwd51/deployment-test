// dto/ModelAnalysisResult.java
package com.mlvu.mlvu_deployment.dto;

import lombok.Data;
import lombok.Builder;
import java.util.List;

@Data
@Builder
public class ModelAnalysisResult {
    private String modelType; // classification, regression, clustering
    private String framework; // sklearn, pytorch, tensorflow, xgboost, lightgbm
    private List<String> dependencies;
    private List<String> requiredModelFiles; // Files that the model expects to load
    private List<String> errors;
    private List<String> warnings;
}
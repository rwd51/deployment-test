// service/ModelAnalysisService.java
package com.mlvu.mlvu_deployment.service;

import com.mlvu.mlvu_deployment.dto.ModelAnalysisResult;
import com.mlvu.mlvu_deployment.exception.ModelAnalysisException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j
public class ModelAnalysisService {

    private static final Map<String, List<String>> FRAMEWORK_PATTERNS = Map.of(
            "sklearn", Arrays.asList("from sklearn", "import sklearn", "sklearn.", "joblib.load", "pickle.load"),
            "tensorflow", Arrays.asList("import tensorflow", "from tensorflow", "tf.", "keras", "load_model"),
            "pytorch", Arrays.asList("import torch", "from torch", "torch.", "torch.load"),
            "xgboost", Arrays.asList("import xgboost", "from xgboost", "xgb."),
            "lightgbm", Arrays.asList("import lightgbm", "from lightgbm", "lgb.")
    );

    public ModelAnalysisResult analyzeModelCode(String modelCode) {
        try {
            log.info("Analyzing model code of length: {}", modelCode.length());

            List<String> errors = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            
            // Validate basic structure
            if (!hasMLModelClass(modelCode)) {
                warnings.add("Model should contain a class named 'MLModel' for best compatibility");
            }
            
            if (!hasRequiredMethods(modelCode)) {
                warnings.add("Model should implement predict(), get_input_schema(), and get_output_schema() methods");
            }

            // Detect framework
            String framework = detectFramework(modelCode);
            log.info("Detected framework: {}", framework);
            
            // Detect model type
            String modelType = detectModelType(modelCode);
            log.info("Detected model type: {}", modelType);
            
            // Extract dependencies
            List<String> dependencies = extractDependencies(modelCode, framework);
            
            // Extract file references
            List<String> requiredFiles = extractFileReferences(modelCode);

            return ModelAnalysisResult.builder()
                    .modelType(modelType)
                    .framework(framework)
                    .dependencies(dependencies)
                    .requiredModelFiles(requiredFiles)
                    .errors(errors)
                    .warnings(warnings)
                    .build();

        } catch (Exception e) {
            log.error("Error analyzing model", e);
            throw new ModelAnalysisException("Failed to analyze model: " + e.getMessage(), e);
        }
    }

    private boolean hasMLModelClass(String code) {
        return code.contains("class MLModel");
    }

    private boolean hasRequiredMethods(String code) {
        return code.contains("def predict") && 
               code.contains("def get_input_schema") && 
               code.contains("def get_output_schema");
    }

    private String detectFramework(String code) {
        Map<String, Integer> frameworkScores = new HashMap<>();
        
        for (Map.Entry<String, List<String>> entry : FRAMEWORK_PATTERNS.entrySet()) {
            String framework = entry.getKey();
            List<String> patterns = entry.getValue();
            
            int score = 0;
            for (String pattern : patterns) {
                if (code.contains(pattern)) {
                    score++;
                }
            }
            frameworkScores.put(framework, score);
        }
        
        // Return framework with highest score
        return frameworkScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .filter(framework -> frameworkScores.get(framework) > 0)
                .orElse("unknown");
    }

    private String detectModelType(String code) {
        if (code.contains("classification") || code.contains("classifier") || 
            code.contains("predict_proba") || code.contains("LogisticRegression") ||
            code.contains("RandomForestClassifier") || code.contains("SVC")) {
            return "classification";
        } else if (code.contains("regression") || code.contains("regressor") ||
                  code.contains("LinearRegression") || code.contains("RandomForestRegressor")) {
            return "regression";
        } else if (code.contains("clustering") || code.contains("KMeans") || code.contains("DBSCAN")) {
            return "clustering";
        }
        return "unknown";
    }

    private List<String> extractDependencies(String code, String framework) {
        Set<String> dependencies = new HashSet<>();
        
        // Always add common dependencies
        dependencies.add("pandas");
        dependencies.add("numpy");
        
        // Add framework-specific dependencies
        switch (framework) {
            case "sklearn":
                dependencies.add("scikit-learn");
                dependencies.add("joblib");
                break;
            case "tensorflow":
                dependencies.add("tensorflow");
                break;
            case "pytorch":
                dependencies.add("torch");
                dependencies.add("torchvision");
                break;
            case "xgboost":
                dependencies.add("xgboost");
                break;
            case "lightgbm":
                dependencies.add("lightgbm");
                break;
        }
        
        // Check for additional libraries
        if (code.contains("matplotlib") || code.contains("plt.")) {
            dependencies.add("matplotlib");
        }
        if (code.contains("seaborn") || code.contains("sns.")) {
            dependencies.add("seaborn");
        }
        if (code.contains("plotly")) {
            dependencies.add("plotly");
        }

        return new ArrayList<>(dependencies);
    }

    private List<String> extractFileReferences(String code) {
        List<String> files = new ArrayList<>();
        
        // Look for common file loading patterns
        Pattern filePattern = Pattern.compile("(?:load|open|read)\\s*\\(\\s*['\"]([^'\"]+)['\"]");
        Matcher matcher = filePattern.matcher(code);
        
        while (matcher.find()) {
            String fileName = matcher.group(1);
            files.add(fileName);
        }
        
        // Common model file patterns based on framework
        if (code.contains("joblib.load") || code.contains("pickle.load")) {
            files.add("model.pkl");
        }
        if (code.contains("torch.load")) {
            files.add("model.pt");
        }
        if (code.contains("load_model")) {
            files.add("model.h5");
        }
        
        return files;
    }
}
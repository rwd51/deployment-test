// exception/ModelAnalysisException.java  
package com.mlvu.mlvu_deployment.exception;

public class ModelAnalysisException extends RuntimeException {
    public ModelAnalysisException(String message) {
        super(message);
    }
    
    public ModelAnalysisException(String message, Throwable cause) {
        super(message, cause);
    }
}
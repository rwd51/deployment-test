// dto/DeploymentResponse.java
package com.mlvu.mlvu_deployment.dto;

import lombok.Data;
import lombok.Builder;

@Data
@Builder
public class DeploymentResponse {
    private Long deploymentId;
    private String repositoryUrl;
    private String streamlitUrl;
    private String status;
    private String message;
    private String modelType;
    private String framework;
}
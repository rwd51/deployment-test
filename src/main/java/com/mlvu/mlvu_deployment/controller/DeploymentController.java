// controller/DeploymentController.java
package com.mlvu.mlvu_deployment.controller;

import com.mlvu.mlvu_deployment.dto.DeploymentResponse;
import com.mlvu.mlvu_deployment.entity.DeploymentRecord;
import com.mlvu.mlvu_deployment.service.DeploymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/deployment")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:3000", maxAge = 3600)
@Slf4j
public class DeploymentController {

    private final DeploymentService deploymentService;

    @PostMapping("/deploy")
    public ResponseEntity<DeploymentResponse> deployModel(
            @RequestParam("modelName") String modelName,
            @RequestParam("userId") Long userId,
            @RequestParam("modelFile") MultipartFile modelCodeFile, // Python file (.py)
            @RequestParam(value = "modelBinaries", required = false) MultipartFile[] modelBinaryFiles, // .pkl, .pt, .h5 files
            @RequestParam(value = "dataFiles", required = false) MultipartFile[] dataFiles, // Sample data files
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "repositoryName", required = false) String repositoryName,
            @RequestParam(value = "requirements", required = false) MultipartFile requirementsFile) {
        
        try {
            log.info("Received deployment request for model: {} by user: {}", modelName, userId);
            
            // Validate required files
            if (modelCodeFile == null || modelCodeFile.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(DeploymentResponse.builder()
                                .status("FAILED")
                                .message("Model Python file is required")
                                .build());
            }

            DeploymentResponse response = deploymentService.deployModel(
                    modelName, 
                    userId, 
                    modelCodeFile, 
                    modelBinaryFiles, 
                    dataFiles, 
                    description, 
                    repositoryName, 
                    requirementsFile
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Deployment failed", e);
            return ResponseEntity.badRequest()
                    .body(DeploymentResponse.builder()
                            .status("FAILED")
                            .message("Deployment failed: " + e.getMessage())
                            .build());
        }
    }

    @GetMapping("/status/{deploymentId}")
    public ResponseEntity<DeploymentResponse> getDeploymentStatus(@PathVariable Long deploymentId) {
        try {
            DeploymentResponse response = deploymentService.getDeploymentStatus(deploymentId);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Failed to get deployment status", e);
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<DeploymentRecord>> getUserDeployments(@PathVariable Long userId) {
        try {
            List<DeploymentRecord> deployments = deploymentService.getUserDeployments(userId);
            return ResponseEntity.ok(deployments);
        } catch (Exception e) {
            log.error("Failed to get user deployments", e);
            return ResponseEntity.badRequest().build();
        }
    }

    @DeleteMapping("/{deploymentId}")
    public ResponseEntity<Void> deleteDeployment(@PathVariable Long deploymentId) {
        try {
            deploymentService.deleteDeployment(deploymentId);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Failed to delete deployment", e);
            return ResponseEntity.badRequest().build();
        }
    }

    @GetMapping("/user/{userId}/count")
    public ResponseEntity<Long> getUserDeploymentCount(@PathVariable Long userId) {
        try {
            long count = deploymentService.getUserDeploymentCount(userId);
            return ResponseEntity.ok(count);
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/quick-deploy")
    public ResponseEntity<DeploymentResponse> quickDeploy(
            @RequestParam("modelName") String modelName,
            @RequestParam("userId") Long userId,
            @RequestParam("modelFile") MultipartFile modelCodeFile,
            @RequestParam(value = "modelBinary", required = false) MultipartFile modelBinaryFile) {
        
        try {
            log.info("Quick deploy request for: {}", modelName);
            
            MultipartFile[] binaries = modelBinaryFile != null ? new MultipartFile[]{modelBinaryFile} : null;
            
            DeploymentResponse response = deploymentService.deployModel(
                    modelName, 
                    userId, 
                    modelCodeFile, 
                    binaries, 
                    null, 
                    "Quick deployment", 
                    null, 
                    null
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Quick deployment failed", e);
            return ResponseEntity.badRequest()
                    .body(DeploymentResponse.builder()
                            .status("FAILED")
                            .message("Quick deployment failed: " + e.getMessage())
                            .build());
        }
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Deployment Service is running!");
    }
}
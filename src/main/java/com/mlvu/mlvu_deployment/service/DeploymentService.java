// service/DeploymentService.java
package com.mlvu.mlvu_deployment.service;

import com.mlvu.mlvu_deployment.dto.DeploymentResponse;
import com.mlvu.mlvu_deployment.dto.ModelAnalysisResult;
import com.mlvu.mlvu_deployment.entity.DeploymentRecord;
import com.mlvu.mlvu_deployment.exception.DeploymentException;
import com.mlvu.mlvu_deployment.repository.DeploymentRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeploymentService {

    private final DeploymentRecordRepository deploymentRepository;
    private final ModelAnalysisService modelAnalysisService;
    private final GitHubService gitHubService;
    private final StreamlitGeneratorService streamlitGeneratorService;
    private final StreamlitDeploymentService streamlitDeploymentService;
    private final FileProcessingService fileProcessingService;

    @Transactional
    public DeploymentResponse deployModel(String modelName, 
                                        Long userId, 
                                        MultipartFile modelCodeFile,
                                        MultipartFile[] modelBinaryFiles, 
                                        MultipartFile[] dataFiles,
                                        String description, 
                                        String repositoryName, 
                                        MultipartFile requirementsFile) {
        
        log.info("Starting deployment for model: {} by user: {}", modelName, userId);

        try {
            // Validate files
            validateFiles(modelCodeFile, modelBinaryFiles);

            // Create deployment record
            DeploymentRecord deployment = DeploymentRecord.builder()
                    .userId(userId)
                    .modelName(modelName)
                    .description(description)
                    .status(DeploymentRecord.DeploymentStatus.PENDING)
                    .build();
            
            deployment = deploymentRepository.save(deployment);
            final Long deploymentId = deployment.getId();

            // Start async deployment process
            deployModelAsync(deploymentId, modelName, userId, modelCodeFile, 
                           modelBinaryFiles, dataFiles, description, repositoryName, requirementsFile);

            return DeploymentResponse.builder()
                    .deploymentId(deploymentId)
                    .status("PENDING")
                    .message("Deployment started. Check status using deployment ID.")
                    .build();

        } catch (Exception e) {
            log.error("Failed to start deployment", e);
            throw new DeploymentException("Failed to start deployment: " + e.getMessage());
        }
    }

    @Async
    public CompletableFuture<Void> deployModelAsync(Long deploymentId, 
                                                   String modelName, 
                                                   Long userId,
                                                   MultipartFile modelCodeFile,
                                                   MultipartFile[] modelBinaryFiles, 
                                                   MultipartFile[] dataFiles,
                                                   String description, 
                                                   String repositoryName, 
                                                   MultipartFile requirementsFile) {
        try {
            log.info("Starting async deployment process for ID: {}", deploymentId);

            // Step 1: Process and analyze files
            updateDeploymentStatus(deploymentId, DeploymentRecord.DeploymentStatus.ANALYZING);
            
            // Read model code
            String modelCode = new String(modelCodeFile.getBytes(), StandardCharsets.UTF_8);
            
            // Analyze model
            ModelAnalysisResult analysis = modelAnalysisService.analyzeModelCode(modelCode);
            
            if (!analysis.getErrors().isEmpty()) {
                throw new DeploymentException("Model analysis failed: " + String.join(", ", analysis.getErrors()));
            }

            // Update deployment with analysis results
            updateDeploymentWithAnalysis(deploymentId, analysis);

            // Step 2: Process all files
            List<ProcessedFile> processedFiles = fileProcessingService.processFiles(
                    modelCodeFile, modelBinaryFiles, dataFiles, requirementsFile);

            // Step 3: Generate Streamlit app
            updateDeploymentStatus(deploymentId, DeploymentRecord.DeploymentStatus.GENERATING);
            String streamlitCode = streamlitGeneratorService.generateStreamlitApp(modelName, description, analysis);
            String requirements = generateOrUseRequirements(requirementsFile, analysis);

            // Step 4: Create GitHub repository
            updateDeploymentStatus(deploymentId, DeploymentRecord.DeploymentStatus.PUSHING_TO_GITHUB);
            String repoUrl = gitHubService.createRepositoryWithFiles(
                    generateRepoName(repositoryName, modelName),
                    modelName,
                    description,
                    streamlitCode,
                    requirements,
                    processedFiles,
                    analysis
            );
            
            updateDeploymentRepository(deploymentId, repoUrl);

            // Step 5: Deploy to Streamlit Cloud
            updateDeploymentStatus(deploymentId, DeploymentRecord.DeploymentStatus.DEPLOYING_TO_STREAMLIT);
            String streamlitUrl = streamlitDeploymentService.deployToStreamlit(repoUrl, modelName);
            
            // Step 6: Complete deployment
            completeDeployment(deploymentId, streamlitUrl);
            
            log.info("Deployment completed successfully for ID: {}", deploymentId);
            
        } catch (Exception e) {
            log.error("Deployment failed for ID: {}", deploymentId, e);
            updateDeploymentError(deploymentId, e.getMessage());
        }
        
        return CompletableFuture.completedFuture(null);
    }

    private void validateFiles(MultipartFile modelCodeFile, MultipartFile[] modelBinaryFiles) {
        // Validate main model file
        if (modelCodeFile == null || modelCodeFile.isEmpty()) {
            throw new DeploymentException("Model Python file is required");
        }
        
        if (!modelCodeFile.getOriginalFilename().endsWith(".py")) {
            throw new DeploymentException("Model file must be a Python file (.py)");
        }
        
        // Validate file sizes
        long maxFileSize = 10 * 1024 * 1024; // 10MB for Python files
        if (modelCodeFile.getSize() > maxFileSize) {
            throw new DeploymentException("Model Python file is too large. Maximum size: 10MB");
        }
        
        // Validate binary files if present
        if (modelBinaryFiles != null) {
            long maxBinarySize = 100 * 1024 * 1024; // 100MB for binary files
            for (MultipartFile file : modelBinaryFiles) {
                if (file != null && !file.isEmpty()) {
                    if (file.getSize() > maxBinarySize) {
                        throw new DeploymentException("Binary file " + file.getOriginalFilename() + 
                                " is too large. Maximum size: 100MB");
                    }
                    
                    String filename = file.getOriginalFilename();
                    if (filename != null && !isSupportedBinaryFile(filename)) {
                        throw new DeploymentException("Unsupported binary file type: " + filename + 
                                ". Supported: .pkl, .joblib, .pt, .pth, .h5, .pb");
                    }
                }
            }
        }
    }

    private boolean isSupportedBinaryFile(String filename) {
        String lower = filename.toLowerCase();
        return lower.endsWith(".pkl") || lower.endsWith(".joblib") || 
               lower.endsWith(".pt") || lower.endsWith(".pth") ||
               lower.endsWith(".h5") || lower.endsWith(".pb") ||
               lower.endsWith(".onnx");
    }

    private String generateOrUseRequirements(MultipartFile requirementsFile, ModelAnalysisResult analysis) {
        if (requirementsFile != null && !requirementsFile.isEmpty()) {
            try {
                return new String(requirementsFile.getBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                log.warn("Failed to read requirements file, generating automatically", e);
            }
        }
        
        // Auto-generate requirements
        StringBuilder requirements = new StringBuilder();
        requirements.append("streamlit>=1.28.0\n");
        requirements.append("pandas>=1.5.0\n");
        requirements.append("numpy>=1.21.0\n");
        requirements.append("plotly>=5.0.0\n");
        
        // Add framework-specific dependencies
        String framework = analysis.getFramework();
        switch (framework) {
            case "sklearn":
                requirements.append("scikit-learn>=1.0.0\n");
                requirements.append("joblib>=1.1.0\n");
                break;
            case "pytorch":
                requirements.append("torch>=1.12.0\n");
                requirements.append("torchvision>=0.13.0\n");
                break;
            case "tensorflow":
                requirements.append("tensorflow>=2.8.0\n");
                break;
            case "xgboost":
                requirements.append("xgboost>=1.6.0\n");
                break;
            case "lightgbm":
                requirements.append("lightgbm>=3.3.0\n");
                break;
        }
        
        return requirements.toString();
    }

    private String generateRepoName(String requestedName, String modelName) {
        if (requestedName != null && !requestedName.trim().isEmpty()) {
            return sanitizeRepoName(requestedName);
        }
        
        String sanitized = sanitizeRepoName(modelName);
        return "mlvu-" + sanitized + "-" + System.currentTimeMillis();
    }

    private String sanitizeRepoName(String name) {
        return name.toLowerCase()
                .replaceAll("[^a-z0-9\\-_]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
    }

    // Status management methods
    public DeploymentResponse getDeploymentStatus(Long deploymentId) {
        DeploymentRecord deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new DeploymentException("Deployment not found"));

        return DeploymentResponse.builder()
                .deploymentId(deploymentId)
                .repositoryUrl(deployment.getRepositoryUrl())
                .streamlitUrl(deployment.getStreamlitUrl())
                .status(deployment.getStatus().name())
                .message(deployment.getErrorMessage())
                .modelType(deployment.getModelType())
                .framework(deployment.getFramework())
                .build();
    }

    public List<DeploymentRecord> getUserDeployments(Long userId) {
        return deploymentRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public long getUserDeploymentCount(Long userId) {
        return deploymentRepository.countByUserId(userId);
    }

    @Transactional
    public void deleteDeployment(Long deploymentId) {
        DeploymentRecord deployment = deploymentRepository.findById(deploymentId)
                .orElseThrow(() -> new DeploymentException("Deployment not found"));
        
        try {
            // Optionally delete GitHub repo
            if (deployment.getRepositoryUrl() != null) {
                log.info("Deleting GitHub repository for deployment: {}", deploymentId);
                gitHubService.deleteRepository(deployment.getRepositoryUrl());
            }
            
            deploymentRepository.delete(deployment);
            log.info("Deployment deleted successfully: {}", deploymentId);
            
        } catch (Exception e) {
            log.error("Error deleting deployment: {}", deploymentId, e);
            throw new DeploymentException("Failed to delete deployment: " + e.getMessage());
        }
    }

    // Helper methods for status updates
    private void updateDeploymentStatus(Long deploymentId, DeploymentRecord.DeploymentStatus status) {
        deploymentRepository.findById(deploymentId).ifPresent(deployment -> {
            deployment.setStatus(status);
            deploymentRepository.save(deployment);
            log.info("Updated deployment {} status to: {}", deploymentId, status);
        });
    }

    private void updateDeploymentWithAnalysis(Long deploymentId, ModelAnalysisResult analysis) {
        deploymentRepository.findById(deploymentId).ifPresent(deployment -> {
            deployment.setModelType(analysis.getModelType());
            deployment.setFramework(analysis.getFramework());
            deploymentRepository.save(deployment);
        });
    }

    private void updateDeploymentRepository(Long deploymentId, String repoUrl) {
        deploymentRepository.findById(deploymentId).ifPresent(deployment -> {
            deployment.setRepositoryUrl(repoUrl);
            deploymentRepository.save(deployment);
        });
    }

    private void completeDeployment(Long deploymentId, String streamlitUrl) {
        deploymentRepository.findById(deploymentId).ifPresent(deployment -> {
            deployment.setStreamlitUrl(streamlitUrl);
            deployment.setStatus(DeploymentRecord.DeploymentStatus.DEPLOYED);
            deployment.setDeployedAt(LocalDateTime.now());
            deploymentRepository.save(deployment);
        });
    }

    private void updateDeploymentError(Long deploymentId, String errorMessage) {
        deploymentRepository.findById(deploymentId).ifPresent(deployment -> {
            deployment.setStatus(DeploymentRecord.DeploymentStatus.FAILED);
            deployment.setErrorMessage(errorMessage);
            deploymentRepository.save(deployment);
        });
    }

    // Data class for processed files
    public static class ProcessedFile {
        public String fileName;
        public byte[] content;
        public String fileType;
        public String description;
        
        public ProcessedFile(String fileName, byte[] content, String fileType, String description) {
            this.fileName = fileName;
            this.content = content;
            this.fileType = fileType;
            this.description = description;
        }
    }
}
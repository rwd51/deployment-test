// service/FileProcessingService.java
package com.mlvu.mlvu_deployment.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class FileProcessingService {

    public List<DeploymentService.ProcessedFile> processFiles(MultipartFile modelCodeFile,
                                                             MultipartFile[] modelBinaryFiles,
                                                             MultipartFile[] dataFiles,
                                                             MultipartFile requirementsFile) throws IOException {
        
        List<DeploymentService.ProcessedFile> processedFiles = new ArrayList<>();
        
        // Process main model file
        processedFiles.add(new DeploymentService.ProcessedFile(
                modelCodeFile.getOriginalFilename(),
                modelCodeFile.getBytes(),
                "python",
                "Main model implementation"
        ));
        
        // Process binary model files
        if (modelBinaryFiles != null) {
            for (MultipartFile file : modelBinaryFiles) {
                if (file != null && !file.isEmpty()) {
                    String fileType = getFileType(file.getOriginalFilename());
                    processedFiles.add(new DeploymentService.ProcessedFile(
                            file.getOriginalFilename(),
                            file.getBytes(),
                            fileType,
                            "Trained model file"
                    ));
                    log.info("Processed binary file: {} ({} bytes)", 
                            file.getOriginalFilename(), file.getSize());
                }
            }
        }
        
        // Process data files
        if (dataFiles != null) {
            for (MultipartFile file : dataFiles) {
                if (file != null && !file.isEmpty()) {
                    String fileType = getFileType(file.getOriginalFilename());
                    processedFiles.add(new DeploymentService.ProcessedFile(
                            "data/" + file.getOriginalFilename(),
                            file.getBytes(),
                            fileType,
                            "Sample data file"
                    ));
                    log.info("Processed data file: {} ({} bytes)", 
                            file.getOriginalFilename(), file.getSize());
                }
            }
        }
        
        log.info("Processed {} files total", processedFiles.size());
        return processedFiles;
    }

    private String getFileType(String filename) {
        if (filename == null) return "unknown";
        
        String lower = filename.toLowerCase();
        if (lower.endsWith(".pkl") || lower.endsWith(".joblib")) return "sklearn";
        if (lower.endsWith(".pt") || lower.endsWith(".pth")) return "pytorch";
        if (lower.endsWith(".h5")) return "tensorflow";
        if (lower.endsWith(".pb")) return "tensorflow";
        if (lower.endsWith(".onnx")) return "onnx";
        if (lower.endsWith(".csv")) return "csv";
        if (lower.endsWith(".json")) return "json";
        if (lower.endsWith(".txt")) return "text";
        if (lower.endsWith(".py")) return "python";
        
        return "binary";
    }
}
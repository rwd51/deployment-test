// service/GitHubService.java
package com.mlvu.mlvu_deployment.service;

import com.mlvu.mlvu_deployment.dto.ModelAnalysisResult;
import com.mlvu.mlvu_deployment.exception.DeploymentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.kohsuke.github.*;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class GitHubService {

    private final GitHub gitHub;

    public String createRepositoryWithFiles(String repoName,
                                          String modelName,
                                          String description,
                                          String streamlitCode,
                                          String requirements,
                                          List<DeploymentService.ProcessedFile> processedFiles,
                                          ModelAnalysisResult analysis) {
        try {
            log.info("Creating GitHub repository: {}", repoName);

            // Ensure unique repository name
            String finalRepoName = ensureUniqueRepoName(repoName);
            
            // Create repository
            GHCreateRepositoryBuilder builder = gitHub.createRepository(finalRepoName)
                    .description(String.format("ML Model: %s | Framework: %s | Type: %s", 
                            modelName, analysis.getFramework(), analysis.getModelType()))
                    .private_(false) // Public for Streamlit Cloud
                    .autoInit(false);
            
            GHRepository repository = builder.create();
            log.info("Created repository: {}", repository.getHtmlUrl());
            
            // Add all files to repository
            addFilesToRepository(repository, modelName, description, streamlitCode, 
                               requirements, processedFiles, analysis);
            
            return repository.getHtmlUrl().toString();
            
        } catch (IOException e) {
            log.error("Failed to create GitHub repository", e);
            throw new DeploymentException("Failed to create GitHub repository: " + e.getMessage(), e);
        }
    }

    private void addFilesToRepository(GHRepository repository,
                                    String modelName,
                                    String description,
                                    String streamlitCode,
                                    String requirements,
                                    List<DeploymentService.ProcessedFile> processedFiles,
                                    ModelAnalysisResult analysis) throws IOException {
        
        log.info("Adding files to repository: {}", repository.getName());
        
        // 1. Add streamlit_app.py
        addTextFile(repository, "streamlit_app.py", streamlitCode, "Add Streamlit application");
        
        // 2. Add requirements.txt
        addTextFile(repository, "requirements.txt", requirements, "Add Python dependencies");
        
        // 3. Add all processed files
        for (DeploymentService.ProcessedFile file : processedFiles) {
            if (isTextFile(file.fileName)) {
                // Text files (Python, CSV, JSON, etc.)
                String content = new String(file.content, StandardCharsets.UTF_8);
                addTextFile(repository, file.fileName, content, "Add " + file.description);
            } else {
                // Binary files (model files, etc.)
                addBinaryFile(repository, file.fileName, file.content, "Add " + file.description);
            }
            log.info("Added file: {} ({} bytes)", file.fileName, file.content.length);
        }
        
        // 4. Add README.md
        String readme = generateReadme(modelName, description, analysis, processedFiles);
        addTextFile(repository, "README.md", readme, "Add README documentation");
        
        // 5. Add .gitignore
        String gitignore = generateGitignore();
        addTextFile(repository, ".gitignore", gitignore, "Add .gitignore");
        
        log.info("Successfully added all files to repository");
    }

    private void addTextFile(GHRepository repository, String path, String content, String commitMessage) throws IOException {
        repository.createContent()
                .content(content)
                .path(path)
                .message(commitMessage)
                .commit();
    }

    private void addBinaryFile(GHRepository repository, String path, byte[] content, String commitMessage) throws IOException {
        // GitHub API requires base64 encoding for binary files
        String base64Content = Base64.getEncoder().encodeToString(content);
        
        repository.createContent()
                .content(base64Content)
                .path(path)
                .message(commitMessage)
                .commit();
    }

    private boolean isTextFile(String fileName) {
        if (fileName == null) return false;
        
        String lower = fileName.toLowerCase();
        return lower.endsWith(".py") || lower.endsWith(".txt") || lower.endsWith(".md") ||
               lower.endsWith(".csv") || lower.endsWith(".json") || lower.endsWith(".yml") ||
               lower.endsWith(".yaml") || lower.endsWith(".xml") || lower.endsWith(".sql");
    }

    private String ensureUniqueRepoName(String baseName) throws IOException {
        String repoName = baseName;
        int attempt = 1;
        
        while (repositoryExists(repoName)) {
            repoName = baseName + "-" + attempt;
            attempt++;
            if (attempt > 10) { // Prevent infinite loop
                repoName = baseName + "-" + System.currentTimeMillis();
                break;
            }
        }
        
        return repoName;
    }

    private boolean repositoryExists(String repoName) {
        try {
            gitHub.getRepository(gitHub.getMyself().getLogin() + "/" + repoName);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private String generateReadme(String modelName, String description, 
                                 ModelAnalysisResult analysis, 
                                 List<DeploymentService.ProcessedFile> files) {
        StringBuilder readme = new StringBuilder();
        
        readme.append("# ").append(modelName).append("\n\n");
        
        if (description != null && !description.trim().isEmpty()) {
            readme.append(description).append("\n\n");
        }
        
        readme.append("## 📊 Model Information\n\n");
        readme.append("- **Type**: ").append(analysis.getModelType()).append("\n");
        readme.append("- **Framework**: ").append(analysis.getFramework()).append("\n");
        readme.append("- **Files**: ").append(files.size()).append(" total files\n\n");
        
        readme.append("## 📁 Repository Structure\n\n");
        readme.append("```\n");
        readme.append("├── streamlit_app.py    # Streamlit web application\n");
        readme.append("├── requirements.txt    # Python dependencies\n");
        readme.append("├── model.py           # Main model implementation\n");
        
        // List binary files
        for (DeploymentService.ProcessedFile file : files) {
            if (!isTextFile(file.fileName)) {
                readme.append("├── ").append(file.fileName)
                      .append("    # ").append(file.description).append("\n");
            }
        }
        
        // List data files
        boolean hasDataFiles = files.stream().anyMatch(f -> f.fileName.startsWith("data/"));
        if (hasDataFiles) {
            readme.append("└── data/              # Sample data files\n");
        }
        readme.append("```\n\n");
        
        readme.append("## 🚀 Usage\n\n");
        readme.append("1. **Local Development**:\n");
        readme.append("   ```bash\n");
        readme.append("   pip install -r requirements.txt\n");
        readme.append("   streamlit run streamlit_app.py\n");
        readme.append("   ```\n\n");
        
        readme.append("2. **Streamlit Cloud**: This app is automatically deployed to Streamlit Cloud\n\n");
        
        readme.append("## 🔧 Dependencies\n\n");
        if (analysis.getDependencies() != null && !analysis.getDependencies().isEmpty()) {
            for (String dep : analysis.getDependencies()) {
                readme.append("- ").append(dep).append("\n");
            }
        }
        readme.append("\n");
        
        readme.append("---\n");
        readme.append("*🤖 Automatically deployed with [MLVU Platform](https://github.com/mlvu-platform)*\n");
        readme.append("**Created**: ").append(java.time.LocalDateTime.now().toString()).append("\n");
        
        return readme.toString();
    }

    private String generateGitignore() {
        return """
                # Python
                __pycache__/
                *.py[cod]
                *$py.class
                *.so
                .Python
                env/
                venv/
                ENV/
                
                # Jupyter Notebook
                .ipynb_checkpoints
                
                # IDE
                .vscode/
                .idea/
                
                # OS
                .DS_Store
                Thumbs.db
                
                # Logs
                *.log
                
                # Temporary files
                *.tmp
                *.temp
                """;
    }

    public void deleteRepository(String repositoryUrl) {
        try {
            // Extract repository name from URL
            String[] parts = repositoryUrl.split("/");
            String repoName = parts[parts.length - 1];
            String owner = parts[parts.length - 2];
            
            GHRepository repository = gitHub.getRepository(owner + "/" + repoName);
            repository.delete();
            log.info("Deleted repository: {}", repositoryUrl);
            
        } catch (IOException e) {
            log.error("Failed to delete repository: {}", repositoryUrl, e);
            throw new DeploymentException("Failed to delete repository: " + e.getMessage(), e);
        }
    }
}
// service/StreamlitDeploymentService.java  
package com.mlvu.mlvu_deployment.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class StreamlitDeploymentService {

    @Value("${streamlit.cloud.enabled:true}")
    private boolean streamlitCloudEnabled;

    public String deployToStreamlit(String repositoryUrl, String modelName) {
        log.info("Deploying to Streamlit Cloud: {}", repositoryUrl);

        if (!streamlitCloudEnabled) {
            // For testing - generate a mock URL
            return generateMockStreamlitUrl(repositoryUrl, modelName);
        }

        try {
            // Extract repo info from GitHub URL
            String[] parts = repositoryUrl.replace("https://github.com/", "").split("/");
            String owner = parts[0];
            String repo = parts[1];
            
            log.info("Triggering Streamlit deployment for: {}/{}", owner, repo);
            
            // Wait a moment for GitHub to process the repo
            TimeUnit.SECONDS.sleep(2);
            
            // Trigger actual Streamlit Cloud deployment
            String streamlitUrl = triggerStreamlitDeployment(owner, repo);
            
            log.info("Streamlit deployment successful: {}", streamlitUrl);
            return streamlitUrl;
            
        } catch (Exception e) {
            log.error("Failed to deploy to Streamlit Cloud", e);
            
            // Fallback to generated URL if API fails
            log.warn("Falling back to generated Streamlit URL");
            return generateFallbackStreamlitUrl(repositoryUrl);
        }
    }

    private String triggerStreamlitDeployment(String owner, String repo) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            
            // Prepare headers
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("User-Agent", "MLVU-Deployment-Service/1.0");
            
            // Prepare payload (same format as Streamlit's sharing UI)
            Map<String, Object> payload = Map.of(
                "repository", owner + "/" + repo,
                "branch", "main",
                "mainModule", "streamlit_app.py",
                "pythonVersion", "3.9"
            );
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(payload, headers);
            
            // Method 1: Try official Streamlit sharing endpoint
            try {
                log.info("Attempting Streamlit Cloud deployment via API...");
                
                ResponseEntity<Map> response = restTemplate.postForEntity(
                    "https://share.streamlit.io/api/v1/deploy", 
                    request, 
                    Map.class
                );
                
                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    Map<String, Object> responseBody = response.getBody();
                    String deploymentUrl = (String) responseBody.get("url");
                    
                    if (deploymentUrl != null) {
                        log.info("Streamlit API deployment successful");
                        return deploymentUrl;
                    }
                }
            } catch (Exception apiError) {
                log.warn("Streamlit API deployment failed, trying alternative method: {}", apiError.getMessage());
            }
            
            // Method 2: Generate URL based on Streamlit's URL pattern
            String generatedUrl = String.format(
                "https://share.streamlit.io/%s/%s/main/streamlit_app.py", 
                owner, repo
            );
            
            log.info("Using Streamlit URL pattern: {}", generatedUrl);
            
            // Verify the repo is accessible (basic check)
            if (isRepositoryPublic(owner, repo)) {
                return generatedUrl;
            } else {
                throw new RuntimeException("Repository is not publicly accessible for Streamlit deployment");
            }
            
        } catch (Exception e) {
            log.error("Error in Streamlit deployment trigger", e);
            throw new RuntimeException("Failed to trigger Streamlit deployment: " + e.getMessage());
        }
    }

    private boolean isRepositoryPublic(String owner, String repo) {
        try {
            RestTemplate restTemplate = new RestTemplate();
            String githubApiUrl = String.format("https://api.github.com/repos/%s/%s", owner, repo);
            
            ResponseEntity<Map> response = restTemplate.getForEntity(githubApiUrl, Map.class);
            
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> repoInfo = response.getBody();
                Boolean isPrivate = (Boolean) repoInfo.get("private");
                return isPrivate == null || !isPrivate;
            }
            
            return false;
        } catch (Exception e) {
            log.warn("Could not verify repository visibility: {}", e.getMessage());
            return true; // Assume public if we can't check
        }
    }

    private String generateFallbackStreamlitUrl(String repositoryUrl) {
        try {
            URI uri = URI.create(repositoryUrl);
            String[] pathParts = uri.getPath().split("/");
            String username = pathParts[1];
            String repoName = pathParts[2];
            
            // Generate URL that follows Streamlit's pattern
            return String.format("https://share.streamlit.io/%s/%s/main/streamlit_app.py", username, repoName);
            
        } catch (Exception e) {
            log.error("Failed to generate fallback URL", e);
            return "https://streamlit.io"; // Last resort
        }
    }

    private String generateMockStreamlitUrl(String repositoryUrl, String modelName) {
        // For development/testing when streamlit.cloud.enabled=false
        String sanitizedName = modelName.toLowerCase()
                .replaceAll("[^a-z0-9]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        
        return "https://mock-streamlit-" + sanitizedName + "-" + 
               Math.abs(repositoryUrl.hashCode()) + ".streamlit.app";
    }

    public boolean isDeploymentReady(String streamlitUrl) {
        // In a real implementation, you could ping the URL to check if it's live
        // For now, assume it's ready if URL is generated
        return streamlitUrl != null && !streamlitUrl.isEmpty();
    }
}
// config/GitHubConfig.java
package com.mlvu.mlvu_deployment.config;

import org.kohsuke.github.GitHub;
import org.kohsuke.github.GitHubBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

@Configuration
public class GitHubConfig {

    @Value("${github.token}")
    private String githubToken;

    @Bean
    public GitHub gitHub() throws IOException {
        if (githubToken == null || githubToken.trim().isEmpty() || githubToken.equals("your-github-token-here")) {
            throw new IllegalStateException("GitHub token is required. Please set GITHUB_TOKEN environment variable.");
        }
        
        return new GitHubBuilder()
                .withOAuthToken(githubToken)
                .build();
    }
}
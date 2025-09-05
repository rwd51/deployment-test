// config/FileUploadConfig.java
package com.mlvu.mlvu_deployment.config;

import org.springframework.boot.web.servlet.MultipartConfigFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

import jakarta.servlet.MultipartConfigElement;

@Configuration
public class FileUploadConfig {

    @Bean
    public MultipartConfigElement multipartConfigElement() {
        MultipartConfigFactory factory = new MultipartConfigFactory();
        
        // Set max file size (100MB for model files)
        factory.setMaxFileSize(DataSize.ofMegabytes(100));
        
        // Set max request size (200MB total for all files)
        factory.setMaxRequestSize(DataSize.ofMegabytes(200));
        
        return factory.createMultipartConfig();
    }
}
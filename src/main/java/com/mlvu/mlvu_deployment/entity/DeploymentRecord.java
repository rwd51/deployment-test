// entity/DeploymentRecord.java
package com.mlvu.mlvu_deployment.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

@Entity
@Table(name = "deployment_records")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeploymentRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private Long userId;
    
    @Column(nullable = false)
    private String modelName;
    
    @Column(name = "repository_url", length = 500)
    private String repositoryUrl;
    
    @Column(name = "streamlit_url", length = 500)
    private String streamlitUrl;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeploymentStatus status;
    
    @Column(name = "model_type")
    private String modelType;
    
    private String framework;
    
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
    
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @Column(name = "deployed_at")
    private LocalDateTime deployedAt;
    
    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }
    
    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
    
    public enum DeploymentStatus {
        PENDING, 
        ANALYZING, 
        GENERATING, 
        PUSHING_TO_GITHUB, 
        DEPLOYING_TO_STREAMLIT, 
        DEPLOYED, 
        FAILED
    }
}
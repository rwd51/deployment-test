// repository/DeploymentRecordRepository.java
package com.mlvu.mlvu_deployment.repository;

import com.mlvu.mlvu_deployment.entity.DeploymentRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeploymentRecordRepository extends JpaRepository<DeploymentRecord, Long> {
    
    List<DeploymentRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
    
    List<DeploymentRecord> findByStatus(DeploymentRecord.DeploymentStatus status);
    
    long countByUserId(Long userId);
    
    Optional<DeploymentRecord> findByUserIdAndModelName(Long userId, String modelName);
    
    @Query("SELECT d FROM DeploymentRecord d WHERE d.createdAt >= :since ORDER BY d.createdAt DESC")
    List<DeploymentRecord> findRecentDeployments(@Param("since") LocalDateTime since);
    
    @Query("SELECT COUNT(d) FROM DeploymentRecord d WHERE d.status = 'DEPLOYED'")
    long countSuccessfulDeployments();
    
    @Query("SELECT COUNT(d) FROM DeploymentRecord d WHERE d.status = 'FAILED'")
    long countFailedDeployments();
    
    @Query("SELECT d FROM DeploymentRecord d WHERE d.userId = :userId AND d.status = 'DEPLOYED' ORDER BY d.deployedAt DESC")
    List<DeploymentRecord> findSuccessfulDeploymentsByUser(@Param("userId") Long userId);
}
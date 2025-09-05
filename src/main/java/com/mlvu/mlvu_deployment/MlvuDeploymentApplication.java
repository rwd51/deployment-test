// MlvuDeploymentApplication.java
package com.mlvu.mlvu_deployment;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class MlvuDeploymentApplication {
    public static void main(String[] args) {
        SpringApplication.run(MlvuDeploymentApplication.class, args);
    }
}
package com.cloudeagle.githubaccess.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
public class AppConfig {

    private final GitHubProperties gitHubProperties;

    public AppConfig(GitHubProperties gitHubProperties) {
        this.gitHubProperties = gitHubProperties;
    }

    /**
     * RestTemplate bean used for all GitHub API calls.
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    /**
     * Fixed thread pool for parallel repository collaborator fetching.
     * Size is configurable via application.yml (github.thread-pool-size).
     */
    @Bean
    public ExecutorService executorService() {
        return Executors.newFixedThreadPool(gitHubProperties.getThreadPoolSize());
    }
}

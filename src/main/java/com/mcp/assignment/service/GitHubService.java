package com.mcp.assignment.service;

import com.mcp.assignment.config.GitHubConfig;
import com.mcp.assignment.model.FileContent;
import com.mcp.assignment.model.RepositoryInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for GitHub API integration
 * Implements tools for repository access and file retrieval
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GitHubService {

    private final GitHubConfig gitHubConfig;
    private final WebClient.Builder webClientBuilder;

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    /**
     * Get repository information from GitHub.
     *
     * Contract (see tests):
     * - On success: return { success: true, repository: RepositoryInfo }
     * - On failure: return { success: false, error: "..." }
     */
    public Map<String, Object> getRepository(String owner, String repo) {
        log.info("Fetching repository info for {}/{}", owner, repo);

        Map<String, Object> result = new HashMap<>();
        try {
            String url = gitHubConfig.getApi().getBaseUrl() + "/repos/" + owner + "/" + repo;

            RepositoryInfo repositoryInfo = createWebClient()
                    .get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(RepositoryInfo.class)
                    .timeout(REQUEST_TIMEOUT)
                    .block();

            result.put("success", true);
            result.put("repository", repositoryInfo);
            return result;
        } catch (Exception e) {
            log.warn("Failed to fetch repository info for {}/{}: {}", owner, repo, e.getMessage());
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }
    }

    /**
     * Get file content from GitHub repository.
     *
     * Contract (see tests):
     * - On success: return { success: true, path, name, content (decoded), size }
     * - On failure: return { success: false, error: "..." }
     */
    public Map<String, Object> getFileContent(String owner, String repo, String path) {
        log.info("Fetching file content for {}/{}/{}", owner, repo, path);

        Map<String, Object> result = new HashMap<>();
        try {
            String url = gitHubConfig.getApi().getBaseUrl() + "/repos/" + owner + "/" + repo + "/contents/" + path;

            FileContent fileContent = createWebClient()
                    .get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(FileContent.class)
                    .timeout(REQUEST_TIMEOUT)
                    .block();

            String decoded = decodeBase64Content(fileContent);

            result.put("success", true);
            result.put("name", fileContent.getName());
            result.put("path", fileContent.getPath());
            result.put("size", fileContent.getSize());
            result.put("content", decoded);
            return result;
        } catch (Exception e) {
            log.warn("Failed to fetch file content for {}/{}/{}: {}", owner, repo, path, e.getMessage());
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }
    }

    private String decodeBase64Content(FileContent fileContent) {
        if (fileContent == null || fileContent.getContent() == null) {
            return "";
        }
        // GitHub may insert newlines in the Base64 payload.
        String base64 = fileContent.getContent().replaceAll("\\s", "");
        byte[] decodedBytes = Base64.getDecoder().decode(base64);
        return new String(decodedBytes, StandardCharsets.UTF_8);
    }

    /**
     * Create WebClient with GitHub authentication
     */
    private WebClient createWebClient() {
        return webClientBuilder
                .defaultHeader("Authorization", "Bearer " + gitHubConfig.getToken())
                .defaultHeader("Accept", "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }
}

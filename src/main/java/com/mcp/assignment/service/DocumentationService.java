package com.mcp.assignment.service;

import com.mcp.assignment.config.DocsConfig;
import com.mcp.assignment.model.DocumentSearchResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Service for searching local documentation
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentationService {

    private final DocsConfig docsConfig;

    /**
     * Search documentation files for the given query.
     * <p>
     * Contract (see tests):
     * - Search through markdown files in docs directory (recursively)
     * - Case-insensitive match
     * - Count occurrences and sort by matchCount desc
     * - On success: { success: true, query, resultsCount, results: List<DocumentSearchResult> }
     * - If docs dir missing: { success: false, error: "..." }
     */
    public Map<String, Object> searchDocumentation(String query) {
        log.info("Searching documentation for: {}", query);

        Map<String, Object> result = new HashMap<>();
        Path docsPath = Path.of(docsConfig.getPath());

        if (!Files.exists(docsPath) || !Files.isDirectory(docsPath)) {
            result.put("success", false);
            result.put("error", "Docs directory not found: " + docsPath);
            return result;
        }

        String needle = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<DocumentSearchResult> results = new ArrayList<>();

        try (Stream<Path> stream = Files.walk(docsPath)) {
            stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md"))
                    .forEach(p -> {
                        try {
                            String content = Files.readString(p, StandardCharsets.UTF_8);
                            int matches = countOccurrences(content.toLowerCase(Locale.ROOT), needle);
                            if (matches > 0) {
                                results.add(DocumentSearchResult.builder()
                                        .fileName(p.getFileName().toString())
                                        .content(content)
                                        .matchCount(matches)
                                        .build());
                            }
                        } catch (IOException e) {
                            // Ignore unreadable files but log for visibility
                            log.warn("Failed reading doc file {}: {}", p, e.getMessage());
                        }
                    });
        } catch (IOException e) {
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }

        results.sort(Comparator.comparingInt(DocumentSearchResult::getMatchCount).reversed());

        result.put("success", true);
        result.put("query", query);
        result.put("resultsCount", results.size());
        result.put("results", results);
        return result;
    }

    private int countOccurrences(String haystackLower, String needleLower) {
        if (needleLower == null || needleLower.isBlank()) {
            return 0;
        }
        int count = 0;
        int fromIndex = 0;
        while (true) {
            int idx = haystackLower.indexOf(needleLower, fromIndex);
            if (idx < 0) {
                return count;
            }
            count++;
            fromIndex = idx + needleLower.length();
        }
    }
}

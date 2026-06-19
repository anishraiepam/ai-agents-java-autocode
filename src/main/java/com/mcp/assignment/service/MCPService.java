package com.mcp.assignment.service;

import com.mcp.assignment.model.MCPError;
import com.mcp.assignment.model.MCPRequest;
import com.mcp.assignment.model.MCPResponse;
import com.mcp.assignment.model.MCPTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Main MCP Service that handles protocol requests and routes to appropriate tools.
 * Implements a minimal JSON-RPC 2.0 compatible envelope as required by the assignment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MCPService {

    private final GitHubService gitHubService;
    private final DocumentationService documentationService;

    /**
     * Handle incoming MCP (JSON-RPC 2.0) request.
     */
    public MCPResponse handleRequest(MCPRequest request) {
        try {
            validateJsonRpcRequest(request);

            String method = request.getMethod();
            Map<String, Object> params = request.getParams();

            Object result = switch (method) {
                case "tools/list" -> getTools();
                case "tools/call" -> callTool(params);
                default -> throw new JsonRpcException(-32601, "Method not found: " + method);
            };

            return MCPResponse.success(result, request.getId());
        } catch (JsonRpcException e) {
            log.error("JSON-RPC error handling request: {}", request != null ? request.getMethod() : null, e);
            return MCPResponse.error(e.code, e.getMessage(), request != null ? request.getId() : null);
        } catch (Exception e) {
            log.error("Internal error handling request", e);
            return MCPResponse.error(-32603, "Internal error: " + e.getMessage(), request != null ? request.getId() : null);
        }
    }

    /**
     * List all available tools.
     */
    public MCPResponse listTools() {
        Map<String, Object> result = new HashMap<>();
        result.put("tools", getTools());
        return MCPResponse.success(result, null);
    }

    /**
     * Get list of available MCP tools.
     */
    private List<MCPTool> getTools() {
        List<MCPTool> tools = new ArrayList<>();

        // Tool 1: get_repository
        tools.add(MCPTool.builder()
                .name("get_repository")
                .description("Get information about a GitHub repository")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string", "description", "Repository owner"),
                                "repo", Map.of("type", "string", "description", "Repository name")
                        ),
                        "required", List.of("owner", "repo")
                ))
                .build());

        // Tool 2: get_file_content
        tools.add(MCPTool.builder()
                .name("get_file_content")
                .description("Get content of a file from GitHub repository")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string", "description", "Repository owner"),
                                "repo", Map.of("type", "string", "description", "Repository name"),
                                "path", Map.of("type", "string", "description", "File path in repository")
                        ),
                        "required", List.of("owner", "repo", "path")
                ))
                .build());

        // Tool 3: search_docs
        tools.add(MCPTool.builder()
                .name("search_docs")
                .description("Search local documentation files for keywords")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "query", Map.of("type", "string", "description", "Search query")
                        ),
                        "required", List.of("query")
                ))
                .build());

        return tools;
    }

    /**
     * Call a specific tool with given arguments.
     */
    @SuppressWarnings("unchecked")
    private Object callTool(Map<String, Object> params) {
        if (params == null) {
            throw new JsonRpcException(-32602, "Invalid params: params must not be null");
        }

        String toolName = (String) params.get("name");
        if (toolName == null || toolName.isBlank()) {
            throw new JsonRpcException(-32602, "Invalid params: missing tool name");
        }

        Object argsObj = params.get("arguments");
        Map<String, Object> arguments = argsObj instanceof Map ? (Map<String, Object>) argsObj : Map.of();

        log.info("Calling tool: {} with arguments: {}", toolName, arguments);

        return switch (toolName) {
            case "get_repository" -> gitHubService.getRepository(
                    (String) arguments.get("owner"),
                    (String) arguments.get("repo")
            );
            case "get_file_content" -> gitHubService.getFileContent(
                    (String) arguments.get("owner"),
                    (String) arguments.get("repo"),
                    (String) arguments.get("path")
            );
            case "search_docs" -> documentationService.searchDocumentation(
                    (String) arguments.get("query")
            );
            default -> throw new JsonRpcException(-32601, "Tool not found: " + toolName);
        };
    }

    private void validateJsonRpcRequest(MCPRequest request) {
        if (request == null) {
            throw new JsonRpcException(-32600, "Invalid Request: request body is required");
        }
        if (!"2.0".equals(request.getJsonrpc())) {
            throw new JsonRpcException(-32600, "Invalid Request: jsonrpc must be '2.0'");
        }
        if (request.getMethod() == null || request.getMethod().isBlank()) {
            throw new JsonRpcException(-32600, "Invalid Request: method is required");
        }
        // id is required for our assignment (client/server correlation)
        if (request.getId() == null || request.getId().isBlank()) {
            throw new JsonRpcException(-32600, "Invalid Request: id is required");
        }
    }

    /**
     * Small internal exception to carry JSON-RPC error codes.
     */
    private static class JsonRpcException extends RuntimeException {
        private final int code;

        private JsonRpcException(int code, String message) {
            super(message);
            this.code = code;
        }
    }
}

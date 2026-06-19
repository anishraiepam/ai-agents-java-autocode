package com.mcp.assignment.controller;

import com.mcp.assignment.model.MCPRequest;
import com.mcp.assignment.model.MCPResponse;
import com.mcp.assignment.service.MCPService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * MCP Server Controller
 * Handles incoming MCP protocol requests (JSON-RPC 2.0 envelope)
 */
@Slf4j
@RestController
@RequestMapping("/mcp")
@RequiredArgsConstructor
public class MCPController {

    private final MCPService mcpService;

    /**
     * Main MCP endpoint for handling tool calls.
     * Returns JSON-RPC response envelope.
     */
    @PostMapping("/call")
    public ResponseEntity<MCPResponse> handleMCPCall(@RequestBody(required = false) MCPRequest request) {
        log.info("Received MCP request: method={}, id={}", request != null ? request.getMethod() : null, request != null ? request.getId() : null);

        MCPResponse response = mcpService.handleRequest(request);

        // Map JSON-RPC errors to reasonable HTTP codes (while still returning JSON-RPC payload)
        if (response.getError() != null) {
            int code = response.getError().getCode();
            if (code == -32600 || code == -32602) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
            }
            if (code == -32601) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
            }
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }

        return ResponseEntity.ok(response);
    }

    /**
     * List available MCP tools.
     */
    @GetMapping("/tools")
    public ResponseEntity<MCPResponse> listTools() {
        log.info("Listing available MCP tools");
        return ResponseEntity.ok(mcpService.listTools());
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("MCP Server is running!");
    }
}

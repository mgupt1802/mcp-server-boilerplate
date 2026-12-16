package com.example.mcp.config;

import com.example.mcp.server.McpProtocolHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final McpProtocolHandler mcpProtocolHandler;
    private final McpServerProperties properties;

    public WebSocketConfig(McpProtocolHandler mcpProtocolHandler, McpServerProperties properties) {
        this.mcpProtocolHandler = mcpProtocolHandler;
        this.properties = properties;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(mcpProtocolHandler, "/mcp")
                .setAllowedOrigins(properties.auth().allowedOrigins().toArray(new String[0]))
                .withSockJS();
    }
}
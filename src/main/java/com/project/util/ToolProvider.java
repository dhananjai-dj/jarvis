package com.project.util;

import com.project.dto.Tool;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.SyncMcpToolCallback;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class ToolProvider {

    private static final Logger logger = LoggerFactory.getLogger(ToolProvider.class);

    private final List<ToolCallback> internalTools;
    private final List<McpSyncClient> mcpSyncClients;
    private volatile Map<String, List<Tool>> serverToToolList = Map.of();
    private volatile Map<String, Map<String, ToolCallback>> serverTotoolsMap = Map.of();

    public ToolProvider(List<ToolCallback> internalTools, List<McpSyncClient> mcpSyncClients) {
        this.internalTools = internalTools;
        this.mcpSyncClients = mcpSyncClients;
    }

    @PostConstruct
    void init() {
        Map<String, Map<String, ToolCallback>> serverToToolMap = new LinkedHashMap<>();
        Map<String, List<Tool>> serverToToolList = new LinkedHashMap<>();
        for (McpSyncClient client : mcpSyncClients) {
            try {
                String serverName = client.getServerInfo().name();
                Map<String, ToolCallback> clientMap = new HashMap<>();
                List<Tool> list = new ArrayList<>();
                for (McpSchema.Tool inputTool : client.listTools().tools()) {
                    McpSchema.Tool clean = sanitize(inputTool);
                    Tool tool = new Tool(clean.name(), serverName, firstSentence(clean.description()));
                    clientMap.put(clean.name(), SyncMcpToolCallback.builder()
                            .mcpClient(client)
                            .tool(clean)
                            .build());
                    list.add(tool);
                }
                serverToToolMap.put(serverName, clientMap);
                serverToToolList.put(serverName, list);
            } catch (Exception e) {
                logger.error("Error loading tools from MCP client", e);
            }
        }
        List<Tool> internalToolList = new ArrayList<>();
        Map<String, ToolCallback> internalMap = new HashMap<>();
        for (ToolCallback toolCallback : internalTools) {
            ToolDefinition toolDefinition = toolCallback.getToolDefinition();
            Tool tool = new Tool(toolDefinition.name(), "Jarvis", toolDefinition.description());
            internalMap.put(toolDefinition.name(), toolCallback);
            internalToolList.add(tool);
        }
        serverToToolList.put("Jarvis", internalToolList);
        serverToToolMap.put("Jarvis", internalMap);
        this.serverTotoolsMap = Collections.unmodifiableMap(serverToToolMap);
        this.serverToToolList = Collections.unmodifiableMap(serverToToolList);
    }

    public List<Tool> getTools(String serverName) {
        return serverToToolList.get(serverName);
    }

    public Map<String, List<Tool>> getTools() {
        return serverToToolList;
    }

    public List<ToolCallback> getToolCallBack(List<String> toolKeys, String mcpName) {
        return toolKeys.stream()
                .map(serverTotoolsMap.get(mcpName)::get)
                .filter(Objects::nonNull)
                .toList();
    }

    private static McpSchema.Tool sanitize(McpSchema.Tool tool) {
        Map<String, Object> schema = tool.inputSchema();
        if (schema == null) return tool;
        return new McpSchema.Tool(
                tool.name(),
                tool.title(),
                tool.description(),
                cleanMap(schema),
                tool.outputSchema(),
                tool.annotations(),
                tool.meta(),
                tool.icons());
    }

    private static Map<String, Object> cleanMap(Map<String, Object> in) {
        if (in == null) return null;

        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : in.entrySet()) {
            String key = e.getKey();
            Object val = e.getValue();

            if ("default".equals(key) && val == null) continue;

            if ("type".equals(key) && val instanceof List<?> types) {
                String picked = types.stream()
                        .map(String::valueOf)
                        .filter(x -> !"null".equals(x))
                        .findFirst()
                        .orElse("string");
                out.put("type", picked);
                continue;
            }

            out.put(key, cleanValue(val));
        }

        for (String combiner : List.of("anyOf", "oneOf")) {
            if (out.get(combiner) instanceof List<?> branches) {
                List<Object> kept = new ArrayList<>();
                for (Object b : branches) {
                    if (b instanceof Map<?, ?> m && "null".equals(m.get("type"))) continue;
                    kept.add(b);
                }

                if (kept.size() == 1 && kept.getFirst() instanceof Map<?, ?> only) {
                    out.remove(combiner);
                    for (Map.Entry<?, ?> en : only.entrySet()) {
                        out.putIfAbsent(String.valueOf(en.getKey()), en.getValue());
                    }
                } else {
                    out.put(combiner, kept);
                }
            }
        }
        return out;
    }

    private static Object cleanValue(Object v) {
        if (v instanceof Map<?, ?> m) return cleanMap((Map<String, Object>) m);
        if (v instanceof List<?> l) return l.stream().map(ToolProvider::cleanValue).toList();
        return v;
    }

    private static String firstSentence(String d) {
        if (d == null || d.isBlank()) return "";
        String line = d.strip().split("\\R", 2)[0];
        int dot = line.indexOf(". ");
        return dot > 0 ? line.substring(0, dot + 1) : line;
    }
}
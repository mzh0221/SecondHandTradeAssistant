package com.trade.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Python AI 服务客户端（FastAPI，默认 http://localhost:8000）。
 * <p>
 * 说明：原设计方案使用 OpenFeign 声明式调用 Python 服务，
 * 为精简依赖（避免引入 spring-cloud-openfeign 全家桶），这里简化为
 * Spring 内置 RestTemplate 实现等价调用：
 * - /polish    描述润色
 * - /generate  议价话术生成
 * - /health    健康检查
 * 如需切回 OpenFeign，只需将本类替换为 Feign 接口 + @FeignClient 注解即可。
 */
@Component
public class PythonAIClient {

    private static final Logger log = LoggerFactory.getLogger(PythonAIClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public PythonAIClient(@Value("${ai.service.base-url:http://localhost:8000}") String baseUrl) {
        this.baseUrl = baseUrl;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        // AI 生成可能较慢，但失败应快速返回以便降级
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restTemplate = new RestTemplate(factory);
    }

    /**
     * 描述润色：POST /polish  { text } -> { polished }
     *
     * @return 润色后的文本；服务不可用时返回 null
     */
    public String polish(String text) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("text", text);
            Map<?, ?> resp = restTemplate.postForObject(baseUrl + "/polish", body, Map.class);
            if (resp != null && resp.get("polished") != null) {
                return String.valueOf(resp.get("polished"));
            }
        } catch (RestClientException e) {
            log.warn("Python AI 服务不可用（/polish）：{}", e.getMessage());
        }
        return null;
    }

    /**
     * 议价话术生成：POST /generate  { role, context, maxTokens } -> { content }
     *
     * @return 生成的话术；服务不可用时返回 null（由调用方降级）
     */
    public String generate(String role, String context) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("role", role);
            body.put("context", context == null ? "" : context);
            body.put("maxTokens", 120);
            Map<?, ?> resp = restTemplate.postForObject(baseUrl + "/generate", body, Map.class);
            if (resp != null && resp.get("content") != null) {
                return String.valueOf(resp.get("content"));
            }
        } catch (RestClientException e) {
            log.warn("Python AI 服务不可用（/generate）：{}", e.getMessage());
        }
        return null;
    }

    /**
     * 健康检查：GET /health -> { status: "ok" }
     */
    public boolean health() {
        try {
            Map<?, ?> resp = restTemplate.getForObject(baseUrl + "/health", Map.class);
            return resp != null && "ok".equals(String.valueOf(resp.get("status")));
        } catch (RestClientException e) {
            log.warn("Python AI 服务不可用（/health）：{}", e.getMessage());
            return false;
        }
    }

    /** 获取基础地址（供调试/日志使用） */
    public String getBaseUrl() {
        return baseUrl;
    }
}

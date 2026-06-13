package jcode;

import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class NetworkTest {
    public static void main(String[] args) {
        try {
            // 1. 测试代理能否连上 openrouter
            System.out.println("[1] 测试代理连通性...");
            HttpClient client = HttpClient.newBuilder()
                .proxy(ProxySelector.of(new InetSocketAddress("127.0.0.1", 8888)))
                .connectTimeout(Duration.ofSeconds(10))
                .build();

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://openrouter.ai/api/v1/models"))
                .timeout(Duration.ofSeconds(15))
                .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            System.out.println("  状态码: " + response.statusCode());
            if (response.statusCode() == 200) {
                System.out.println("  ✅ 代理连通性 OK");
            } else {
                System.out.println("  ❌ 代理能连上，但返回异常: " + response.statusCode());
                System.out.println("  响应体: " + response.body().substring(0, Math.min(200, response.body().length())));
            }

            // 2. 测试带 API Key 的认证
            // Provide the key via -Dtest.api.key=... or the OPENROUTER_API_KEY env var; never hard-code it.
            System.out.println("\n[2] 测试 API Key 认证...");
            String apiKey = System.getProperty("test.api.key",
                System.getenv().getOrDefault("OPENROUTER_API_KEY", ""));
            if (apiKey.isEmpty()) {
                System.out.println("  ⚠️  未提供 API Key，跳过认证测试");
                System.out.println("     用法: java -Dtest.api.key=sk-or-... NetworkTest");
                return;
            }
            HttpRequest authRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://openrouter.ai/api/v1/models"))
                .header("Authorization", "Bearer " + apiKey)
                .timeout(Duration.ofSeconds(15))
                .build();

            HttpResponse<String> authResponse = client.send(authRequest, HttpResponse.BodyHandlers.ofString());
            System.out.println("  状态码: " + authResponse.statusCode());
            if (authResponse.statusCode() == 200) {
                System.out.println("  ✅ API Key 认证 OK");
                // 3. 检查模型是否存在
                if (authResponse.body().contains("deepseek/deepseek-v4-flash:free")) {
                    System.out.println("  ✅ 模型 deepseek/deepseek-v4-flash:free 存在");
                } else if (authResponse.body().contains("deepseek")) {
                    System.out.println("  ⚠️  模型名可能不对，但 deepseek 相关模型存在");
                } else {
                    System.out.println("  ❌ 未找到 deepseek 相关模型，建议查 openrouter 文档");
                }
            } else {
                System.out.println("  ❌ API Key 认证失败");
                System.out.println("  响应体: " + authResponse.body().substring(0, Math.min(200, authResponse.body().length())));
            }

        } catch (Exception e) {
            System.err.println("  ❌ 连接失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
}

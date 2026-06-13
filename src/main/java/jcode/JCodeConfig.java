package jcode;

import java.io.InputStream;
import java.util.Properties;

public class JCodeConfig {

    private static final String ENV_API_KEY = "OPENAI_API_KEY";
    private static final String ENV_BASE_URL = "OPENAI_BASE_URL";
    private static final String ENV_MODEL = "JCODE_MODEL";
    private static final String ENV_WORKSPACE = "JCODE_WORKSPACE";
    private static final String ENV_SESSION = "JCODE_SESSION";

    private static final String DEFAULT_MODEL = "gpt-4o";
    private static final String DEFAULT_WORKSPACE = ".jcode/workspace";

    private final String apiKey;
    private final String baseUrl;
    private final String modelName;
    private final String workspacePath;
    private final String sessionId;

    private JCodeConfig(String apiKey, String baseUrl, String modelName, String workspacePath, String sessionId) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.modelName = modelName;
        this.workspacePath = workspacePath;
        this.sessionId = sessionId;
    }

    public static JCodeConfig load() {
        Properties props = new Properties();
        try (InputStream is = JCodeConfig.class.getResourceAsStream("/application.properties")) {
            if (is != null) {
                props.load(is);
            }
        } catch (Exception e) {
            // Ignore missing config file
        }

        String apiKey = System.getenv(ENV_API_KEY);
        if (apiKey == null || apiKey.isBlank()) {
            apiKey = props.getProperty("openai.api.key");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("OpenAI API key not found. Set OPENAI_API_KEY environment variable or configure application.properties");
        }

        String baseUrl = System.getenv(ENV_BASE_URL);
        if (baseUrl == null || baseUrl.isBlank()) {
            baseUrl = props.getProperty("openai.base.url");
        }

        String model = System.getenv(ENV_MODEL);
        if (model == null || model.isBlank()) {
            model = props.getProperty("openai.model", DEFAULT_MODEL);
        }

        String workspace = System.getenv(ENV_WORKSPACE);
        if (workspace == null || workspace.isBlank()) {
            workspace = props.getProperty("jcode.workspace", DEFAULT_WORKSPACE);
        }

        String session = System.getenv(ENV_SESSION);
        if (session == null || session.isBlank()) {
            session = props.getProperty("jcode.session");
        }

        return new JCodeConfig(apiKey, baseUrl, model, workspace, session);
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getModelName() {
        return modelName;
    }

    public String getWorkspacePath() {
        return workspacePath;
    }

    public String getSessionId() {
        return sessionId;
    }
}

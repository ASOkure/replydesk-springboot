package com.mantletechsolutions.replydesk.answers;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Calls the Claude Messages API with the official Java SDK. One client per API key, because
 * one-off buyers use their own key (rule 9). 30 second timeout and no retries, so a customer
 * waiting in the chat gets the search answer quickly when the AI service is slow.
 */
@Component
public class SdkClaudeTransport implements ClaudeTransport {
    private final ConcurrentHashMap<String, AnthropicClient> clients = new ConcurrentHashMap<>();

    private AnthropicClient client(String apiKey) {
        if (clients.size() > 500) clients.clear(); // keys only change when owners edit them; this just bounds memory
        return clients.computeIfAbsent(apiKey, k -> AnthropicOkHttpClient.builder()
                .apiKey(k).timeout(Duration.ofSeconds(30)).maxRetries(0).build());
    }

    @Override
    public String complete(String apiKey, String model, String system, String user, long maxTokens) {
        Message m = client(apiKey).messages().create(MessageCreateParams.builder()
                .model(model).maxTokens(maxTokens).system(system).addUserMessage(user).build());
        if (m.stopReason().equals(Optional.of(StopReason.REFUSAL))) throw new IllegalStateException("AI declined the request");
        return m.content().stream().flatMap(b -> b.text().stream()).map(t -> t.text()).collect(Collectors.joining());
    }
}

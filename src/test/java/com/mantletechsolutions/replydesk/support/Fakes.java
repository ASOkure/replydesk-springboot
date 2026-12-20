package com.mantletechsolutions.replydesk.support;

import com.mantletechsolutions.replydesk.answers.AiAccount;
import com.mantletechsolutions.replydesk.answers.ClaudeTransport;
import com.mantletechsolutions.replydesk.mail.Mailer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Stand-ins for the AI service and email, set per test. They play the part of the Node tests'
 * fetchFn, aiKey and sendMail options.
 */
@TestConfiguration(proxyBeanMethods = false)
public class Fakes {

    public interface AiHandler {
        ClaudeTransport.Response handle(String apiKey, String body) throws Exception;
    }

    public interface MailHandler {
        void handle(Mailer.Mail mail) throws Exception;
    }

    /** Our AI key (null: AI off) and what the AI service does when called. */
    public static class FakeAi implements AiAccount, ClaudeTransport {
        public volatile String key;
        public volatile AiHandler handler = (k, b) -> { throw new IllegalStateException("AI called but not set up in this test"); };

        @Override public String platformKey() { return key; }
        @Override public String model() { return "m"; }
        @Override public Response post(String apiKey, String jsonBody) throws Exception { return handler.handle(apiKey, jsonBody); }

        public void reset() {
            key = null;
            handler = (k, b) -> { throw new IllegalStateException("AI called but not set up in this test"); };
        }
    }

    /** Email: off when handler is null, otherwise every mail goes to the handler. */
    public static class FakeMailer implements Mailer {
        public volatile MailHandler handler;
        public final List<Mail> sent = new CopyOnWriteArrayList<>();

        @Override public boolean enabled() { return handler != null; }

        @Override public void send(Mail mail) throws Exception {
            if (handler == null) throw new IllegalStateException("email is off");
            handler.handle(mail);
            sent.add(mail);
        }

        public void reset() { handler = null; sent.clear(); }
    }

    @Bean @Primary FakeAi fakeAi() { return new FakeAi(); }

    @Bean @Primary FakeMailer fakeMailer() { return new FakeMailer(); }
}

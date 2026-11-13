package D.A.P.ERP.service.mail.ai;

import D.A.P.ERP.config.MailOrderProperties;
import D.A.P.ERP.enums.OrderSourceType;
import D.A.P.ERP.payload.ai.ExtractedOrder;
import D.A.P.ERP.utils.MailOrderJson;
import com.openai.client.OpenAIClient;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Reads one order document and returns it in the one fixed shape.
 * <p>
 * This is the only place in the ERP that talks to a model, and it does exactly one thing: it
 * turns a customer's text into {@link ExtractedOrder}. It does not decide whether the mail was
 * an order, it does not look anything up in a master, and it does not write to the database.
 * Keeping it that narrow is what makes the rest of the pipeline testable without it.
 * <p>
 * The reply is schema-enforced, so it is always the right shape. "Right shape" is not the same
 * as "right", though - a model can return a perfectly formed order with the wrong quantity in
 * it - and that is what the approval step in front of an admin is for.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiOrderExtractionService {

    private final ObjectProvider<OpenAIClient> openAiClient;
    private final MailOrderProperties properties;

    /** What one extraction produced, and what it cost. */
    public record Extraction(
            ExtractedOrder order,
            String rawJson,
            String model,
            Long inputTokens,
            Long outputTokens
    ) {
    }

    /**
     * Thrown when a document cannot be extracted. The message is written for the admin who will
     * read it off the mail's row, not for a log.
     */
    public static class ExtractionFailedException extends RuntimeException {
        public ExtractionFailedException(String message) {
            super(message);
        }

        public ExtractionFailedException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public Extraction extract(String subject, String from, OrderSourceType sourceType,
                              String fileName, String documentText) {
        MailOrderProperties.Ai settings = properties.ai();

        // A document too long to send is not quietly cut in half. Half an order read confidently
        // is the worst outcome available: it produces a complete-looking SR order missing the
        // lines that were on page six, and nothing downstream can tell.
        if (documentText.length() > settings.maxCharacters()) {
            throw new ExtractionFailedException("The document is " + documentText.length()
                    + " characters, over the " + settings.maxCharacters() + " this is set to "
                    + "read in one go, so it was not read at all rather than read in part. "
                    + "Enter this order by hand, or raise erp.mail-order.ai.max-characters.");
        }

        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .model(settings.model())
                .maxCompletionTokens(settings.maxOutputTokens())
                .addSystemMessage(OrderExtractionPrompt.SYSTEM)
                .addUserMessage(OrderExtractionPrompt.user(subject, from, sourceType, fileName,
                        documentText))
                // strict: the service will not return anything that is not this shape, so there
                // is no malformed-JSON case to handle below
                .jsonSchemaResponseFormat(OrderExtractionSchema.jsonSchema())
                .build();

        ChatCompletion completion;
        try {
            completion = client().chat().completions().create(params);
        } catch (RuntimeException e) {
            throw new ExtractionFailedException("The order could not be read: " + e.getMessage(), e);
        }

        if (completion.choices().isEmpty()) {
            throw new ExtractionFailedException("The order could not be read: nothing came back.");
        }
        var message = completion.choices().getFirst().message();

        // a refusal is not a parse failure and must not be retried as one
        if (message.refusal().isPresent()) {
            throw new ExtractionFailedException("The order was not read: " + message.refusal().get());
        }
        String json = message.content().orElseThrow(() -> new ExtractionFailedException(
                "The order could not be read: the reply had no content."));

        ExtractedOrder order;
        try {
            order = MailOrderJson.mapper().readValue(json, ExtractedOrder.class);
        } catch (Exception e) {
            // the schema makes this all but impossible; if it ever happens the raw reply is what
            // anyone diagnosing it will want, so it goes in the message
            throw new ExtractionFailedException("The reply did not fit the agreed shape: "
                    + e.getMessage() + ". Reply was: " + abbreviate(json), e);
        }

        Long inputTokens = completion.usage().map(u -> u.promptTokens()).orElse(null);
        Long outputTokens = completion.usage().map(u -> u.completionTokens()).orElse(null);
        log.info("Order extracted: source={}, file={}, lines={}, conflicts={}, model={}, "
                        + "inputTokens={}, outputTokens={}",
                sourceType, fileName, order.itemsOrEmpty().size(), order.conflictsOrEmpty().size(),
                settings.model(), inputTokens, outputTokens);

        return new Extraction(order, json, settings.model(), inputTokens, outputTokens);
    }

    private OpenAIClient client() {
        OpenAIClient client = openAiClient.getIfAvailable();
        if (client == null) {
            throw new ExtractionFailedException("Order reading is switched off; set "
                    + "erp.mail-order.enabled=true and erp.mail-order.ai.api-key to turn it on.");
        }
        return client;
    }

    private static String abbreviate(String text) {
        return text.length() <= 500 ? text : text.substring(0, 500) + "...";
    }
}

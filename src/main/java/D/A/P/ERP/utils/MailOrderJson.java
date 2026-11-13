package D.A.P.ERP.utils;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

/**
 * The JSON reader the mail pipeline uses, kept to itself on purpose.
 * <p>
 * There are two Jacksons on the classpath and they are not the same library. Spring Boot 4
 * serialises every API response with Jackson 3 ({@code tools.jackson.databind}); the OpenAI
 * client brings Jackson 2 ({@code com.fasterxml.jackson.databind}) with it. Asking Spring for
 * "the ObjectMapper" would get the Jackson 3 one, which cannot read the annotations the
 * extraction records carry.
 * <p>
 * So this one is built here, used only for the extraction reply and the Pub/Sub envelope, and
 * never offered as a bean. Nothing else in the ERP should reach for it: API payloads are
 * Spring's business and go through Spring's mapper.
 */
public final class MailOrderJson {

    private static final ObjectMapper MAPPER = JsonMapper.builder()
            // the reply is schema-enforced, but a field added to the schema later must not
            // break a running app before the record catches up
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private MailOrderJson() {
    }

    public static ObjectMapper mapper() {
        return MAPPER;
    }
}

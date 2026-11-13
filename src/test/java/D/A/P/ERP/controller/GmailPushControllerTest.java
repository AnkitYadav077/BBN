package D.A.P.ERP.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The door Google knocks on.
 * <p>
 * It is a public URL - Pub/Sub has no login of ours to use - so the only thing between it and
 * the open internet is a secret in the query string. These tests are about that door and the two
 * ways it has to behave: refuse anyone without the secret, and say yes quickly to everyone with
 * it, even when what they sent makes no sense.
 * <p>
 * The pipeline itself stays switched off here. Nothing in this test should reach a mailbox.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "erp.mail-order.enabled=false",
        "erp.mail-order.gmail.push-token=test-push-token"
})
class GmailPushControllerTest {

    @Autowired MockMvc mockMvc;

    @Test
    void refusesAPushWithoutTheSecret() throws Exception {
        mockMvc.perform(post("/public/gmail/push")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(envelope()))
                .andExpect(status().isForbidden());
    }

    @Test
    void refusesAPushWithTheWrongSecret() throws Exception {
        mockMvc.perform(post("/public/gmail/push")
                        .param("token", "not-the-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(envelope()))
                .andExpect(status().isForbidden());
    }

    @Test
    void acceptsAPushWithTheSecret() throws Exception {
        // no login header anywhere: /public is open, which is the whole reason for the token
        mockMvc.perform(post("/public/gmail/push")
                        .param("token", "test-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(envelope()))
                .andExpect(status().isOk());
    }

    @Test
    void acknowledgesAPushItCannotMakeSenseOf() throws Exception {
        // Pub/Sub re-sends anything not acknowledged. A body we cannot read will not read any
        // better on the fourth attempt, so saying no would only buy an endless retry.
        mockMvc.perform(post("/public/gmail/push")
                        .param("token", "test-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ this is not json"))
                .andExpect(status().isOk());
    }

    @Test
    void acknowledgesTheEmptyPushASubscriptionSendsWhenItIsFirstWiredUp() throws Exception {
        mockMvc.perform(post("/public/gmail/push")
                        .param("token", "test-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subscription\":\"projects/p/subscriptions/s\"}"))
                .andExpect(status().isOk());
    }

    /** What Pub/Sub actually posts: Gmail's notification, base64, inside an envelope. */
    private static String envelope() {
        String notification = "{\"emailAddress\":\"orders@example.com\",\"historyId\":4242}";
        String data = Base64.getEncoder()
                .encodeToString(notification.getBytes(StandardCharsets.UTF_8));
        return "{\"message\":{\"data\":\"" + data + "\",\"messageId\":\"1\"},"
                + "\"subscription\":\"projects/p/subscriptions/s\"}";
    }
}

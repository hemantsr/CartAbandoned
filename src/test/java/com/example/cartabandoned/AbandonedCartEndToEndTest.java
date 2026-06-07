package com.example.cartabandoned;

import com.example.cartabandoned.campaign.EnrollmentStatus;
import com.example.cartabandoned.campaign.MilestoneExecutionStatus;
import com.example.cartabandoned.detector.RecoveryMappingStatus;
import com.example.cartabandoned.scheduler.ScheduledEventStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:e2e;MODE=PostgreSQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "abandoned-cart.inactivity-duration=PT10S"
})
class AbandonedCartEndToEndTest {
    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Test
    void abandonedCartProgressesThroughSequentialMilestones() throws Exception {
        createCampaignConfig();
        JsonNode cart = createCart("user-123");
        String cartId = cart.get("id").asText();
        Instant cartUpdatedAt = Instant.parse(cart.get("lastUpdatedAt").asText());

        JsonNode schedulesAfterCart = getJson("/scheduler/schedules");
        assertThat(schedulesAfterCart).hasSize(1);
        assertThat(schedulesAfterCart.get(0).get("callbackUrl").asText()).isEqualTo("/detector/callbacks/abandonment-check");

        postOk("/scheduler/schedules/process-due?asOf=" + cartUpdatedAt.plusSeconds(11));

        JsonNode enrollments = getJson("/campaign/enrollments?subjectType=CART&subjectId=" + cartId);
        assertThat(enrollments).hasSize(1);
        String enrollmentId = enrollments.get(0).get("id").asText();
        assertThat(enrollments.get(0).get("status").asText()).isEqualTo(EnrollmentStatus.ACTIVE.name());

        JsonNode firstExecutions = getJson("/campaign/milestone-executions?enrollmentId=" + enrollmentId);
        assertThat(firstExecutions).hasSize(1);
        assertThat(firstExecutions.get(0).get("milestoneId").asText()).isEqualTo("m1");
        assertThat(firstExecutions.get(0).get("status").asText()).isEqualTo(MilestoneExecutionStatus.SCHEDULED.name());
        Instant m1ScheduledAt = Instant.parse(firstExecutions.get(0).get("scheduledAt").asText());

        postOk("/scheduler/schedules/process-due?asOf=" + m1ScheduledAt.plusSeconds(1));

        JsonNode secondExecutions = getJson("/campaign/milestone-executions?enrollmentId=" + enrollmentId);
        assertThat(secondExecutions).hasSize(2);
        assertThat(secondExecutions.get(0).get("status").asText()).isEqualTo(MilestoneExecutionStatus.FIRED.name());
        assertThat(secondExecutions.get(1).get("milestoneId").asText()).isEqualTo("m2");
        assertThat(secondExecutions.get(1).get("status").asText()).isEqualTo(MilestoneExecutionStatus.SCHEDULED.name());
        Instant m2ScheduledAt = Instant.parse(secondExecutions.get(1).get("scheduledAt").asText());

        postOk("/scheduler/schedules/process-due?asOf=" + m2ScheduledAt.plusSeconds(1));

        JsonNode completedEnrollment = getJson("/campaign/enrollments/" + enrollmentId);
        assertThat(completedEnrollment.get("status").asText()).isEqualTo(EnrollmentStatus.COMPLETED.name());
        JsonNode finalExecutions = getJson("/campaign/milestone-executions?enrollmentId=" + enrollmentId);
        assertThat(finalExecutions.get(0).get("status").asText()).isEqualTo(MilestoneExecutionStatus.FIRED.name());
        assertThat(finalExecutions.get(1).get("status").asText()).isEqualTo(MilestoneExecutionStatus.FIRED.name());
    }

    @Test
    void checkoutCancelsActiveEnrollmentAndCurrentMilestone() throws Exception {
        createCampaignConfig();
        JsonNode cart = createCart("user-cancel");
        String cartId = cart.get("id").asText();
        Instant cartUpdatedAt = Instant.parse(cart.get("lastUpdatedAt").asText());
        postOk("/scheduler/schedules/process-due?asOf=" + cartUpdatedAt.plusSeconds(11));
        String enrollmentId = getJson("/campaign/enrollments?subjectType=CART&subjectId=" + cartId).get(0).get("id").asText();

        postOk("/carts/" + cartId + "/checkout");

        JsonNode enrollment = getJson("/campaign/enrollments/" + enrollmentId);
        assertThat(enrollment.get("status").asText()).isEqualTo(EnrollmentStatus.CANCELLED.name());
        JsonNode executions = getJson("/campaign/milestone-executions?enrollmentId=" + enrollmentId);
        assertThat(executions.get(0).get("status").asText()).isEqualTo(MilestoneExecutionStatus.CANCELLED.name());
        String scheduleId = executions.get(0).get("scheduleId").asText();
        JsonNode schedule = getJson("/scheduler/schedules/" + scheduleId);
        assertThat(schedule.get("status").asText()).isEqualTo(ScheduledEventStatus.CANCELLED.name());
        JsonNode mappings = getJson("/detector/mappings");
        assertThat(mappings.get(0).get("status").asText()).isEqualTo(RecoveryMappingStatus.CANCELLED.name());
    }

    @Test
    void cartUpdateCancelsPreviousAbandonmentCheckAndSchedulesNewOne() throws Exception {
        createCampaignConfig();
        JsonNode cart = createCart("user-update");
        String cartId = cart.get("id").asText();

        mockMvc.perform(put("/carts/" + cartId + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items": [
                                    {"sku":"SKU-3","name":"Hat","quantity":1,"unitPrice":15.00}
                                  ]
                                }
                                """))
                .andExpect(status().isOk());

        JsonNode checks = getJson("/detector/abandonment-checks");
        assertThat(checks).hasSize(2);
        assertThat(checks.get(0).get("status").asText()).isEqualTo("CANCELLED");
        assertThat(checks.get(1).get("status").asText()).isEqualTo("SCHEDULED");
    }

    private void createCampaignConfig() throws Exception {
        mockMvc.perform(post("/campaign-configs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "campaignType": "ABANDONED_CART_RECOVERY",
                                  "name": "Default abandoned cart recovery",
                                  "milestones": [
                                    {
                                      "milestoneId": "m1",
                                      "sequenceNumber": 1,
                                      "delayDuration": "PT5S",
                                      "channel": "EMAIL",
                                      "templateSubject": "You left items in your cart",
                                      "templateBody": "Hi {{userId}}, your cart has {{itemCount}} item(s): {{itemNames}}. Total: {{cartValue}}.",
                                      "active": true
                                    },
                                    {
                                      "milestoneId": "m2",
                                      "sequenceNumber": 2,
                                      "delayDuration": "PT15S",
                                      "channel": "EMAIL",
                                      "templateSubject": "Still thinking it over?",
                                      "templateBody": "Your cart is still waiting: {{itemNames}}.",
                                      "active": true
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk());
    }

    private JsonNode createCart(String userId) throws Exception {
        MvcResult result = mockMvc.perform(post("/carts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": "%s",
                                  "items": [
                                    {"sku":"SKU-1","name":"Running Shoes","quantity":1,"unitPrice":129.99},
                                    {"sku":"SKU-2","name":"Socks","quantity":2,"unitPrice":12.50}
                                  ]
                                }
                                """.formatted(userId)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode getJson(String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private void postOk(String path) throws Exception {
        mockMvc.perform(post(path)).andExpect(status().isOk());
    }
}
